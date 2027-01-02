#include "engine.hpp"
#include "engine_helpers.hpp"

#include <algorithm>
#include <cctype>
#include <thread>

#include <libtorrent/announce_entry.hpp>
#include <libtorrent/add_torrent_params.hpp>
#include <libtorrent/download_priority.hpp>
#include <libtorrent/magnet_uri.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/torrent_info.hpp>
#include <libtorrent/torrent_status.hpp>

namespace lt = libtorrent;

namespace magplay {

std::string TorrentEngine::hash_hex_of(const lt::torrent_handle& h) const {
    return sha1_hex(h.info_hashes());
}

lt::torrent_handle TorrentEngine::find_handle(const std::string& id_or_hash) const {
    if (!session_) return {};
    const std::string target_lower = to_lower(id_or_hash);
    const bool is_num = !id_or_hash.empty() && id_or_hash.size() <= 9 &&
        std::all_of(id_or_hash.begin(), id_or_hash.end(), [](unsigned char c) {
            return std::isdigit(c) != 0;
        });
    const int target_id = is_num ? std::stoi(id_or_hash) : -1;

    for (const auto& h : session_->get_torrents()) {
        if (!h.is_valid()) continue;
        // sha1_hex 恒输出小写十六进制，无需二次 to_lower 分配
        const std::string hex = sha1_hex(h.info_hashes());
        if (hex == target_lower) return h;
        if (target_id > 0) {
            auto it = hash_to_id_.find(hex);
            if (it != hash_to_id_.end() && it->second == target_id) return h;
        }
    }
    return {};
}

nlohmann::json TorrentEngine::serialize_details(const lt::torrent_handle& h, int numeric_id) const {
    const auto st = h.status(lt::torrent_handle::query_name | lt::torrent_handle::query_save_path);
    const std::string hex = sha1_hex(h.info_hashes());
    nlohmann::json j;
    j["id"] = numeric_id;
    j["info_hash"] = hex;
    j["name"] = st.name;
    j["output_folder"] = st.save_path;

    auto ti = h.torrent_file();
    if (ti) {
        nlohmann::json files = nlohmann::json::array();
        const auto& storage = ti->layout();
        const auto prios = h.get_file_priorities();
        for (lt::file_index_t i(0); i < storage.end_file(); ++i) {
            const int idx = static_cast<int>(i);
            const std::string rel = storage.file_path(i);
            nlohmann::json comps = nlohmann::json::array();
            for (const auto& part : fs::u8path(rel)) {
                comps.push_back(part.u8string());
            }
            const bool included = idx >= static_cast<int>(prios.size()) || prios[idx] != lt::dont_download;
            files.push_back({
                {"name", std::string(storage.file_name(i))},
                {"components", std::move(comps)},
                {"length", storage.file_size(i)},
                {"included", included},
            });
        }
        j["files"] = std::move(files);
    }

    j["stats"] = {
        {"state", st.flags & lt::torrent_flags::paused ? "paused" : (st.has_metadata ? "live" : "initializing")},
        {"error", st.errc ? nlohmann::json(st.errc.message()) : nlohmann::json(nullptr)},
        {"progress_bytes", st.total_wanted_done},
        {"uploaded_bytes", st.all_time_upload},
        {"total_bytes", st.total_wanted > 0 ? st.total_wanted : st.total},
        {"finished", st.is_finished},
    };
    return j;
}

nlohmann::json TorrentEngine::list_torrents() {
    std::lock_guard<std::mutex> lock(mu_);
    nlohmann::json arr = nlohmann::json::array();
    if (!session_) return {{"torrents", arr}};
    for (const auto& h : session_->get_torrents()) {
        if (!h.is_valid()) continue;
        const std::string hex = hash_hex_of(h);
        auto [it, inserted] = hash_to_id_.emplace(hex, next_id_);
        if (inserted) next_id_++;
        arr.push_back(serialize_details(h, it->second));
    }
    return {{"torrents", arr}};
}

nlohmann::json TorrentEngine::add_torrent(const nlohmann::json& body, std::string* err_out) {
    lt::torrent_handle h;
    std::string hex;
    int numeric_id = 0;
    const bool list_only = body.value("list_only", false);
    bool was_existing = false;
    const std::string magnet = body.value("uri", "");
    if (magnet.empty()) {
        if (err_out) *err_out = "Missing uri parameter";
        return {};
    }

    {
        std::lock_guard<std::mutex> lock(mu_);
        if (!session_) {
            if (err_out) *err_out = "Engine not started";
            return {};
        }
        lt::error_code ec;
        lt::add_torrent_params atp = lt::parse_magnet_uri(magnet, ec);
        if (ec) {
            if (err_out) *err_out = "Failed to parse magnet URI: " + ec.message();
            return {};
        }
        const std::string parsed_hex = sha1_hex(atp.info_hashes);
        was_existing = find_handle(parsed_hex).is_valid();

        atp.save_path = download_dir_;
        for (const auto& tr : default_trackers_) {
            if (!tr.empty()) atp.trackers.push_back(tr);
        }
        if (body.contains("trackers") && body["trackers"].is_array()) {
            for (const auto& t : body["trackers"]) {
                if (t.is_string()) atp.trackers.push_back(t.get<std::string>());
            }
        }
        if (body.contains("initial_peers") && body["initial_peers"].is_array()) {
            for (const auto& p : body["initial_peers"]) {
                if (!p.is_string()) continue;
                lt::tcp::endpoint ep;
                if (parse_peer_endpoint(p.get<std::string>(), &ep)) {
                    atp.peers.push_back(ep);
                }
            }
        }
        if (list_only) {
            atp.flags |= lt::torrent_flags::default_dont_download;
        }
        if (body.contains("only_files") && body["only_files"].is_array()) {
            std::vector<lt::download_priority_t> prios;
            int max_idx = -1;
            for (const auto& x : body["only_files"]) {
                if (x.is_number_integer()) max_idx = std::max(max_idx, x.get<int>());
            }
            if (max_idx >= 0) {
                prios.assign(static_cast<std::size_t>(max_idx + 1), lt::dont_download);
                for (const auto& x : body["only_files"]) {
                    if (x.is_number_integer() && x.get<int>() >= 0) {
                        prios[static_cast<std::size_t>(x.get<int>())] = lt::default_priority;
                    }
                }
                atp.file_priorities = std::move(prios);
            }
        }
        h = session_->add_torrent(std::move(atp), ec);
        if (ec && !h.is_valid()) {
            if (err_out) *err_out = "Failed to add torrent: " + ec.message();
            return {};
        }
        // 已存在任务时主动连接新传入的 initial_peers
        if (was_existing && body.contains("initial_peers") && body["initial_peers"].is_array()) {
            for (const auto& p : body["initial_peers"]) {
                if (!p.is_string()) continue;
                lt::tcp::endpoint ep;
                if (parse_peer_endpoint(p.get<std::string>(), &ep)) {
                    h.connect_peer(ep);
                }
            }
        }
        hex = hash_hex_of(h);
        auto [it, inserted] = hash_to_id_.emplace(hex, next_id_);
        if (inserted) next_id_++;
        numeric_id = it->second;
    }

    // 同步等待元数据（最多 35s），对齐既有解析语义
    const auto deadline = std::chrono::steady_clock::now() + std::chrono::seconds(35);
    while (running_.load() && std::chrono::steady_clock::now() < deadline) {
        if (h.is_valid() && h.status(lt::torrent_handle::query_name).has_metadata) {
            break;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(150));
    }

    nlohmann::json details;
    nlohmann::json seen_peers = nlohmann::json::array();
    int prewarm_file_idx = -1;
    {
        std::lock_guard<std::mutex> lock(mu_);
        if (!h.is_valid()) {
            if (err_out) *err_out = "Torrent handle invalidated";
            return {};
        }
        details = serialize_details(h, numeric_id);
        std::vector<lt::peer_info> pinfo;
        h.get_peer_info(pinfo);
        for (const auto& p : pinfo) {
            seen_peers.push_back(format_endpoint(p.remote_endpoint()));
        }

        if (list_only && !was_existing && session_) {
            // 仅解析场景且原先不在任务池中：取出元数据与 seen_peers 后立即移除临时任务
            hash_to_id_.erase(hex);
            session_->remove_torrent(h, lt::remove_flags_t{});
        } else if (!list_only && body.contains("only_files") && body["only_files"].is_array() && h.torrent_file()) {
            std::vector<int> only;
            for (const auto& x : body["only_files"]) {
                if (x.is_number_integer()) only.push_back(x.get<int>());
            }
            const int num_files = h.torrent_file()->num_files();
            std::vector<lt::download_priority_t> prios(static_cast<std::size_t>(num_files), lt::dont_download);
            for (int idx : only) {
                if (idx >= 0 && idx < num_files) prios[static_cast<std::size_t>(idx)] = lt::default_priority;
            }
            h.prioritize_files(prios);
            h.save_resume_data(lt::torrent_handle::save_info_dict);
            if (!only.empty()) {
                prewarm_file_idx = only.front();
            }
        } else if (!list_only && h.torrent_file() && h.torrent_file()->num_files() == 1) {
            prewarm_file_idx = 0;
        }
    }
    // 必须在释放 mu_ 后执行预热，避免与 resolve_meta_tail_pieces/startup_gate_active_ 产生重入死锁
    if (prewarm_file_idx >= 0 && h.is_valid()) {
        prewarm_torrent_file(h, prewarm_file_idx);
    }

    return {
        {"id", numeric_id},
        {"details", std::move(details)},
        {"output_folder", download_dir_},
        {"seen_peers", std::move(seen_peers)},
    };
}

nlohmann::json TorrentEngine::get_torrent_details(const std::string& id_or_hash, bool* found) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) {
        if (found) *found = false;
        return {};
    }
    if (found) *found = true;
    const std::string hex = hash_hex_of(h);
    auto [it, inserted] = hash_to_id_.emplace(hex, next_id_);
    if (inserted) next_id_++;
    return serialize_details(h, it->second);
}

bool TorrentEngine::pause_torrent(const std::string& id_or_hash) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) return false;
    h.unset_flags(lt::torrent_flags::auto_managed);
    h.pause();
    if (h.status(lt::torrent_handle::query_name).has_metadata) {
        h.save_resume_data(lt::torrent_handle::save_info_dict);
    }
    return true;
}

bool TorrentEngine::resume_torrent(const std::string& id_or_hash) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) return false;
    h.set_flags(lt::torrent_flags::auto_managed);
    h.resume();
    return true;
}

bool TorrentEngine::delete_torrent(const std::string& id_or_hash, bool delete_files) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(id_or_hash);
    if (!h.is_valid()) return false;
    const std::string hex = hash_hex_of(h);
    const std::string save_path = h.status(lt::torrent_handle::query_save_path).save_path;
    const std::string prefix = hex + ":";
    hash_to_id_.erase(hex);
    erase_map_by_prefix(cached_moov_ranges_, prefix);
    erase_set_by_prefix(startup_gate_active_, prefix);
    erase_map_by_prefix(last_stream_piece_, prefix);
    erase_map_by_prefix(stream_generations_, prefix);
    std::error_code ec;
    fs::remove(fs::u8path(resume_dir_) / (hex + ".fastresume"), ec);
    session_->remove_torrent(h, delete_files ? lt::session::delete_files : lt::remove_flags_t{});
    if (delete_files) {
        if (!save_path.empty()) {
            fs::remove(fs::u8path(save_path) / ("." + hex + ".parts"), ec);
        }
        if (!download_dir_.empty()) {
            fs::remove(fs::u8path(download_dir_) / ("." + hex + ".parts"), ec);
        }
    }
    return true;
}

bool TorrentEngine::update_only_files(const std::string& id_or_hash, const std::vector<int>& only_files) {
    lt::torrent_handle h;
    {
        std::lock_guard<std::mutex> lock(mu_);
        h = find_handle(id_or_hash);
        if (!h.is_valid() || !h.torrent_file()) return false;
        const int num_files = h.torrent_file()->num_files();
        std::vector<lt::download_priority_t> prios(static_cast<std::size_t>(num_files), lt::dont_download);
        for (int idx : only_files) {
            if (idx >= 0 && idx < num_files) prios[static_cast<std::size_t>(idx)] = lt::default_priority;
        }
        h.prioritize_files(prios);
        h.save_resume_data(lt::torrent_handle::save_info_dict);
    }
    // prioritize_files() 会重置单分片优先级，释放 mu_ 后立即恢复首尾元信息预热
    if (!only_files.empty() && h.is_valid()) {
        prewarm_torrent_file(h, only_files.front());
    }
    return true;
}

nlohmann::json TorrentEngine::reannounce_torrent(
    const std::string& info_hash_hex,
    const std::vector<std::string>& trackers
) {
    std::lock_guard<std::mutex> lock(mu_);
    auto h = find_handle(info_hash_hex);
    if (!h.is_valid()) {
        return {
            {"ok", false},
            {"info_hash", info_hash_hex},
            {"error", "No matching active torrent found"},
        };
    }
    for (const auto& tr : trackers) {
        if (!tr.empty()) {
            h.add_tracker(lt::announce_entry(tr));
        }
    }
    h.force_reannounce(0, -1, lt::torrent_handle::ignore_min_interval);
    h.force_dht_announce();

    // 从 libtorrent 真实 Tracker 列表读取最近汇报状态，而非填假计数
    const auto entries = h.trackers();
    nlohmann::json details = nlohmann::json::array();
    int checked = 0;
    int succeeded = 0;
    int peers_found = 0;
    for (const auto& entry : entries) {
        ++checked;
        bool ok = false;
        int peers = 0;
        std::string err_msg;
        for (const auto& ep : entry.endpoints) {
            for (const auto& info : ep.info_hashes) {
                if (info.scrape_complete >= 0 || info.scrape_incomplete >= 0) {
                    peers = std::max(peers, std::max(0, info.scrape_complete) + std::max(0, info.scrape_incomplete));
                    ok = true;
                }
                if (info.last_error) {
                    err_msg = info.last_error.message();
                } else if (!info.updating && info.fails == 0) {
                    ok = true;
                }
            }
        }
        if (ok) ++succeeded;
        peers_found = std::max(peers_found, peers);
        details.push_back({
            {"url", entry.url},
            {"ok", ok},
            {"peers", peers},
            {"error", err_msg.empty() ? nlohmann::json(nullptr) : nlohmann::json(err_msg)},
        });
    }

    return {
        {"ok", true},
        {"info_hash", info_hash_hex},
        {"peers_found", peers_found},
        {"trackers_checked", checked},
        {"trackers_succeeded", succeeded},
        {"message", "Re-announced to libtorrent trackers & DHT (" + std::to_string(succeeded) + "/" + std::to_string(checked) + ")"},
        {"details", std::move(details)},
    };
}

} // namespace magplay
