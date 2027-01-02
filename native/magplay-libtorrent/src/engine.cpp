#include "engine.hpp"
#include "engine_helpers.hpp"
#include "http_server.hpp"

#include <algorithm>
#include <filesystem>
#include <limits>

#ifdef __ANDROID__
#include <android/log.h>
#endif

#include <libtorrent/address.hpp>
#include <libtorrent/alert_types.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/read_resume_data.hpp>
#include <libtorrent/session_params.hpp>
#include <libtorrent/settings_pack.hpp>
#include <libtorrent/torrent_status.hpp>
#include <libtorrent/write_resume_data.hpp>

namespace lt = libtorrent;

namespace magplay {

EngineConfig EngineConfig::from_json(const nlohmann::json& j) {
    EngineConfig c;
    if (!j.is_object()) return c;
    auto read_int = [&j](const char* k, int& dst, int lo, int hi) {
        if (auto it = j.find(k); it != j.end() && it->is_number_integer()) {
            dst = std::clamp(it->get<int>(), lo, hi);
        }
    };
    auto read_bool = [&j](const char* k, bool& dst) {
        if (auto it = j.find(k); it != j.end() && it->is_boolean()) dst = it->get<bool>();
    };
    auto read_str = [&j](const char* k, std::string& dst) {
        if (auto it = j.find(k); it != j.end() && it->is_string()) dst = it->get<std::string>();
    };

    read_int("peer_limit", c.peer_limit, 16, 512);
    read_int("max_request_window", c.max_request_window, 16, 1024);
    read_int("blocking_worker_threads", c.blocking_worker_threads, 0, 32);
    read_int("concurrent_init_limit", c.concurrent_init_limit, 0, 16);
    read_int("download_bps", c.download_bps, 0, std::numeric_limits<int>::max());
    read_int("upload_bps", c.upload_bps, 0, std::numeric_limits<int>::max());
    read_int("connect_timeout_sec", c.connect_timeout_sec, 3, 30);
    if (auto it = j.find("listen_port"); it != j.end() && it->is_number_integer()) {
        c.listen_port = it->get<int>();
    }
    read_bool("enable_dht", c.enable_dht);
    read_bool("enable_lsd", c.enable_lsd);
    read_bool("enable_utp", c.enable_utp);
    read_bool("enable_upnp", c.enable_upnp);
    read_bool("enable_natpmp", c.enable_natpmp);
    read_bool("enable_encryption", c.enable_encryption);
    read_bool("enable_webtorrent", c.enable_webtorrent);
    read_bool("enable_dht_aggressive", c.enable_dht_aggressive);
    read_bool("enable_anti_leech", c.enable_anti_leech);
    read_bool("enable_mcp", c.enable_mcp);
    read_bool("ipv4_only", c.ipv4_only);
    read_str("client_name_and_version", c.client_name);
    read_str("peer_id_prefix", c.peer_id_prefix);
    read_str("blocklist_url", c.blocklist_url);
    read_str("allowlist_url", c.allowlist_url);
    return c;
}

TorrentEngine& TorrentEngine::instance() {
    static TorrentEngine inst;
    return inst;
}

TorrentEngine::~TorrentEngine() {
    stop();
}

std::pair<bool, std::string> TorrentEngine::start(
    const std::string& download_dir,
    const std::vector<std::string>& default_trackers,
    const EngineConfig& cfg,
    uint16_t* out_port
) {
    std::lock_guard<std::mutex> lock(mu_);
    if (running_.load() && session_ && http_server_) {
        if (out_port) *out_port = port_.load();
        return {true, ""};
    }

    try {
        download_dir_ = download_dir;
        const fs::path download_path = fs::u8path(download_dir_);
        const fs::path session_path = download_path / ".magplay_session";
        const fs::path resume_path = session_path / "resume";
        session_dir_ = session_path.u8string();
        resume_dir_ = resume_path.u8string();
        // 启动时一次性建齐目录，避免 alert_loop 每次保存 resume 时重复发起 mkdir 系统调用
        fs::create_directories(download_path);
        fs::create_directories(resume_path);
        default_trackers_ = default_trackers;
        config_ = cfg;

        // 优先从 lt_dht.state 恢复上次保存的 DHT 路由表
        lt::session_params sparams;
        const auto dht_buf = read_file_bytes(session_path / "lt_dht.state");
        if (!dht_buf.empty()) {
            try {
                sparams = lt::read_session_params(dht_buf, lt::session_handle::save_dht_state);
            } catch (...) {
                sparams = lt::session_params{};
            }
        }

        lt::settings_pack& pack = sparams.settings;
        pack.set_int(lt::settings_pack::alert_mask,
                     lt::alert_category::status | lt::alert_category::error |
                     lt::alert_category::piece_progress | lt::alert_category::storage);

        const int port = (cfg.listen_port >= 1024 && cfg.listen_port <= 65535) ? cfg.listen_port : 0;
        const std::string listen_if = cfg.ipv4_only
            ? ("0.0.0.0:" + std::to_string(port))
            : ("0.0.0.0:" + std::to_string(port) + ",[::]:" + std::to_string(port));
        pack.set_str(lt::settings_pack::listen_interfaces, listen_if);

        pack.set_bool(lt::settings_pack::enable_dht, cfg.enable_dht);
        pack.set_bool(lt::settings_pack::enable_lsd, cfg.enable_lsd);
        pack.set_bool(lt::settings_pack::enable_upnp, cfg.enable_upnp);
        pack.set_bool(lt::settings_pack::enable_natpmp, cfg.enable_natpmp);
        pack.set_bool(lt::settings_pack::enable_incoming_utp, cfg.enable_utp);
        pack.set_bool(lt::settings_pack::enable_outgoing_utp, cfg.enable_utp);
        pack.set_bool(lt::settings_pack::enable_incoming_tcp, true);
        pack.set_bool(lt::settings_pack::enable_outgoing_tcp, true);

        // BEP 5 / 32 / 42: 增强 DHT 活跃探测、扩展路由表与 NodeID 安全校验
        pack.set_bool(lt::settings_pack::dht_aggressive_lookups, cfg.enable_dht_aggressive);
        pack.set_bool(lt::settings_pack::dht_extended_routing_table, cfg.enable_dht_aggressive);
        pack.set_bool(lt::settings_pack::dht_enforce_node_id, true);
        pack.set_bool(lt::settings_pack::dht_prefer_verified_node_ids, true);

#if !defined(TORRENT_USE_RTC) || TORRENT_USE_RTC != 0
        if (cfg.enable_webtorrent) {
            // libtorrent 2.1 要求 webtorrent_stun_server 为 hostname:port 格式（不带 stun: 前缀）
            pack.set_str(lt::settings_pack::webtorrent_stun_server, "stun.miwifi.com:3478");
            pack.set_int(lt::settings_pack::max_webtorrent_offers, 10);
        } else {
            pack.set_int(lt::settings_pack::max_webtorrent_offers, 0);
        }
#endif

        // 原生反吸血、坏块封禁与按回报率动态 unchoke（配合默认启用的 smart_ban 插件）
        pack.set_int(lt::settings_pack::seed_choking_algorithm, lt::settings_pack::anti_leech);
        pack.set_int(lt::settings_pack::choking_algorithm, lt::settings_pack::rate_based_choker);
        pack.set_bool(lt::settings_pack::ban_web_seeds, true);
        pack.set_bool(lt::settings_pack::allow_multiple_connections_per_ip, false);
        pack.set_bool(lt::settings_pack::allow_multiple_connections_per_pid, false);

        // BEP 6 / 12 / 17 / 19 / 29 / 55 加速参数
        pack.set_bool(lt::settings_pack::announce_to_all_trackers, true);
        pack.set_bool(lt::settings_pack::announce_to_all_tiers, true);
        pack.set_bool(lt::settings_pack::enable_ip_notifier, true);
        pack.set_bool(lt::settings_pack::strict_end_game_mode, false);
        pack.set_bool(lt::settings_pack::auto_manage_prefer_seeds, true);
        pack.set_int(lt::settings_pack::mixed_mode_algorithm, lt::settings_pack::peer_proportional);
        pack.set_int(lt::settings_pack::suggest_mode, lt::settings_pack::suggest_read_cache);
        pack.set_int(lt::settings_pack::connection_speed, 120);
        pack.set_int(lt::settings_pack::max_failcount, 2);
        pack.set_int(lt::settings_pack::handshake_timeout, 5);
        // 放宽空闲超时至 60s，避免误断开暂时 choke 我们但仍在队列中的稀缺 100% 做种节点
        pack.set_int(lt::settings_pack::inactivity_timeout, 60);
        pack.set_int(lt::settings_pack::max_peerlist_size, 4000);
        pack.set_int(lt::settings_pack::piece_timeout, 4);
        pack.set_int(lt::settings_pack::request_timeout, 5);
        pack.set_int(lt::settings_pack::request_queue_time, 2);
        // 活跃节点常在 20~45 个，cutoff 设为 15% 确保轮换真正触发，每 30s 淘汰 20% 慢速/choking 节点
        pack.set_int(lt::settings_pack::peer_turnover, 20);
        pack.set_int(lt::settings_pack::peer_turnover_cutoff, 15);
        pack.set_int(lt::settings_pack::peer_turnover_interval, 30);
        pack.set_int(lt::settings_pack::active_downloads, 16);
        pack.set_int(lt::settings_pack::active_seeds, 16);
        pack.set_int(lt::settings_pack::active_limit, 32);
        pack.set_int(lt::settings_pack::urlseed_wait_retry, 15);
        pack.set_int(lt::settings_pack::utp_target_delay, 100);
        pack.set_int(lt::settings_pack::recv_socket_buffer_size, 1024 * 1024);

        // 真实映射设置页并发与校验线程参数
        if (cfg.blocking_worker_threads > 0) {
            pack.set_int(lt::settings_pack::aio_threads, cfg.blocking_worker_threads);
        }
        if (cfg.concurrent_init_limit > 0) {
            pack.set_int(lt::settings_pack::active_checking, cfg.concurrent_init_limit);
        }

#ifdef MAGPLAY_HAS_OPENSSL
        const int enc_policy = cfg.enable_encryption
            ? lt::settings_pack::pe_enabled
            : lt::settings_pack::pe_disabled;
        pack.set_int(lt::settings_pack::in_enc_policy, enc_policy);
        pack.set_int(lt::settings_pack::out_enc_policy, enc_policy);
        pack.set_int(lt::settings_pack::allowed_enc_level, lt::settings_pack::pe_both);
#endif

        pack.set_int(lt::settings_pack::connections_limit, cfg.peer_limit);
        // 配合 allow_multiple_connections_per_pid=false 与 request_queue_time=2s，保留 ≥128 上限避免高速节点被卡在 512 KB/s
        pack.set_int(lt::settings_pack::max_out_request_queue, std::max(cfg.max_request_window, 128));
        pack.set_int(lt::settings_pack::peer_connect_timeout, cfg.connect_timeout_sec);
        pack.set_int(lt::settings_pack::download_rate_limit, cfg.download_bps);
        pack.set_int(lt::settings_pack::upload_rate_limit, cfg.upload_bps);

        pack.set_str(lt::settings_pack::dht_bootstrap_nodes,
                     "dht.transmissionbt.com:6881,dht.libtorrent.org:25401,router.bittorrent.com:6881,router.utorrent.com:6881,dht.aelitis.com:6881,router.silotis.us:6881");

        pack.set_str(lt::settings_pack::user_agent, cfg.client_name.empty() ? "MagPlay/0.7.1" : cfg.client_name);
        pack.set_str(lt::settings_pack::peer_fingerprint, cfg.peer_id_prefix.size() == 8 ? cfg.peer_id_prefix : "-MP0701-");

        session_ = std::make_shared<lt::session>(std::move(sparams));
        last_resume_save_ = std::chrono::steady_clock::now();

        {
            std::lock_guard<std::mutex> wl(wait_state_->mu);
            wait_state_->closed = false;
        }
        running_.store(true);
        alert_thread_ = std::thread(&TorrentEngine::alert_loop, this);

        load_resume_data();

        // 异步拉取 IP 黑白名单，避免离线/慢链阻塞引擎启动
        if (!cfg.blocklist_url.empty() || !cfg.allowlist_url.empty()) {
            const EngineConfig cfg_copy = cfg;
            if (ip_filter_thread_.joinable()) ip_filter_thread_.join();
            ip_filter_thread_ = std::thread([this, cfg_copy]() {
                apply_ip_filters(cfg_copy);
            });
        }

        http_server_ = std::make_unique<LocalHttpServer>(*this);
        uint16_t http_port = 0;
        std::string http_err;
        if (!http_server_->start(&http_port, &http_err)) {
            stop();
            return {false, http_err};
        }
        port_.store(http_port);
        mcp_enabled_.store(cfg.enable_mcp);
#ifdef __ANDROID__
        __android_log_print(
            ANDROID_LOG_INFO,
            "MagPlay",
            "engine started: http://127.0.0.1:%u (mcp=%s, endpoint=/mcp)",
            static_cast<unsigned int>(http_port),
            cfg.enable_mcp ? "on" : "off"
        );
#endif
        if (out_port) *out_port = http_port;
        return {true, ""};
    } catch (const std::exception& e) {
        stop();
        return {false, e.what()};
    }
}

void TorrentEngine::update_limits(int download_bps, int upload_bps) {
    std::lock_guard<std::mutex> lock(mu_);
    config_.download_bps = std::max(0, download_bps);
    config_.upload_bps = std::max(0, upload_bps);
    if (!session_) return;
    lt::settings_pack pack;
    pack.set_int(lt::settings_pack::download_rate_limit, config_.download_bps);
    pack.set_int(lt::settings_pack::upload_rate_limit, config_.upload_bps);
    session_->apply_settings(std::move(pack));
}

void TorrentEngine::trigger_save_resume_data(bool force_all) {
    if (!session_) return;
    for (const auto& h : session_->get_torrents()) {
        if (!h.is_valid()) continue;
        if (!h.status(lt::torrent_handle::query_name).has_metadata) continue;
        if (force_all || h.need_save_resume_data()) {
            h.save_resume_data(lt::torrent_handle::save_info_dict);
        }
    }
}

void TorrentEngine::save_dht_state() const {
    if (!session_) return;
    try {
        const auto state = session_->session_state(lt::session_handle::save_dht_state);
        const auto buf = lt::write_session_params_buf(state, lt::session_handle::save_dht_state);
        write_file_bytes(fs::u8path(session_dir_) / "lt_dht.state", buf);
    } catch (...) {
    }
}

void TorrentEngine::stop() {
    std::unique_ptr<LocalHttpServer> server;
    std::shared_ptr<lt::session> sess;
    {
        std::lock_guard<std::mutex> lock(mu_);
        if (!running_.load() && !session_ && !http_server_) {
            return;
        }
        // 停止前主动触发一次全量 fastresume 落盘，并短暂等待 alert 写入磁盘
        if (session_) {
            trigger_save_resume_data(true);
            const auto deadline = std::chrono::steady_clock::now() + std::chrono::milliseconds(1500);
            int pending = 0;
            for (const auto& h : session_->get_torrents()) {
                if (h.is_valid() && h.status(lt::torrent_handle::query_name).has_metadata) ++pending;
            }
            const fs::path resume_path = fs::u8path(resume_dir_);
            std::vector<lt::alert*> alerts;
            while (pending > 0 && std::chrono::steady_clock::now() < deadline) {
                alerts.clear();
                session_->wait_for_alert(std::chrono::milliseconds(100));
                session_->pop_alerts(&alerts);
                for (lt::alert* a : alerts) {
                    if (auto* rd = lt::alert_cast<lt::save_resume_data_alert>(a)) {
                        try {
                            const auto buf = lt::write_resume_data_buf(rd->params);
                            write_file_bytes(resume_path / (sha1_hex(rd->handle.info_hashes()) + ".fastresume"), buf);
                        } catch (...) {
                        }
                        --pending;
                    } else if (lt::alert_cast<lt::save_resume_data_failed_alert>(a) != nullptr) {
                        --pending;
                    }
                }
            }
            save_dht_state();
        }
        running_.store(false);
        {
            std::lock_guard<std::mutex> wl(wait_state_->mu);
            wait_state_->closed = true;
            wait_state_->cv.notify_all();
        }
        server = std::move(http_server_);
        sess = std::move(session_);
        port_.store(0);
    }

    if (server) server->stop();
    if (ip_filter_thread_.joinable()) ip_filter_thread_.join();
    if (alert_thread_.joinable()) alert_thread_.join();
    sess.reset();
}

uint16_t TorrentEngine::port() const {
    return port_.load();
}

bool TorrentEngine::notify_network_changed() {
    std::lock_guard<std::mutex> lock(mu_);
    if (!session_) return false;
    const auto now = std::chrono::steady_clock::now();
    if (last_net_sync_.time_since_epoch().count() != 0 &&
        now - last_net_sync_ < std::chrono::seconds(5)) {
        return false;
    }
    last_net_sync_ = now;
    session_->reopen_network_sockets(lt::session_handle::reopen_map_ports);
    for (auto& h : session_->get_torrents()) {
        if (h.is_valid()) {
            h.force_reannounce(0, -1, lt::torrent_handle::ignore_min_interval);
            h.force_dht_announce();
        }
    }
    return true;
}

std::string TorrentEngine::download_dir() const {
    std::lock_guard<std::mutex> lock(mu_);
    return download_dir_;
}

std::vector<std::string> TorrentEngine::default_trackers() const {
    std::lock_guard<std::mutex> lock(mu_);
    return default_trackers_;
}

EngineConfig TorrentEngine::current_config() const {
    std::lock_guard<std::mutex> lock(mu_);
    return config_;
}

int TorrentEngine::anti_leech_blocked_count() const {
    std::lock_guard<std::mutex> lock(mu_);
    return static_cast<int>(anti_leech_blocked_ips_.size());
}

void TorrentEngine::set_player_state(const nlohmann::json& state) {
    std::lock_guard<std::mutex> lock(player_state_mu_);
    player_state_ = state;
    player_state_updated_ = std::chrono::steady_clock::now();
}

nlohmann::json TorrentEngine::get_player_state() const {
    std::lock_guard<std::mutex> lock(player_state_mu_);
    if (player_state_.empty()) {
        return {{"active", false}};
    }
    auto copy = player_state_;
    const auto age_ms = std::chrono::duration_cast<std::chrono::milliseconds>(
        std::chrono::steady_clock::now() - player_state_updated_
    ).count();
    copy["active"] = age_ms < 10000;
    copy["age_ms"] = age_ms;
    return copy;
}

void TorrentEngine::set_app_settings(const nlohmann::json& settings) {
    std::lock_guard<std::mutex> lock(player_state_mu_);
    app_settings_ = settings;
    app_settings_updated_ = std::chrono::steady_clock::now();
}

nlohmann::json TorrentEngine::get_app_settings() const {
    std::lock_guard<std::mutex> lock(player_state_mu_);
    if (app_settings_.empty()) {
        return {{"synced", false}};
    }
    auto copy = app_settings_;
    const auto age_ms = std::chrono::duration_cast<std::chrono::milliseconds>(
        std::chrono::steady_clock::now() - app_settings_updated_
    ).count();
    copy["synced"] = true;
    copy["age_ms"] = age_ms;
    return copy;
}

void TorrentEngine::enqueue_settings_patch(const nlohmann::json& patch) {
    if (!patch.is_object() || patch.empty()) return;
    std::lock_guard<std::mutex> lock(player_state_mu_);
    pending_settings_patches_.push_back(patch);
}

nlohmann::json TorrentEngine::drain_settings_patches() {
    std::lock_guard<std::mutex> lock(player_state_mu_);
    if (pending_settings_patches_.empty()) {
        return nlohmann::json::array();
    }
    auto drained = std::move(pending_settings_patches_);
    pending_settings_patches_ = nlohmann::json::array();
    return drained;
}

void TorrentEngine::load_resume_data() {
    if (!session_) return;
    std::error_code ec;
    const fs::path resume_path = fs::u8path(resume_dir_);
    if (!fs::exists(resume_path, ec)) return;
    for (const auto& entry : fs::directory_iterator(resume_path, ec)) {
        if (!entry.is_regular_file() || entry.path().extension() != ".fastresume") continue;
        auto buf = read_file_bytes(entry.path());
        if (buf.empty()) continue;
        lt::error_code lec;
        lt::add_torrent_params atp = lt::read_resume_data(buf, lec);
        if (lec) continue;
        if (atp.save_path.empty()) atp.save_path = download_dir_;
        session_->async_add_torrent(std::move(atp));
    }
}

void TorrentEngine::apply_ip_filters(const EngineConfig& cfg) {
    lt::ip_filter filter;
    bool has_rules = false;
    if (!cfg.allowlist_url.empty()) {
        const std::string text = load_text_from_url_or_path(cfg.allowlist_url);
        if (!text.empty()) {
            // 白名单模式：先全局封禁，再放行匹配规则
            filter.add_rule(lt::address_v4::any(), lt::address_v4::broadcast(), lt::ip_filter::blocked);
            if (parse_ip_filter_lines(text, &filter, 0) > 0) {
                has_rules = true;
            } else {
                filter = lt::ip_filter{};
            }
        }
    }
    if (!cfg.blocklist_url.empty()) {
        const std::string text = load_text_from_url_or_path(cfg.blocklist_url);
        if (!text.empty() && parse_ip_filter_lines(text, &filter, lt::ip_filter::blocked) > 0) {
            has_rules = true;
        }
    }
    if (!has_rules) return;
    std::lock_guard<std::mutex> lock(mu_);
    user_ip_filter_ = std::move(filter);
    has_user_ip_filter_ = true;
    rebuild_ip_filter_locked();
}

void TorrentEngine::rebuild_ip_filter_locked() {
    if (!session_ || !running_.load()) return;
    if (!has_user_ip_filter_ && anti_leech_blocked_ips_.empty()) return;
    lt::ip_filter merged = has_user_ip_filter_ ? user_ip_filter_ : lt::ip_filter{};
    for (const auto& ip_str : anti_leech_blocked_ips_) {
        lt::error_code ec;
        const auto addr = lt::make_address(ip_str, ec);
        if (!ec) {
            merged.add_rule(addr, addr, lt::ip_filter::blocked);
        }
    }
    session_->set_ip_filter(std::move(merged));
}

void TorrentEngine::scan_anti_leech_peers() {
    std::shared_ptr<lt::session> sess;
    {
        std::lock_guard<std::mutex> lock(mu_);
        sess = session_;
        if (!config_.enable_anti_leech || anti_leech_blocked_ips_.size() >= 2048) return;
    }
    if (!sess) return;

    std::vector<lt::peer_info> peers;
    std::vector<std::string> newly_blocked;
    for (const auto& h : sess->get_torrents()) {
        if (!h.is_valid()) continue;
        const auto st = h.status(lt::torrent_handle::query_name);
        // 仅在下载未完成阶段启用积极反吸血，避免做种阶段误伤普通新节点
        if (st.is_finished || !st.has_metadata) continue;
        peers.clear();
        h.get_peer_info(peers);
        const bool crowded = peers.size() > 10;
        for (const auto& p : peers) {
            const bool is_seed = static_cast<bool>(p.flags & lt::peer_info::seed);
            const bool is_conn = static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake));
            if (is_seed || is_conn) continue;
            const bool sig_hit = is_leech_client(p);
            // 仅在连接较拥挤且累计上传 ≥ 4 MiB、零回传、进度为 0 时按行为拦截
            const bool behavior_hit = crowded &&
                p.total_upload >= (4LL * 1024 * 1024) &&
                p.total_download == 0 &&
                p.pieces.count() == 0;
            if (!sig_hit && !behavior_hit) continue;
            const auto ip = p.remote_endpoint().address();
            if (ip.is_loopback()) continue;
            // 归一化 IPv4-mapped IPv6（::ffff:x.x.x.x），同步拦截双栈吸血连接
            if (ip.is_v6() && ip.to_v6().is_v4_mapped()) {
                const auto v4 = lt::make_address_v4(lt::v4_mapped, ip.to_v6());
                newly_blocked.push_back(v4.to_string());
            }
            newly_blocked.push_back(ip.to_string());
        }
    }
    if (newly_blocked.empty()) return;

    std::lock_guard<std::mutex> lock(mu_);
    bool added = false;
    for (const auto& ip_str : newly_blocked) {
        if (anti_leech_blocked_ips_.size() >= 2048) break;
        if (anti_leech_blocked_ips_.insert(ip_str).second) {
            added = true;
        }
    }
    if (added) {
        rebuild_ip_filter_locked();
    }
}

void TorrentEngine::alert_loop() {
    // 复用容器，避免 10Hz alert 轮询循环持续堆分配
    std::vector<lt::alert*> alerts;
    std::vector<lt::torrent_handle> finished_handles;
    const fs::path resume_path = fs::u8path(resume_dir_);

    while (running_.load()) {
        std::shared_ptr<lt::session> sess;
        {
            std::lock_guard<std::mutex> lock(mu_);
            sess = session_;
        }
        if (!sess) break;
        // 在无锁状态下等待 alert，避免阻塞 HTTP/MCP/状态轮询线程
        sess->wait_for_alert(std::chrono::milliseconds(100));
        if (!running_.load()) break;
        alerts.clear();
        sess->pop_alerts(&alerts);

        bool should_scan_leech = false;
        bool should_auto_reannounce = false;
        {
            std::lock_guard<std::mutex> lock(mu_);
            const auto now = std::chrono::steady_clock::now();
            if (session_ && now - last_resume_save_ >= std::chrono::seconds(60)) {
                trigger_save_resume_data(false);
                last_resume_save_ = now;
            }
            const auto leech_interval = startup_gate_active_.empty()
                ? std::chrono::seconds(8)
                : std::chrono::seconds(3);
            if (session_ && config_.enable_anti_leech && now - last_anti_leech_scan_ >= leech_interval) {
                last_anti_leech_scan_ = now;
                should_scan_leech = true;
            }
            if (session_ && now - last_auto_reannounce_ >= std::chrono::seconds(30)) {
                last_auto_reannounce_ = now;
                should_auto_reannounce = true;
            }
        }
        if (should_scan_leech) {
            scan_anti_leech_peers();
        }
        if (should_auto_reannounce) {
            bool reopened = false;
            for (const auto& h : sess->get_torrents()) {
                if (!h.is_valid()) continue;
                const auto st = h.status(lt::torrent_handle::query_name);
                if (st.is_finished || (st.flags & lt::torrent_flags::paused) || !st.has_metadata) continue;
                // 活跃连接骤降至 ≤10 且低速时，先重开套接字恢复失效的 NAT/UDP 映射（60s 冷却）
                if (!reopened && st.num_peers <= 10 && st.download_payload_rate < 200 * 1024) {
                    const auto now = std::chrono::steady_clock::now();
                    bool allow_reopen = false;
                    {
                        std::lock_guard<std::mutex> lock(mu_);
                        if (last_net_sync_.time_since_epoch().count() == 0 ||
                            now - last_net_sync_ >= std::chrono::seconds(60)) {
                            last_net_sync_ = now;
                            allow_reopen = true;
                        }
                    }
                    if (allow_reopen) {
                        sess->reopen_network_sockets(lt::session_handle::reopen_map_ports);
                        reopened = true;
                    }
                }
                if (st.num_peers < 30 || st.download_payload_rate < 300 * 1024) {
                    h.force_reannounce(0, -1, lt::torrent_handle::ignore_min_interval);
                    h.force_dht_announce();
                }
            }
        }

        bool wake_stream = false;
        finished_handles.clear();
        for (lt::alert* a : alerts) {
            if (auto* pf = lt::alert_cast<lt::piece_finished_alert>(a)) {
                wake_stream = true;
                finished_handles.push_back(pf->handle);
            } else if (auto* rd = lt::alert_cast<lt::save_resume_data_alert>(a)) {
                try {
                    const std::string hex = sha1_hex(rd->handle.info_hashes());
                    bool still_tracked = false;
                    {
                        std::lock_guard<std::mutex> lock(mu_);
                        still_tracked = hash_to_id_.find(hex) != hash_to_id_.end();
                    }
                    // 已删除的任务跳过异步写回，避免 .fastresume 死灰复燃
                    if (!still_tracked) continue;
                    const auto buf = lt::write_resume_data_buf(rd->params);
                    write_file_bytes(resume_path / (hex + ".fastresume"), buf);
                } catch (...) {
                }
            }
        }
        for (const auto& fh : finished_handles) {
            notify_piece_finished(fh);
        }
        if (wake_stream) {
            std::lock_guard<std::mutex> wl(wait_state_->mu);
            wait_state_->cv.notify_all();
        }
    }
}

} // namespace magplay
