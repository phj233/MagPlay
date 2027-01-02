#include "engine.hpp"
#include "engine_helpers.hpp"

#include <algorithm>

#include <libtorrent/announce_entry.hpp>
#include <libtorrent/download_priority.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/torrent_info.hpp>
#include <libtorrent/torrent_status.hpp>

namespace lt = libtorrent;

namespace magplay {

bool TorrentEngine::set_sequential_download(const std::string& id_or_hash, bool enabled) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) return false;
    if (enabled) {
        h.set_flags(lt::torrent_flags::sequential_download);
    } else {
        h.unset_flags(lt::torrent_flags::sequential_download);
    }
    return true;
}

bool TorrentEngine::set_piece_priority_range(const std::string& id_or_hash, int start_piece, int end_piece, int priority) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid() || !h.torrent_file()) return false;
    const int total = h.torrent_file()->num_pieces();
    if (total <= 0) return false;
    const int s = std::clamp(start_piece, 0, total - 1);
    const int e = std::clamp(end_piece, s, total - 1);
    const auto prio = lt::download_priority_t(static_cast<std::uint8_t>(std::clamp(priority, 0, 7)));
    for (int p = s; p <= e; ++p) {
        h.piece_priority(lt::piece_index_t(p), prio);
    }
    return true;
}

nlohmann::json TorrentEngine::get_torrent_trackers(const std::string& id_or_hash, bool* found) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    const auto now = lt::clock_type::now();
    nlohmann::json arr = nlohmann::json::array();
    for (const auto& t : h.trackers()) {
        int next_sec = 0;
        bool working = false;
        int fails = 0;
        std::string msg;
        for (const auto& ep : t.endpoints) {
            const auto& ih = ep.info_hashes[lt::protocol_version::V1];
            if (ih.updating) {
                msg = "updating";
            }
            if (ih.last_error) {
                if (msg.empty()) msg = ih.last_error.message();
            } else if (ih.complete_sent) {
                working = true;
            }
            if (!ih.message.empty()) {
                msg = ih.message;
            }
            fails = std::max(fails, static_cast<int>(ih.fails));
            const auto rem = std::chrono::duration_cast<std::chrono::seconds>(
                ih.next_announce - now
            ).count();
            if (rem > 0) next_sec = static_cast<int>(rem);
        }
        arr.push_back({
            {"url", t.url},
            {"tier", t.tier},
            {"working", working},
            {"fails", fails},
            {"next_announce_sec", next_sec},
            {"message", msg}
        });
    }
    return {{"count", arr.size()}, {"trackers", std::move(arr)}};
}

nlohmann::json TorrentEngine::get_piece_summary(
    const std::string& id_or_hash,
    int file_index,
    std::int64_t offset_bytes,
    bool* found
) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid() || !h.torrent_file()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    auto ti = h.torrent_file();
    const int total = ti->num_pieces();
    const std::int64_t pl = ti->piece_length();
    const auto st = h.status(lt::torrent_handle::query_pieces);
    const auto& storage = ti->layout();
    const int fi_idx = std::clamp(file_index, 0, std::max(0, storage.num_files() - 1));
    const auto fi = lt::file_index_t(fi_idx);
    const std::int64_t file_offset = storage.file_offset(fi);
    const std::int64_t file_size = storage.file_size(fi);
    const std::int64_t file_end = file_offset + file_size;
    const auto clamp_p = [total](std::int64_t p) -> int {
        return static_cast<int>(std::clamp<std::int64_t>(p, 0, std::max(0, total - 1)));
    };

    const int head_start = clamp_p(file_offset / pl);
    const int head_end = clamp_p((file_offset + std::min(kHeadPrefetchBytes, file_size) - 1) / pl);
    const std::int64_t tail_bytes = std::min(tail_prefetch_for_file(file_size), file_size);
    const int tail_start = clamp_p(std::max(file_offset, file_end - tail_bytes) / pl);
    const int tail_end = clamp_p((file_end - 1) / pl);
    const int check_piece = clamp_p((file_offset + std::min(std::max<std::int64_t>(0, offset_bytes), std::max<std::int64_t>(0, file_size - 1))) / pl);

    const std::string cursor_key = hash_hex_of(h) + ":" + std::to_string(fi_idx);
    const auto cit = last_stream_piece_.find(cursor_key);
    const int cursor_piece = cit != last_stream_piece_.end() ? cit->second : check_piece;

    const auto has_p = [&st](int p) -> bool {
        return p >= 0 && st.pieces.get_bit(lt::piece_index_t(p));
    };

    // RLE 压缩已拥有分片区间（限制最多 64 段防止极端碎片撑爆 token）
    nlohmann::json have_ranges = nlohmann::json::array();
    int completed = 0;
    int run_start = -1;
    for (int p = 0; p < total; ++p) {
        if (has_p(p)) {
            ++completed;
            if (run_start < 0) run_start = p;
        } else if (run_start >= 0) {
            if (have_ranges.size() < 64) {
                have_ranges.push_back(nlohmann::json::array({run_start, p - 1}));
            }
            run_start = -1;
        }
    }
    if (run_start >= 0 && have_ranges.size() < 64) {
        have_ranges.push_back(nlohmann::json::array({run_start, total - 1}));
    }

    int contiguous = 0;
    for (int p = check_piece; p < total && has_p(p); ++p) {
        ++contiguous;
    }

    nlohmann::json missing_head = nlohmann::json::array();
    for (int p = head_start; p <= head_end; ++p) {
        if (!has_p(p)) missing_head.push_back(p);
    }
    nlohmann::json missing_tail = nlohmann::json::array();
    for (int p = tail_start; p <= tail_end; ++p) {
        if (!has_p(p)) missing_tail.push_back(p);
    }
    nlohmann::json missing_after_cursor = nlohmann::json::array();
    for (int p = cursor_piece; p < total && missing_after_cursor.size() < 16; ++p) {
        if (!has_p(p)) missing_after_cursor.push_back(p);
    }

    const bool sequential = static_cast<bool>(st.flags & lt::torrent_flags::sequential_download);
    return {
        {"file_index", fi_idx},
        {"file_size", file_size},
        {"piece_length", pl},
        {"total_pieces", total},
        {"completed_pieces", completed},
        {"sequential_download", sequential},
        {"check_piece", check_piece},
        {"check_piece_ready", has_p(check_piece)},
        {"cursor_piece", cursor_piece},
        {"contiguous_pieces", contiguous},
        {"contiguous_bytes_est", static_cast<std::int64_t>(contiguous) * pl},
        {"head_range", nlohmann::json::array({head_start, head_end})},
        {"tail_range", nlohmann::json::array({tail_start, tail_end})},
        {"have_head", missing_head.empty()},
        {"have_tail", missing_tail.empty()},
        {"missing_head", std::move(missing_head)},
        {"missing_tail", std::move(missing_tail)},
        {"missing_after_cursor", std::move(missing_after_cursor)},
        {"have_ranges", std::move(have_ranges)}
    };
}

nlohmann::json TorrentEngine::get_peer_debug_list(const std::string& id_or_hash, bool* found) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) {
        if (found) *found = false;
        return nlohmann::json::array();
    }
    if (found) *found = true;
    std::vector<lt::peer_info> peers;
    h.get_peer_info(peers);
    auto ti = h.torrent_file();
    const int total_pieces = ti ? ti->num_pieces() : 0;

    nlohmann::json arr = nlohmann::json::array();
    for (const auto& p : peers) {
        const bool is_utp = static_cast<bool>(p.flags & lt::peer_info::utp_socket);
        const bool is_seed = static_cast<bool>(p.flags & lt::peer_info::seed);
        const bool is_choked = static_cast<bool>(p.flags & lt::peer_info::remote_choked);
        const bool is_conn = static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake));
        const bool is_enc = static_cast<bool>(p.flags & (lt::peer_info::rc4_encrypted | lt::peer_info::plaintext_encrypted));
        const int have = p.pieces.count();
        const double progress = total_pieces > 0 ? static_cast<double>(have) / static_cast<double>(total_pieces) : 0.0;
        arr.push_back({
            {"addr", format_endpoint(p.remote_endpoint())},
            {"client", p.client},
            {"proto", is_utp ? "utp" : "tcp"},
            {"state", is_conn ? "connecting" : "live"},
            {"progress", progress},
            {"down_bps", static_cast<std::int64_t>(p.down_speed)},
            {"up_bps", static_cast<std::int64_t>(p.up_speed)},
            {"total_down", static_cast<std::int64_t>(p.total_download)},
            {"total_up", static_cast<std::int64_t>(p.total_upload)},
            {"queued", p.download_queue_length},
            {"choked", is_choked},
            {"seed", is_seed},
            {"encrypted", is_enc},
            {"fails", p.failcount}
        });
    }
    return arr;
}

nlohmann::json TorrentEngine::get_stats_v1(const std::string& id_or_hash, bool* found) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    const auto st = h.status();
    std::vector<lt::peer_info> peers;
    h.get_peer_info(peers);
    int real_connecting = 0;
    for (const auto& p : peers) {
        if (static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake))) {
            ++real_connecting;
        }
    }
    const bool paused = static_cast<bool>(st.flags & lt::torrent_flags::paused);
    const std::int64_t total = st.total_wanted > 0 ? st.total_wanted : st.total;
    const std::int64_t remaining = std::max<std::int64_t>(0, total - st.total_wanted_done);
    const double down_mbps = static_cast<double>(st.download_payload_rate) * 8.0 / 1000000.0;
    const double up_mbps = static_cast<double>(st.upload_payload_rate) * 8.0 / 1000000.0;
    const std::string eta = format_duration_eta(remaining, st.download_payload_rate);

    return {
        {"state", paused ? "paused" : (st.has_metadata ? "live" : "initializing")},
        {"error", st.errc ? nlohmann::json(st.errc.message()) : nlohmann::json(nullptr)},
        {"progress_bytes", st.total_wanted_done},
        {"uploaded_bytes", st.all_time_upload},
        {"total_bytes", total},
        {"finished", st.is_finished},
        {"live", {
            {"snapshot", {
                {"fetched_bytes", st.total_payload_download},
                {"uploaded_bytes", st.total_payload_upload},
                {"downloaded_and_checked_pieces", st.num_pieces},
                {"peer_stats", {
                    {"live", st.num_peers},
                    {"live_seeders", st.num_seeds},
                    {"connecting", real_connecting},
                    {"queued", st.connect_candidates},
                    {"dead", 0},
                    {"seen", st.list_peers},
                }},
            }},
            {"download_speed", {{"mbps", down_mbps}}},
            {"upload_speed", {{"mbps", up_mbps}}},
            {"time_remaining", eta.empty() ? nlohmann::json(nullptr) : nlohmann::json({{"human_readable", eta}})},
        }},
    };
}

nlohmann::json TorrentEngine::get_peer_stats(const std::string& id_or_hash, bool* found) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    std::vector<lt::peer_info> peers;
    h.get_peer_info(peers);
    auto ti = h.torrent_file();
    const int total_pieces = ti ? ti->num_pieces() : 0;

    nlohmann::json map = nlohmann::json::object();
    for (const auto& p : peers) {
        const bool is_utp = static_cast<bool>(p.flags & lt::peer_info::utp_socket);
        const bool is_seeder = static_cast<bool>(p.flags & lt::peer_info::seed);
        const bool is_choked = static_cast<bool>(p.flags & lt::peer_info::remote_choked);
        const bool is_connecting = static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake));
        const int have_pieces = p.pieces.count();
        map[format_endpoint(p.remote_endpoint())] = {
            {"state", is_connecting ? "connecting" : "live"},
            {"conn_kind", is_utp ? "utp" : "tcp"},
            {"client_name", p.client},
            {"is_seeder", is_seeder},
            {"have_pieces", have_pieces},
            {"total_pieces", total_pieces},
            {"i_am_choked", is_choked},
            {"inflight_requests", p.download_queue_length},
            {"counters", {
                {"fetched_bytes", p.total_download},
                {"uploaded_bytes", p.total_upload},
                {"downloaded_and_checked_pieces", 0},
                {"errors", p.failcount},
            }},
        };
    }
    return {{"peers", std::move(map)}};
}

std::vector<uint8_t> TorrentEngine::get_haves_bitmap(
    const std::string& id_or_hash,
    int* total_pieces,
    int* completed_pieces,
    bool* found
) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid() || !h.torrent_file()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    const auto st = h.status(lt::torrent_handle::query_pieces);
    const int total = h.torrent_file()->num_pieces();
    const std::size_t byte_len = static_cast<std::size_t>((total + 7) / 8);
    std::vector<uint8_t> bitmap(byte_len, 0);
    int completed = 0;
    for (int i = 0; i < total; ++i) {
        if (st.pieces.get_bit(lt::piece_index_t(i))) {
            bitmap[static_cast<std::size_t>(i / 8)] |= static_cast<uint8_t>(0x80u >> (i % 8));
            completed++;
        }
    }
    if (total_pieces) *total_pieces = total;
    if (completed_pieces) *completed_pieces = completed;
    return bitmap;
}

void TorrentEngine::get_aggregate_rates(std::int64_t* download_bps, std::int64_t* upload_bps) const {
    std::int64_t down = 0;
    std::int64_t up = 0;
    std::lock_guard<std::mutex> lock(mu_);
    if (session_) {
        for (const auto& h : session_->get_torrents()) {
            if (!h.is_valid()) continue;
            const auto st = h.status(lt::torrent_handle::query_name);
            down += st.download_payload_rate;
            up += st.upload_payload_rate;
        }
    }
    if (download_bps) *download_bps = down;
    if (upload_bps) *upload_bps = up;
}

} // namespace magplay
