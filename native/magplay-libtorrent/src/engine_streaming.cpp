#include "engine.hpp"
#include "engine_helpers.hpp"

#include <algorithm>
#include <cstdlib>

#include <libtorrent/download_priority.hpp>
#include <libtorrent/torrent_info.hpp>
#include <libtorrent/torrent_status.hpp>

namespace lt = libtorrent;

namespace magplay {

namespace {

void collect_missing_meta_pieces(
    const lt::torrent_handle& handle,
    int head_start,
    int head_end,
    bool has_tail,
    int tail_start,
    int tail_end,
    bool exact_moov,
    std::vector<int>* missing_head,
    std::vector<int>* missing_tail
) {
    missing_head->clear();
    if (head_end >= head_start) {
        missing_head->reserve(static_cast<std::size_t>(head_end - head_start + 1));
        for (int p = head_start; p <= head_end; ++p) {
            if (!handle.have_piece(lt::piece_index_t(p))) missing_head->push_back(p);
        }
    }
    missing_tail->clear();
    if (has_tail && tail_end >= tail_start) {
        missing_tail->reserve(static_cast<std::size_t>(tail_end - tail_start + 1));
        // 已知精确 MP4 moov 起点时从正序首片先取；否则从最末尾倒序收拢
        if (exact_moov) {
            for (int p = tail_start; p <= tail_end; ++p) {
                if (!handle.have_piece(lt::piece_index_t(p))) missing_tail->push_back(p);
            }
        } else {
            for (int p = tail_end; p >= tail_start; --p) {
                if (!handle.have_piece(lt::piece_index_t(p))) missing_tail->push_back(p);
            }
        }
    }
}

void assign_meta_deadlines(
    const lt::torrent_handle& handle,
    const std::vector<int>& missing_head,
    const std::vector<int>& missing_tail,
    int max_critical,
    int initial_assigned,
    int skip_piece = -1
) {
    int assigned = initial_assigned;
    for (int p : missing_head) {
        if (p == skip_piece) continue;
        const lt::piece_index_t pi(p);
        handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical) {
            handle.set_piece_deadline(pi, assigned * 40);
            ++assigned;
        }
    }
    for (int p : missing_tail) {
        if (p == skip_piece) continue;
        const lt::piece_index_t pi(p);
        handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical) {
            handle.set_piece_deadline(pi, 60 + assigned * 40);
            ++assigned;
        }
    }
}

} // namespace

bool TorrentEngine::resolve_stream_target(const std::string& id_or_hash, int file_index, StreamTarget* out) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid() || !h.torrent_file()) return false;
    auto ti = h.torrent_file();
    if (file_index < 0 || file_index >= ti->num_files()) return false;
    const auto& storage = ti->layout();
    const lt::file_index_t fi(file_index);
    const auto st = h.status(lt::torrent_handle::query_save_path);

    out->handle = h;
    out->info_hash_hex = hash_hex_of(h);
    out->file_index = file_index;
    out->file_size = storage.file_size(fi);
    out->file_offset_in_torrent = storage.file_offset(fi);
    out->full_path = (fs::u8path(st.save_path) / fs::u8path(storage.file_path(fi))).u8string();

    if (h.file_priority(fi) == lt::dont_download) {
        h.file_priority(fi, lt::default_priority);
    }
    return true;
}

bool TorrentEngine::resolve_meta_tail_pieces(
    const StreamTarget& target,
    int* out_tail_start,
    int* out_tail_end,
    bool* out_exact_moov,
    bool* out_faststart
) {
    if (!target.handle.is_valid() || target.file_size <= 0) return false;
    auto ti = target.handle.torrent_file();
    if (!ti) return false;
    const std::int64_t pl = ti->piece_length();
    if (pl <= 0) return false;
    const int total = ti->num_pieces();
    const auto clamp_piece = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, total - 1));
    };

    const std::int64_t file_start = target.file_offset_in_torrent;
    const std::int64_t file_end = file_start + target.file_size;
    const int head_start = clamp_piece(file_start / pl);
    const std::string key = target.info_hash_hex + ":" + std::to_string(target.file_index);

    {
        std::lock_guard<std::mutex> lock(mu_);
        auto it = cached_moov_ranges_.find(key);
        if (it != cached_moov_ranges_.end()) {
            if (out_exact_moov) *out_exact_moov = true;
            if (out_faststart) *out_faststart = it->second.faststart;
            if (it->second.faststart) return false;
            if (out_tail_start) *out_tail_start = it->second.start_piece;
            if (out_tail_end) *out_tail_end = it->second.end_piece;
            return true;
        }
    }

    // 头部首片落盘后立即解析 MP4 顶层 box，精准锁定 moov 所在分片范围
    if (target.handle.have_piece(lt::piece_index_t(head_start)) && !target.full_path.empty()) {
        std::int64_t moov_s = 0;
        std::int64_t moov_e = 0;
        bool faststart = false;
        if (probe_mp4_moov_bytes(target.full_path, target.file_size, &moov_s, &moov_e, &faststart) && moov_e > moov_s) {
            MoovRange mr;
            mr.faststart = faststart;
            mr.start_piece = clamp_piece((file_start + moov_s) / pl);
            mr.end_piece = clamp_piece((file_start + moov_e - 1) / pl);
            {
                std::lock_guard<std::mutex> lock(mu_);
                cached_moov_ranges_[key] = mr;
            }
            if (out_exact_moov) *out_exact_moov = true;
            if (out_faststart) *out_faststart = faststart;
            if (faststart) return false;
            if (out_tail_start) *out_tail_start = mr.start_piece;
            if (out_tail_end) *out_tail_end = mr.end_piece;
            return true;
        }
    }

    // 首片未完成或非 MP4：大文件（≥4 MiB 分片）仅先取末尾最多 2 片，避免盲目拉取 32 MiB 摊薄带宽
    const std::int64_t fallback_cap = pl >= (4LL * 1024 * 1024)
        ? std::min<std::int64_t>(2LL * pl, kTailPrefetchLarge)
        : tail_prefetch_for_file(target.file_size);
    const std::int64_t tail_bytes = std::min(fallback_cap, target.file_size);
    if (out_tail_start) *out_tail_start = clamp_piece(std::max(file_start, file_end - tail_bytes) / pl);
    if (out_tail_end) *out_tail_end = clamp_piece((file_end - 1) / pl);
    if (out_exact_moov) *out_exact_moov = false;
    if (out_faststart) *out_faststart = false;
    return true;
}

void TorrentEngine::apply_file_middle_priority(
    const StreamTarget& target,
    int head_end,
    int tail_start,
    int tail_end,
    lt::download_priority_t prio
) {
    auto ti = target.handle.torrent_file();
    if (!ti) return;
    const std::int64_t pl = ti->piece_length();
    if (pl <= 0) return;
    const int total = ti->num_pieces();
    const auto clamp_piece = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, total - 1));
    };
    const int file_first = clamp_piece(target.file_offset_in_torrent / pl);
    const int file_last = clamp_piece((target.file_offset_in_torrent + target.file_size - 1) / pl);
    for (int p = file_first; p <= file_last; ++p) {
        if (p <= head_end) continue;
        if (tail_start >= 0 && p >= tail_start && p <= tail_end) continue;
        const lt::piece_index_t pi(p);
        if (target.handle.have_piece(pi)) continue;
        if (target.handle.piece_priority(pi) != prio) {
            target.handle.piece_priority(pi, prio);
        }
    }
}

void TorrentEngine::notify_piece_finished(const lt::torrent_handle& h) {
    if (!h.is_valid() || !h.torrent_file()) return;
    const std::string hex = hash_hex_of(h);
    std::vector<int> active_files;
    {
        std::lock_guard<std::mutex> lock(mu_);
        if (startup_gate_active_.empty()) return;
        const std::string prefix = hex + ":";
        for (const auto& key : startup_gate_active_) {
            if (key.rfind(prefix, 0) == 0) {
                try {
                    active_files.push_back(std::stoi(key.substr(prefix.size())));
                } catch (...) {
                }
            }
        }
    }
    if (active_files.empty()) return;
    for (int fi : active_files) {
        StreamTarget target;
        if (resolve_stream_target(hex, fi, &target)) {
            prewarm_file_metadata(target);
        }
    }
}

bool TorrentEngine::is_tail_region(const StreamTarget& target, std::int64_t file_pos) const {
    if (!target.handle.is_valid() || target.file_size <= 0) return false;
    auto ti = target.handle.torrent_file();
    if (!ti) return false;
    const std::int64_t pl = ti->piece_length();
    if (pl <= 0) return false;
    const int total = ti->num_pieces();
    const auto clamp_piece = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, total - 1));
    };
    const std::int64_t file_start = target.file_offset_in_torrent;
    const std::int64_t file_end = file_start + target.file_size;
    const std::int64_t clamped_pos = std::clamp<std::int64_t>(file_pos, 0, target.file_size - 1);
    const int cur_p = clamp_piece((file_start + clamped_pos) / pl);
    const std::int64_t tail_bytes = std::min(tail_prefetch_for_file(target.file_size), target.file_size);
    const int tail_start = clamp_piece(std::max(file_start, file_end - tail_bytes) / pl);
    const int tail_end = clamp_piece((file_end - 1) / pl);
    return cur_p >= tail_start && cur_p <= tail_end;
}

void TorrentEngine::prewarm_torrent_file(const lt::torrent_handle& h, int file_index) {
    if (!h.is_valid() || !h.torrent_file()) return;
    auto ti = h.torrent_file();
    if (file_index < 0 || file_index >= ti->num_files()) return;
    const auto& storage = ti->layout();
    const lt::file_index_t fi(file_index);
    const auto st = h.status(lt::torrent_handle::query_save_path);
    StreamTarget target;
    target.handle = h;
    target.info_hash_hex = hash_hex_of(h);
    target.file_index = file_index;
    target.file_size = storage.file_size(fi);
    target.file_offset_in_torrent = storage.file_offset(fi);
    target.full_path = (fs::u8path(st.save_path) / fs::u8path(storage.file_path(fi))).u8string();
    if (target.file_size <= 0) return;
    prewarm_file_metadata(target);
}

void TorrentEngine::prewarm_file_metadata(const StreamTarget& target) {
    if (!target.handle.is_valid() || target.file_size <= 0) return;
    auto ti = target.handle.torrent_file();
    if (!ti) return;
    const std::int64_t pl = ti->piece_length();
    if (pl <= 0) return;
    const int total = ti->num_pieces();
    const auto clamp_piece = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, total - 1));
    };

    const std::int64_t file_start = target.file_offset_in_torrent;
    const int head_start = clamp_piece(file_start / pl);
    const int head_end = clamp_piece((file_start + std::min(kHeadPrefetchBytes, target.file_size) - 1) / pl);
    int tail_start = -1;
    int tail_end = -1;
    bool exact_moov = false;
    bool faststart = false;
    const bool has_tail = resolve_meta_tail_pieces(target, &tail_start, &tail_end, &exact_moov, &faststart);

    target.handle.set_flags(lt::torrent_flags::sequential_download);

    std::vector<int> missing_head;
    std::vector<int> missing_tail;
    collect_missing_meta_pieces(
        target.handle, head_start, head_end, has_tail, tail_start, tail_end, exact_moov,
        &missing_head, &missing_tail
    );

    const std::string key = target.info_hash_hex + ":" + std::to_string(target.file_index);
    if (missing_head.empty() && missing_tail.empty()) {
        bool was_gated = false;
        {
            std::lock_guard<std::mutex> lock(mu_);
            was_gated = startup_gate_active_.erase(key) > 0;
        }
        if (was_gated) {
            // 元信息全部就绪：立刻释放中部默认优先级并把当前起播片提权
            apply_file_middle_priority(target, head_end, -1, -1, lt::default_priority);
            prioritize_stream_range(target, 0, kLookaheadBytes, /*is_seek=*/false, /*is_metadata_only=*/false);
        }
        return;
    }

    bool entering_gate = false;
    {
        std::lock_guard<std::mutex> lock(mu_);
        entering_gate = startup_gate_active_.insert(key).second;
    }
    if (entering_gate || exact_moov) {
        // 起播元信息门控：非首尾分片置为 dont_download，杜绝节点在 moov 完成前跑去下载中部冷门片
        apply_file_middle_priority(target, head_end, has_tail ? tail_start : -1, has_tail ? tail_end : -1, lt::dont_download);
    }

    // 大分片（≥4 MiB）同时最多只挂 2 个 time-critical 分片，避免带宽摊薄导致“下了 50MB 却 0 片完成”
    const int max_critical = pl >= (4LL * 1024 * 1024) ? 2 : 3;
    assign_meta_deadlines(target.handle, missing_head, missing_tail, max_critical, /*initial_assigned=*/0);
}

std::uint64_t TorrentEngine::register_stream_request(const StreamTarget& target) {
    std::lock_guard<std::mutex> lock(mu_);
    const std::string key = target.info_hash_hex + ":" + std::to_string(target.file_index);
    return ++stream_generations_[key];
}

bool TorrentEngine::is_stream_generation_current(const StreamTarget& target, std::uint64_t gen) const {
    std::lock_guard<std::mutex> lock(mu_);
    const std::string key = target.info_hash_hex + ":" + std::to_string(target.file_index);
    const auto it = stream_generations_.find(key);
    return it == stream_generations_.end() || it->second == gen;
}

void TorrentEngine::prioritize_stream_range(
    const StreamTarget& target,
    std::int64_t file_pos,
    std::int64_t bytes_hint,
    bool is_seek,
    bool is_metadata_only
) {
    if (!target.handle.is_valid() || target.file_size <= 0) return;
    auto ti = target.handle.torrent_file();
    if (!ti) return;
    const std::int64_t pl = ti->piece_length();
    if (pl <= 0) return;

    const int total = ti->num_pieces();
    const auto clamp_piece = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, total - 1));
    };

    const std::int64_t file_start = target.file_offset_in_torrent;
    const std::int64_t clamped_pos = std::clamp<std::int64_t>(file_pos, 0, target.file_size - 1);
    const int cur_p = clamp_piece((file_start + clamped_pos) / pl);
    // Range: bytes=0- 传入的 bytes_hint 可能是整部电影体积（数 GB），
    // 必须钳制前瞻窗口在 32~64 MiB，否则所有分片都会被提权并退化为全局 rarest-first
    const std::int64_t window_bytes = std::clamp<std::int64_t>(bytes_hint, kLookaheadBytes, kMaxLookaheadBytes);
    const int lookahead_end = clamp_piece((file_start + std::min(clamped_pos + window_bytes, target.file_size - 1)) / pl);
    const int head_start = clamp_piece(file_start / pl);
    const int head_end = clamp_piece((file_start + std::min(kHeadPrefetchBytes, target.file_size) - 1) / pl);
    int tail_start = -1;
    int tail_end = -1;
    bool exact_moov = false;
    bool faststart = false;
    const bool has_tail = resolve_meta_tail_pieces(target, &tail_start, &tail_end, &exact_moov, &faststart);

    // 边下边播期间启用顺序下载，避免带宽分散到中部随机分片
    target.handle.set_flags(lt::torrent_flags::sequential_download);

    std::vector<int> missing_head;
    std::vector<int> missing_tail;
    collect_missing_meta_pieces(
        target.handle, head_start, head_end, has_tail, tail_start, tail_end, exact_moov,
        &missing_head, &missing_tail
    );

    const bool is_tail_probe = is_metadata_only || (has_tail && cur_p >= tail_start && cur_p <= tail_end);
    const std::string key = target.info_hash_hex + ":" + std::to_string(target.file_index);
    const bool meta_pending = !missing_head.empty() || !missing_tail.empty();
    const bool is_mid_seek = is_seek && !is_tail_probe && cur_p > head_end + 1;

    if (meta_pending && !is_mid_seek) {
        // 起播门控期间清空之前可能残留的 mdat deadline（如 piece 1/2），100% 聚焦 head 与 exact moov
        bool entering_gate = false;
        {
            std::lock_guard<std::mutex> lock(mu_);
            entering_gate = startup_gate_active_.insert(key).second;
            last_stream_piece_[key] = cur_p;
        }
        if (entering_gate || is_tail_probe) {
            target.handle.clear_piece_deadlines();
            apply_file_middle_priority(target, head_end, has_tail ? tail_start : -1, has_tail ? tail_end : -1, lt::dont_download);
        }
        const int max_critical = pl >= (4LL * 1024 * 1024) ? 2 : 3;
        int assigned = 0;
        if (is_tail_probe && !target.handle.have_piece(lt::piece_index_t(cur_p))) {
            const lt::piece_index_t pi(cur_p);
            target.handle.piece_priority(pi, lt::top_priority);
            target.handle.set_piece_deadline(pi, 0);
            ++assigned;
        }
        assign_meta_deadlines(
            target.handle, missing_head, missing_tail, max_critical, assigned,
            /*skip_piece=*/is_tail_probe ? cur_p : -1
        );
        return;
    }

    // 若刚退出起播门控，恢复整个文件的默认优先级
    bool left_gate = false;
    int old_p = -1;
    {
        std::lock_guard<std::mutex> lock(mu_);
        left_gate = startup_gate_active_.erase(key) > 0;
        if (!is_tail_probe) {
            auto it = last_stream_piece_.find(key);
            if (is_seek && it != last_stream_piece_.end() && std::abs(cur_p - it->second) > 2) {
                old_p = it->second;
                target.handle.clear_piece_deadlines();
            }
            last_stream_piece_[key] = cur_p;
        }
    }
    if (left_gate) {
        apply_file_middle_priority(target, head_end, has_tail ? tail_start : -1, has_tail ? tail_end : -1, lt::default_priority);
    }

    if (old_p >= 0) {
        const int old_end = clamp_piece(old_p + static_cast<int>((kMaxLookaheadBytes + pl - 1) / pl));
        for (int p = old_p; p <= old_end; ++p) {
            const bool keep_head = p >= head_start && p <= head_end;
            const bool keep_tail = has_tail && p >= tail_start && p <= tail_end;
            const bool keep_cur = p >= cur_p && p <= lookahead_end;
            if (!keep_head && !keep_tail && !keep_cur && target.handle.piece_priority(lt::piece_index_t(p)) > lt::default_priority) {
                target.handle.piece_priority(lt::piece_index_t(p), lt::default_priority);
            }
        }
    }

    // 正常播放 / 中段 Seek 调度：大分片（≥4 MiB）控制活跃 time-critical 上限避免摊薄
    const int max_critical = pl >= (4LL * 1024 * 1024) ? 2 : 4;
    int assigned = 0;
    for (int p = cur_p; p <= lookahead_end && assigned < max_critical; ++p) {
        const lt::piece_index_t pi(p);
        if (target.handle.have_piece(pi)) continue;
        target.handle.piece_priority(pi, lt::top_priority);
        target.handle.set_piece_deadline(pi, assigned == 0 ? 0 : (assigned * 100));
        ++assigned;
    }

    for (int p : missing_head) {
        const lt::piece_index_t pi(p);
        target.handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical + 1) {
            target.handle.set_piece_deadline(pi, 180 + assigned * 30);
            ++assigned;
        }
    }
    for (int p : missing_tail) {
        const lt::piece_index_t pi(p);
        target.handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical + 1) {
            target.handle.set_piece_deadline(pi, 220 + assigned * 30);
            ++assigned;
        }
    }

    constexpr lt::download_priority_t kStreamHighPriority{6};
    for (int p = cur_p + 1; p <= lookahead_end; ++p) {
        const lt::piece_index_t pi(p);
        if (target.handle.have_piece(pi)) continue;
        const bool is_meta = (p >= head_start && p <= head_end) || (has_tail && p >= tail_start && p <= tail_end);
        if (!is_meta && target.handle.piece_priority(pi) < kStreamHighPriority) {
            target.handle.piece_priority(pi, kStreamHighPriority);
        }
    }
}

bool TorrentEngine::wait_for_piece(
    const lt::torrent_handle& h,
    lt::piece_index_t piece,
    std::chrono::milliseconds timeout,
    const std::function<bool()>& should_abort
) {
    const auto deadline = std::chrono::steady_clock::now() + timeout;
    while (running_.load()) {
        if (should_abort && should_abort()) {
            return false;
        }
        if (h.is_valid() && h.have_piece(piece)) {
            return true;
        }
        const auto now = std::chrono::steady_clock::now();
        if (now >= deadline) return false;
        std::unique_lock<std::mutex> wl(wait_state_->mu);
        if (wait_state_->closed) return false;
        wait_state_->cv.wait_until(wl, std::min(deadline, now + std::chrono::milliseconds(150)));
    }
    return false;
}

} // namespace magplay
