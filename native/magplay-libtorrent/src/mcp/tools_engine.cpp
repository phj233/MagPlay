#include "mcp_tools.hpp"
#include "../engine.hpp"
#include "../network_diag.hpp"

#include <cstdint>

namespace magplay::mcp {

void register_engine_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "get_engine_status",
        "Get MagPlay embedded libtorrent engine status, port, aggregate throughput, and active protocol configuration.",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            const auto cfg = eng.current_config();
            const auto list = eng.list_torrents();
            std::int64_t total_down = 0;
            std::int64_t total_up = 0;
            int count = 0;
            if (list.contains("torrents") && list["torrents"].is_array()) {
                for (const auto& t : list["torrents"]) {
                    ++count;
                    if (t.contains("stats") && t["stats"].is_object()) {
                        const auto& st = t["stats"];
                        if (st.contains("live") && st["live"].is_object()) {
                            const auto& live = st["live"];
                            total_down += live.value("download_bps", std::int64_t{0});
                            total_up += live.value("upload_bps", std::int64_t{0});
                        }
                    }
                }
            }
            return ok_json({
                {"port", eng.port()},
                {"mcp_enabled", eng.mcp_enabled()},
                {"download_dir", eng.download_dir()},
                {"torrent_count", count},
                {"total_download_bps", total_down},
                {"total_upload_bps", total_up},
                {"config", {
                    {"peer_limit", cfg.peer_limit},
                    {"max_request_window", cfg.max_request_window},
                    {"download_bps_limit", cfg.download_bps},
                    {"upload_bps_limit", cfg.upload_bps},
                    {"dht", cfg.enable_dht},
                    {"dht_aggressive", cfg.enable_dht_aggressive},
                    {"anti_leech", cfg.enable_anti_leech},
                    {"anti_leech_blocked_count", eng.anti_leech_blocked_count()},
                    {"lsd", cfg.enable_lsd},
                    {"utp", cfg.enable_utp},
                    {"upnp", cfg.enable_upnp},
                    {"natpmp", cfg.enable_natpmp},
                    {"encryption", cfg.enable_encryption},
                    {"webtorrent", cfg.enable_webtorrent},
                    {"ipv4_only", cfg.ipv4_only},
                    {"listen_port", cfg.listen_port},
                    {"connect_timeout_sec", cfg.connect_timeout_sec},
                    {"client_name", cfg.client_name},
                    {"peer_id_prefix", cfg.peer_id_prefix}
                }}
            });
        }
    });

    out.push_back({
        "get_server_endpoints",
        "Return local loopback HTTP/MCP URLs, routes, and adb forward command.",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            const int p = eng.port();
            const std::string base = "http://127.0.0.1:" + std::to_string(p);
            return ok_json({
                {"port", p},
                {"base_url", base},
                {"mcp_url", base + "/mcp"},
                {"adb_forward", "adb forward tcp:18080 tcp:" + std::to_string(p)},
                {"routes", nlohmann::json::array({
                    "GET /torrents",
                    "POST /torrents",
                    "GET /torrents/{id}/stats/v1",
                    "GET /torrents/{id}/peer_stats",
                    "GET /torrents/{id}/haves",
                    "GET /torrents/{id}/stream/{file_index}",
                    "POST /debug/player_state",
                    "POST /debug/app_settings",
                    "GET|POST /mcp"
                })}
            });
        }
    });

    out.push_back({
        "diagnose_network",
        "Run IPv6, private/CGNAT IPv4, and STUN external mapping reachability diagnostics.",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine&, const nlohmann::json&) {
            return ok_json(diagnose_network());
        }
    });

    out.push_back({
        "notify_network_changed",
        "Trigger a throttled (5s) network-change resync (rebind sockets and re-announce active trackers).",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            const bool triggered = eng.notify_network_changed();
            return ok_json({{"triggered", triggered}});
        }
    });

    out.push_back({
        "set_speed_limits",
        "Hot-update global download and upload speed limits (KB/s, 0 = unlimited) without restarting the engine.",
        {
            {"type", "object"},
            {"properties", {
                {"download_kbps", {{"type", "integer"}, {"description", "Download limit in KB/s (0 = unlimited)"}}},
                {"upload_kbps", {{"type", "integer"}, {"description", "Upload limit in KB/s (0 = unlimited)"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const int dl = std::max(0, arg_int(args, "download_kbps", 0));
            const int ul = std::max(0, arg_int(args, "upload_kbps", 0));
            eng.update_limits(dl * 1024, ul * 1024);
            return ok_json({{"ok", true}, {"download_kbps", dl}, {"upload_kbps", ul}});
        }
    });
}

} // namespace magplay::mcp
