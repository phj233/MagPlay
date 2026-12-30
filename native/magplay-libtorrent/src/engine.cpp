#include "engine.hpp"
#include "http_server.hpp"

#include <algorithm>
#include <cctype>
#include <filesystem>
#include <fstream>
#include <iomanip>
#include <sstream>

#ifdef __ANDROID__
#include <android/log.h>
#endif

#include <httplib.h>
#include <libtorrent/announce_entry.hpp>
#include <libtorrent/add_torrent_params.hpp>
#include <libtorrent/address.hpp>
#include <libtorrent/alert_types.hpp>
#include <libtorrent/bdecode.hpp>
#include <libtorrent/bencode.hpp>
#include <libtorrent/download_priority.hpp>
#include <libtorrent/ip_filter.hpp>
#include <libtorrent/magnet_uri.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/read_resume_data.hpp>
#include <libtorrent/session_params.hpp>
#include <libtorrent/settings_pack.hpp>
#include <libtorrent/torrent_info.hpp>
#include <libtorrent/torrent_status.hpp>
#include <libtorrent/write_resume_data.hpp>

namespace fs = std::filesystem;
namespace lt = libtorrent;

namespace magplay {

namespace {

constexpr std::int64_t kHeadPrefetchBytes = 4LL * 1024 * 1024;
constexpr std::int64_t kTailPrefetchSmall = 4LL * 1024 * 1024;
constexpr std::int64_t kTailPrefetchMedium = 12LL * 1024 * 1024;
constexpr std::int64_t kTailPrefetchLarge = 24LL * 1024 * 1024;
constexpr std::int64_t kLookaheadBytes = 32LL * 1024 * 1024;
constexpr std::int64_t kMaxLookaheadBytes = 64LL * 1024 * 1024;

std::string to_lower(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    return s;
}

std::string trim(const std::string& s) {
    std::size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    std::size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    return s.substr(a, b - a);
}

bool is_leech_client(const lt::peer_info& p) {
    const std::string client_lower = to_lower(p.client);
    static const char* const kBlockedClients[] = {
        "gopeed", "xunlei", "thunder", "qqdownload", "cacaoweb",
    };
    for (const char* sig : kBlockedClients) {
        if (client_lower.find(sig) != std::string::npos) {
            return true;
        }
    }
    const std::string pid(p.pid.data(), p.pid.size());
    if (pid.size() >= 3) {
        static const char* const kBlockedPrefixes[] = {
            "-XL", "-SD", "-XF", "-QD", "-BN",
        };
        for (const char* pre : kBlockedPrefixes) {
            if (pid.rfind(pre, 0) == 0) {
                return true;
            }
        }
    }
    return false;
}

std::string sha1_hex(const lt::info_hash_t& ih) {
    std::ostringstream oss;
    if (ih.has_v1()) {
        for (char c : ih.v1) {
            oss << std::hex << std::setw(2) << std::setfill('0')
                << static_cast<unsigned int>(static_cast<unsigned char>(c));
        }
        return oss.str();
    }
    if (ih.has_v2()) {
        for (std::size_t i = 0; i < 20; ++i) {
            oss << std::hex << std::setw(2) << std::setfill('0')
                << static_cast<unsigned int>(static_cast<unsigned char>(ih.v2[i]));
        }
    }
    return oss.str();
}

std::string format_duration_eta(std::int64_t remaining_bytes, int download_rate) {
    if (remaining_bytes <= 0 || download_rate <= 0) {
        return "";
    }
    const std::int64_t secs = remaining_bytes / download_rate;
    if (secs >= 3600) {
        return std::to_string(secs / 3600) + "h " + std::to_string((secs % 3600) / 60) + "m";
    }
    if (secs >= 60) {
        return std::to_string(secs / 60) + "m " + std::to_string(secs % 60) + "s";
    }
    return std::to_string(secs) + "s";
}

std::int64_t tail_prefetch_for_file(std::int64_t file_size) {
    if (file_size > 2LL * 1024 * 1024 * 1024) return kTailPrefetchLarge;
    if (file_size > 500LL * 1024 * 1024) return kTailPrefetchMedium;
    return kTailPrefetchSmall;
}

std::vector<char> read_file_bytes(const fs::path& p) {
    std::ifstream ifs(p, std::ios::binary);
    if (!ifs) return {};
    return std::vector<char>((std::istreambuf_iterator<char>(ifs)), std::istreambuf_iterator<char>());
}

void write_file_bytes(const fs::path& p, const std::vector<char>& buf) {
    std::ofstream ofs(p, std::ios::binary | std::ios::trunc);
    if (!ofs) return;
    ofs.write(buf.data(), static_cast<std::streamsize>(buf.size()));
}

bool parse_peer_endpoint(const std::string& raw, lt::tcp::endpoint* out) {
    const std::string s = trim(raw);
    if (s.empty()) return false;
    std::string host;
    std::string port_str;
    if (s.front() == '[') {
        const auto close_br = s.find(']');
        if (close_br == std::string::npos || close_br + 2 >= s.size() || s[close_br + 1] != ':') {
            return false;
        }
        host = s.substr(1, close_br - 1);
        port_str = s.substr(close_br + 2);
    } else {
        const auto colon = s.rfind(':');
        if (colon == std::string::npos || colon == 0 || colon + 1 >= s.size()) {
            return false;
        }
        host = s.substr(0, colon);
        port_str = s.substr(colon + 1);
    }
    try {
        lt::error_code ec;
        const auto addr = lt::make_address(host, ec);
        if (ec) return false;
        const int port = std::stoi(port_str);
        if (port <= 0 || port > 65535) return false;
        *out = lt::tcp::endpoint(addr, static_cast<std::uint16_t>(port));
        return true;
    } catch (...) {
        return false;
    }
}

std::string load_text_from_url_or_path(const std::string& src) {
    if (src.empty()) return {};
    if (src.rfind("http://", 0) == 0 || src.rfind("https://", 0) == 0) {
        const bool is_https = src.rfind("https://", 0) == 0;
#ifndef MAGPLAY_HAS_OPENSSL
        if (is_https) return {};
#endif
        const std::string scheme = is_https ? "https://" : "http://";
        const auto after_scheme = src.substr(scheme.size());
        const auto slash = after_scheme.find('/');
        const std::string authority = slash == std::string::npos ? after_scheme : after_scheme.substr(0, slash);
        const std::string path = slash == std::string::npos ? "/" : after_scheme.substr(slash);
        httplib::Client cli(scheme + authority);
        cli.set_connection_timeout(5, 0);
        cli.set_read_timeout(10, 0);
        cli.set_follow_location(true);
        if (auto res = cli.Get(path)) {
            if (res->status >= 200 && res->status < 300) {
                return res->body;
            }
        }
        return {};
    }
    const auto bytes = read_file_bytes(fs::path(src));
    return std::string(bytes.begin(), bytes.end());
}

int parse_ip_filter_lines(const std::string& text, lt::ip_filter* filter, int flags) {
    int count = 0;
    std::istringstream iss(text);
    std::string line;
    while (std::getline(iss, line)) {
        line = trim(line);
        if (line.empty() || line[0] == '#') continue;
        // 兼容 P2P 格式：Description:start_ip-end_ip
        const auto colon = line.rfind(':');
        const auto dash = line.find('-', colon == std::string::npos ? 0 : colon);
        if (dash != std::string::npos) {
            const std::string start_s = trim(line.substr(colon == std::string::npos ? 0 : colon + 1,
                                                         dash - (colon == std::string::npos ? 0 : colon + 1)));
            const std::string end_s = trim(line.substr(dash + 1));
            lt::error_code ec1, ec2;
            const auto a1 = lt::make_address(start_s, ec1);
            const auto a2 = lt::make_address(end_s, ec2);
            if (!ec1 && !ec2 && a1.is_v4() == a2.is_v4()) {
                filter->add_rule(a1, a2, flags);
                count++;
                continue;
            }
        }
        // 兼容 CIDR 格式：a.b.c.d/n（仅处理 IPv4 常见掩码）
        const auto slash = line.find('/');
        if (slash != std::string::npos) {
            lt::error_code ec;
            const auto addr = lt::make_address(trim(line.substr(0, slash)), ec);
            if (!ec && addr.is_v4()) {
                try {
                    const int prefix = std::stoi(trim(line.substr(slash + 1)));
                    if (prefix >= 0 && prefix <= 32) {
                        const std::uint32_t ip = addr.to_v4().to_uint();
                        const std::uint32_t mask = prefix == 0 ? 0u : (0xFFFFFFFFu << (32 - prefix));
                        const std::uint32_t lo = ip & mask;
                        const std::uint32_t hi = lo | (~mask);
                        filter->add_rule(lt::address_v4(lo), lt::address_v4(hi), flags);
                        count++;
                        continue;
                    }
                } catch (...) {
                }
            }
        }
        // 纯单 IP
        lt::error_code ec;
        const auto single = lt::make_address(line, ec);
        if (!ec) {
            filter->add_rule(single, single, flags);
            count++;
        }
    }
    return count;
}

} // namespace

EngineConfig EngineConfig::from_json(const nlohmann::json& j) {
    EngineConfig c;
    if (!j.is_object()) return c;
    if (j.contains("peer_limit") && j["peer_limit"].is_number_integer()) {
        c.peer_limit = std::clamp(j["peer_limit"].get<int>(), 16, 512);
    }
    if (j.contains("max_request_window") && j["max_request_window"].is_number_integer()) {
        c.max_request_window = std::clamp(j["max_request_window"].get<int>(), 16, 1024);
    }
    if (j.contains("blocking_worker_threads") && j["blocking_worker_threads"].is_number_integer()) {
        c.blocking_worker_threads = std::clamp(j["blocking_worker_threads"].get<int>(), 0, 32);
    }
    if (j.contains("concurrent_init_limit") && j["concurrent_init_limit"].is_number_integer()) {
        c.concurrent_init_limit = std::clamp(j["concurrent_init_limit"].get<int>(), 0, 16);
    }
    if (j.contains("download_bps") && j["download_bps"].is_number_integer()) {
        c.download_bps = std::max(0, j["download_bps"].get<int>());
    }
    if (j.contains("upload_bps") && j["upload_bps"].is_number_integer()) {
        c.upload_bps = std::max(0, j["upload_bps"].get<int>());
    }
    if (j.contains("enable_dht") && j["enable_dht"].is_boolean()) c.enable_dht = j["enable_dht"].get<bool>();
    if (j.contains("enable_lsd") && j["enable_lsd"].is_boolean()) c.enable_lsd = j["enable_lsd"].get<bool>();
    if (j.contains("enable_utp") && j["enable_utp"].is_boolean()) c.enable_utp = j["enable_utp"].get<bool>();
    if (j.contains("enable_upnp") && j["enable_upnp"].is_boolean()) c.enable_upnp = j["enable_upnp"].get<bool>();
    if (j.contains("enable_natpmp") && j["enable_natpmp"].is_boolean()) c.enable_natpmp = j["enable_natpmp"].get<bool>();
    if (j.contains("enable_encryption") && j["enable_encryption"].is_boolean()) c.enable_encryption = j["enable_encryption"].get<bool>();
    if (j.contains("enable_webtorrent") && j["enable_webtorrent"].is_boolean()) c.enable_webtorrent = j["enable_webtorrent"].get<bool>();
    if (j.contains("enable_dht_aggressive") && j["enable_dht_aggressive"].is_boolean()) c.enable_dht_aggressive = j["enable_dht_aggressive"].get<bool>();
    if (j.contains("enable_anti_leech") && j["enable_anti_leech"].is_boolean()) c.enable_anti_leech = j["enable_anti_leech"].get<bool>();
    if (j.contains("enable_mcp") && j["enable_mcp"].is_boolean()) c.enable_mcp = j["enable_mcp"].get<bool>();
    if (j.contains("ipv4_only") && j["ipv4_only"].is_boolean()) c.ipv4_only = j["ipv4_only"].get<bool>();
    if (j.contains("listen_port") && j["listen_port"].is_number_integer()) {
        c.listen_port = j["listen_port"].get<int>();
    }
    if (j.contains("connect_timeout_sec") && j["connect_timeout_sec"].is_number_integer()) {
        c.connect_timeout_sec = std::clamp(j["connect_timeout_sec"].get<int>(), 3, 30);
    }
    if (j.contains("client_name_and_version") && j["client_name_and_version"].is_string()) {
        c.client_name = j["client_name_and_version"].get<std::string>();
    }
    if (j.contains("peer_id_prefix") && j["peer_id_prefix"].is_string()) {
        c.peer_id_prefix = j["peer_id_prefix"].get<std::string>();
    }
    if (j.contains("blocklist_url") && j["blocklist_url"].is_string()) {
        c.blocklist_url = j["blocklist_url"].get<std::string>();
    }
    if (j.contains("allowlist_url") && j["allowlist_url"].is_string()) {
        c.allowlist_url = j["allowlist_url"].get<std::string>();
    }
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
        session_dir_ = (fs::path(download_dir) / ".magplay_session").string();
        fs::create_directories(download_dir_);
        fs::create_directories(session_dir_);
        default_trackers_ = default_trackers;
        config_ = cfg;

        // 优先从 lt_dht.state 恢复上次保存的 DHT 路由表
        lt::session_params sparams;
        const auto dht_buf = read_file_bytes(fs::path(session_dir_) / "lt_dht.state");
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
        // 移动端活跃节点常在 20~45 个，cutoff 设为 15%（约 28 连接）确保轮换真正触发，每 30s 淘汰 20% 慢速/choking 节点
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
        write_file_bytes(fs::path(session_dir_) / "lt_dht.state", buf);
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
            while (pending > 0 && std::chrono::steady_clock::now() < deadline) {
                std::vector<lt::alert*> alerts;
                session_->wait_for_alert(std::chrono::milliseconds(100));
                session_->pop_alerts(&alerts);
                for (lt::alert* a : alerts) {
                    if (auto* rd = lt::alert_cast<lt::save_resume_data_alert>(a)) {
                        try {
                            const fs::path resume_dir = fs::path(session_dir_) / "resume";
                            fs::create_directories(resume_dir);
                            const auto buf = lt::write_resume_data_buf(rd->params);
                            write_file_bytes(resume_dir / (sha1_hex(rd->handle.info_hashes()) + ".fastresume"), buf);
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
        const auto ep = p.remote_endpoint();
        const auto addr_obj = ep.address();
        const std::string addr = addr_obj.is_v6()
            ? ("[" + addr_obj.to_string() + "]:" + std::to_string(ep.port()))
            : (addr_obj.to_string() + ":" + std::to_string(ep.port()));
        const bool is_utp = static_cast<bool>(p.flags & lt::peer_info::utp_socket);
        const bool is_seed = static_cast<bool>(p.flags & lt::peer_info::seed);
        const bool is_choked = static_cast<bool>(p.flags & lt::peer_info::remote_choked);
        const bool is_conn = static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake));
        const bool is_enc = static_cast<bool>(p.flags & (lt::peer_info::rc4_encrypted | lt::peer_info::plaintext_encrypted));
        const int have = p.pieces.count();
        const double progress = total_pieces > 0 ? static_cast<double>(have) / static_cast<double>(total_pieces) : 0.0;
        arr.push_back({
            {"addr", addr},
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

void TorrentEngine::load_resume_data() {
    if (!session_) return;
    std::error_code ec;
    const fs::path resume_dir = fs::path(session_dir_) / "resume";
    if (!fs::exists(resume_dir, ec)) return;
    for (const auto& entry : fs::directory_iterator(resume_dir, ec)) {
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
    bool enabled = false;
    {
        std::lock_guard<std::mutex> lock(mu_);
        sess = session_;
        enabled = config_.enable_anti_leech;
        if (!enabled || anti_leech_blocked_ips_.size() >= 2048) return;
    }
    if (!sess) return;

    std::vector<std::string> newly_blocked;
    for (const auto& h : sess->get_torrents()) {
        if (!h.is_valid()) continue;
        const auto st = h.status(lt::torrent_handle::query_name);
        // 仅在下载未完成阶段启用积极反吸血，避免做种阶段误伤普通新节点
        if (st.is_finished || !st.has_metadata) continue;
        std::vector<lt::peer_info> peers;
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
        std::vector<lt::alert*> alerts;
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
        std::vector<lt::torrent_handle> finished_handles;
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
                    const fs::path resume_dir = fs::path(session_dir_) / "resume";
                    fs::create_directories(resume_dir);
                    const auto buf = lt::write_resume_data_buf(rd->params);
                    write_file_bytes(resume_dir / (hex + ".fastresume"), buf);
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

std::string TorrentEngine::hash_hex_of(const lt::torrent_handle& h) const {
    return sha1_hex(h.info_hashes());
}

lt::torrent_handle TorrentEngine::find_handle(const std::string& id_or_hash) const {
    if (!session_) return {};
    const std::string target_lower = to_lower(id_or_hash);
    bool is_num = !id_or_hash.empty() && std::all_of(id_or_hash.begin(), id_or_hash.end(), [](unsigned char c) {
        return std::isdigit(c);
    });
    int target_id = is_num ? std::stoi(id_or_hash) : -1;

    for (const auto& h : session_->get_torrents()) {
        if (!h.is_valid()) continue;
        const std::string hex = sha1_hex(h.info_hashes());
        if (to_lower(hex) == target_lower) return h;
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
            for (const auto& part : fs::path(rel)) {
                comps.push_back(part.string());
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

    // 同步等待元数据（最多 35s），对齐 LibtorrentHttpEngine 的解析语义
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
            const auto remote_ep = p.remote_endpoint();
            const auto addr = remote_ep.address();
            const std::string ep = addr.is_v6()
                ? ("[" + addr.to_string() + "]:" + std::to_string(remote_ep.port()))
                : (addr.to_string() + ":" + std::to_string(remote_ep.port()));
            seen_peers.push_back(ep);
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
    for (auto it = cached_moov_ranges_.begin(); it != cached_moov_ranges_.end(); ) {
        it = (it->first.rfind(prefix, 0) == 0) ? cached_moov_ranges_.erase(it) : std::next(it);
    }
    for (auto it = startup_gate_active_.begin(); it != startup_gate_active_.end(); ) {
        it = (it->rfind(prefix, 0) == 0) ? startup_gate_active_.erase(it) : std::next(it);
    }
    for (auto it = last_stream_piece_.begin(); it != last_stream_piece_.end(); ) {
        it = (it->first.rfind(prefix, 0) == 0) ? last_stream_piece_.erase(it) : std::next(it);
    }
    for (auto it = stream_generations_.begin(); it != stream_generations_.end(); ) {
        it = (it->first.rfind(prefix, 0) == 0) ? stream_generations_.erase(it) : std::next(it);
    }
    std::error_code ec;
    fs::remove(fs::path(session_dir_) / "resume" / (hex + ".fastresume"), ec);
    session_->remove_torrent(h, delete_files ? lt::session::delete_files : lt::remove_flags_t{});
    if (delete_files) {
        if (!save_path.empty()) {
            fs::remove(fs::path(save_path) / ("." + hex + ".parts"), ec);
        }
        if (!download_dir_.empty()) {
            fs::remove(fs::path(download_dir_) / ("." + hex + ".parts"), ec);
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
        const auto remote_ep = p.remote_endpoint();
        const auto addr_obj = remote_ep.address();
        const std::string addr = addr_obj.is_v6()
            ? ("[" + addr_obj.to_string() + "]:" + std::to_string(remote_ep.port()))
            : (addr_obj.to_string() + ":" + std::to_string(remote_ep.port()));
        const bool is_utp = static_cast<bool>(p.flags & lt::peer_info::utp_socket);
        const bool is_seeder = static_cast<bool>(p.flags & lt::peer_info::seed);
        const bool is_choked = static_cast<bool>(p.flags & lt::peer_info::remote_choked);
        const bool is_connecting = static_cast<bool>(p.flags & (lt::peer_info::connecting | lt::peer_info::handshake));
        const int have_pieces = p.pieces.count();
        map[addr] = {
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
    out->full_path = (fs::path(st.save_path) / storage.file_path(fi)).string();

    if (h.file_priority(fi) == lt::dont_download) {
        h.file_priority(fi, lt::default_priority);
    }
    return true;
}

void TorrentEngine::get_aggregate_rates(std::int64_t* download_bps, std::int64_t* upload_bps) const {
    std::int64_t down = 0;
    std::int64_t up = 0;
    std::lock_guard<std::mutex> lock(mu_);
    if (session_) {
        for (const auto& h : session_->get_torrents()) {
            if (!h.is_valid()) continue;
            const auto st = h.status(lt::torrent_handle::query_name);
            down += static_cast<std::int64_t>(st.download_payload_rate);
            up += static_cast<std::int64_t>(st.upload_payload_rate);
        }
    }
    if (download_bps) *download_bps = down;
    if (upload_bps) *upload_bps = up;
}

namespace {

std::uint32_t read_be32(const unsigned char* p) {
    return (static_cast<std::uint32_t>(p[0]) << 24) |
           (static_cast<std::uint32_t>(p[1]) << 16) |
           (static_cast<std::uint32_t>(p[2]) << 8) |
           static_cast<std::uint32_t>(p[3]);
}

std::uint64_t read_be64(const unsigned char* p) {
    return (static_cast<std::uint64_t>(read_be32(p)) << 32) |
           static_cast<std::uint64_t>(read_be32(p + 4));
}

/// 从已落盘的 MP4 文件头解析顶层 box 链，精确计算 moov 所在字节区间。
/// 若 moov 在文件头（faststart），返回 faststart=true；若位于 mdat 之后，返回 [moov_start, file_size)。
bool probe_mp4_moov_bytes(const std::string& full_path, std::int64_t file_size, std::int64_t* out_start, std::int64_t* out_end, bool* out_faststart) {
    if (full_path.empty() || file_size < 16) return false;
    std::ifstream ifs(std::filesystem::u8path(full_path), std::ios::binary);
    if (!ifs) return false;
    constexpr std::size_t kHeaderBuf = 64 * 1024;
    std::vector<unsigned char> buf(std::min<std::size_t>(kHeaderBuf, static_cast<std::size_t>(file_size)));
    ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
    const std::size_t got = static_cast<std::size_t>(ifs.gcount());
    if (got < 16) return false;
    // 校验首个 box 为 ftyp，兼容扩展名不规范的 MP4/M4V/MOV
    if (std::memcmp(buf.data() + 4, "ftyp", 4) != 0) return false;

    std::uint64_t pos = 0;
    const std::uint64_t fsize = static_cast<std::uint64_t>(file_size);
    while (pos + 8 <= got) {
        const unsigned char* hdr = buf.data() + pos;
        std::uint64_t box_size = read_be32(hdr);
        const char* type = reinterpret_cast<const char*>(hdr + 4);
        std::uint64_t hdr_len = 8;
        if (box_size == 1) {
            if (pos + 16 > got) break;
            box_size = read_be64(hdr + 8);
            hdr_len = 16;
        } else if (box_size == 0) {
            box_size = fsize - pos;
        }
        if (box_size < hdr_len || pos + box_size > fsize + 16) break;

        if (std::memcmp(type, "moov", 4) == 0) {
            const std::uint64_t end = std::min(fsize, pos + box_size);
            if (out_faststart) *out_faststart = (pos < (4ULL * 1024 * 1024));
            if (out_start) *out_start = static_cast<std::int64_t>(pos);
            if (out_end) *out_end = static_cast<std::int64_t>(end);
            return true;
        }
        if (std::memcmp(type, "mdat", 4) == 0) {
            const std::uint64_t after_mdat = pos + box_size;
            if (after_mdat < fsize) {
                // 大多数非 faststart MP4 的 moov 紧随 mdat 之后，直接精准锁定 [after_mdat, file_size)
                if (out_faststart) *out_faststart = false;
                if (out_start) *out_start = static_cast<std::int64_t>(after_mdat);
                if (out_end) *out_end = file_size;
                return true;
            }
            return false;
        }
        pos += box_size;
    }
    return false;
}

} // namespace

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
    target.full_path = (fs::path(st.save_path) / storage.file_path(fi)).string();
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
    for (int p = head_start; p <= head_end; ++p) {
        if (!target.handle.have_piece(lt::piece_index_t(p))) missing_head.push_back(p);
    }
    std::vector<int> missing_tail;
    if (has_tail) {
        // 已知精确 MP4 moov 起点时从正序首片先取；否则从最末尾倒序收拢
        if (exact_moov) {
            for (int p = tail_start; p <= tail_end; ++p) {
                if (!target.handle.have_piece(lt::piece_index_t(p))) missing_tail.push_back(p);
            }
        } else {
            for (int p = tail_end; p >= tail_start; --p) {
                if (!target.handle.have_piece(lt::piece_index_t(p))) missing_tail.push_back(p);
            }
        }
    }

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
    int assigned = 0;
    for (int p : missing_head) {
        const lt::piece_index_t pi(p);
        target.handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical) {
            target.handle.set_piece_deadline(pi, assigned * 40);
            ++assigned;
        }
    }
    for (int p : missing_tail) {
        const lt::piece_index_t pi(p);
        target.handle.piece_priority(pi, lt::top_priority);
        if (assigned < max_critical) {
            target.handle.set_piece_deadline(pi, 60 + assigned * 40);
            ++assigned;
        }
    }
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

    // 检查是否仍处于起播元信息门控阶段：
    // 若头部或精确 moov（或兜底末尾 2 片）尚未就绪，绝不允许 cur_p+1..cur_p+3 抢占带宽
    std::vector<int> missing_head;
    for (int p = head_start; p <= head_end; ++p) {
        if (!target.handle.have_piece(lt::piece_index_t(p))) missing_head.push_back(p);
    }
    std::vector<int> missing_tail;
    if (has_tail) {
        if (exact_moov) {
            for (int p = tail_start; p <= tail_end; ++p) {
                if (!target.handle.have_piece(lt::piece_index_t(p))) missing_tail.push_back(p);
            }
        } else {
            for (int p = tail_end; p >= tail_start; --p) {
                if (!target.handle.have_piece(lt::piece_index_t(p))) missing_tail.push_back(p);
            }
        }
    }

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
        // 若播放器正明确请求某个未完的 tail/moov 分片，优先将该片置顶（0ms）
        if (is_tail_probe && !target.handle.have_piece(lt::piece_index_t(cur_p))) {
            const lt::piece_index_t pi(cur_p);
            target.handle.piece_priority(pi, lt::top_priority);
            target.handle.set_piece_deadline(pi, 0);
            ++assigned;
        }
        for (int p : missing_head) {
            if (is_tail_probe && p == cur_p) continue;
            const lt::piece_index_t pi(p);
            target.handle.piece_priority(pi, lt::top_priority);
            if (assigned < max_critical) {
                target.handle.set_piece_deadline(pi, assigned * 40);
                ++assigned;
            }
        }
        for (int p : missing_tail) {
            if (is_tail_probe && p == cur_p) continue;
            const lt::piece_index_t pi(p);
            target.handle.piece_priority(pi, lt::top_priority);
            if (assigned < max_critical) {
                target.handle.set_piece_deadline(pi, 60 + assigned * 40);
                ++assigned;
            }
        }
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
                // 注意：libtorrent clear_time_critical() 会把原 time-critical 分片降为 low_priority(1)，
                // 下方会立即恢复未完成首尾元信息与新窗口的 top_priority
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

    // 从 libtorrent 真实Tracker 列表读取最近汇报状态，而非填假计数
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
