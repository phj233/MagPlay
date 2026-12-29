#include "mcp_tools.hpp"
#include "../engine.hpp"

#include <algorithm>
#include <string>

namespace magplay::mcp {

void register_settings_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "get_app_settings",
        "Get the latest MagPlay app settings snapshot synced from the UI (language, theme, clipboard, storage, glass, player, engine, trackers).",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            return ok_json(eng.get_app_settings());
        }
    });

    out.push_back({
        "update_app_settings",
        "Queue a partial settings update for the MagPlay UI to apply and persist (language, theme_mode, auto_detect_clipboard, auto_update_trackers, tracker_subscription_url, glass_config, player_config, engine_config).",
        {
            {"type", "object"},
            {"properties", {
                {"language", {{"type", "string"}, {"enum", nlohmann::json::array({"system", "zh-CN", "en"})}}},
                {"theme_mode", {{"type", "string"}, {"enum", nlohmann::json::array({"system", "light", "dark"})}}},
                {"auto_detect_clipboard", {{"type", "boolean"}}},
                {"auto_update_trackers", {{"type", "boolean"}}},
                {"tracker_subscription_url", {{"type", "string"}}},
                {"glass_config", {{"type", "object"}, {"description", "Partial GlassConfig fields (snake_case)"}}},
                {"player_config", {{"type", "object"}, {"description", "Partial PlayerConfig fields (snake_case)"}}},
                {"engine_config", {{"type", "object"}, {"description", "Partial EnginePerformanceConfig fields (snake_case)"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            if (!args.is_object() || args.empty()) {
                return err_text("At least one settings field is required");
            }
            eng.enqueue_settings_patch(args);
            // Hot-apply global speed limits immediately when provided inside engine_config
            if (args.contains("engine_config") && args["engine_config"].is_object()) {
                const auto& ec = args["engine_config"];
                if (ec.contains("download_limit_kbps") || ec.contains("upload_limit_kbps")) {
                    const auto cur = eng.current_config();
                    const int dl_bps = ec.contains("download_limit_kbps") && ec["download_limit_kbps"].is_number_integer()
                        ? std::max(0, ec["download_limit_kbps"].get<int>()) * 1024
                        : cur.download_bps;
                    const int ul_bps = ec.contains("upload_limit_kbps") && ec["upload_limit_kbps"].is_number_integer()
                        ? std::max(0, ec["upload_limit_kbps"].get<int>()) * 1024
                        : cur.upload_bps;
                    eng.update_limits(dl_bps, ul_bps);
                }
            }
            return ok_json({{"ok", true}, {"queued", true}, {"patch", args}});
        }
    });

    out.push_back({
        "update_engine_config",
        "Update libtorrent engine settings (speed limits apply immediately; structural settings are queued for UI persistence and idle hot-reload).",
        {
            {"type", "object"},
            {"properties", {
                {"download_limit_kbps", {{"type", "integer"}, {"description", "Global download limit in KB/s (0 = unlimited)"}}},
                {"upload_limit_kbps", {{"type", "integer"}, {"description", "Global upload limit in KB/s (0 = unlimited)"}}},
                {"peer_limit", {{"type", "integer"}, {"description", "Per-torrent max peers (16..256)"}}},
                {"max_request_window", {{"type", "integer"}, {"description", "Pipelined request window per peer (16..512)"}}},
                {"blocking_worker_threads", {{"type", "integer"}, {"description", "libtorrent aio_threads (0 = default, 0..32)"}}},
                {"concurrent_init_limit", {{"type", "integer"}, {"description", "Active checking limit (1..16)"}}},
                {"enable_dht", {{"type", "boolean"}}},
                {"enable_dht_aggressive", {{"type", "boolean"}}},
                {"enable_lsd", {{"type", "boolean"}}},
                {"enable_utp", {{"type", "boolean"}}},
                {"enable_upnp", {{"type", "boolean"}}},
                {"enable_natpmp", {{"type", "boolean"}}},
                {"enable_encryption", {{"type", "boolean"}}},
                {"enable_webtorrent", {{"type", "boolean"}}},
                {"enable_anti_leech", {{"type", "boolean"}}},
                {"ipv4_only", {{"type", "boolean"}}},
                {"listen_port", {{"type", "integer"}}},
                {"connect_timeout_sec", {{"type", "integer"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            if (!args.is_object() || args.empty()) {
                return err_text("At least one engine_config field is required");
            }
            const auto cur = eng.current_config();
            if (args.contains("download_limit_kbps") || args.contains("upload_limit_kbps")) {
                const int dl_bps = args.contains("download_limit_kbps") && args["download_limit_kbps"].is_number_integer()
                    ? std::max(0, args["download_limit_kbps"].get<int>()) * 1024
                    : cur.download_bps;
                const int ul_bps = args.contains("upload_limit_kbps") && args["upload_limit_kbps"].is_number_integer()
                    ? std::max(0, args["upload_limit_kbps"].get<int>()) * 1024
                    : cur.upload_bps;
                eng.update_limits(dl_bps, ul_bps);
            }
            eng.enqueue_settings_patch({{"engine_config", args}});
            return ok_json({{"ok", true}, {"queued", true}, {"engine_config", args}});
        }
    });

    out.push_back({
        "get_supported_languages",
        "List supported i18n language tags and report the currently configured and resolved language from the app.",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            const auto snap = eng.get_app_settings();
            return ok_json({
                {"supported", nlohmann::json::array({"system", "zh-CN", "en"})},
                {"configured", snap.value("language", "system")},
                {"resolved", snap.value("resolved_language", "")},
                {"synced", snap.value("synced", false)}
            });
        }
    });
}

} // namespace magplay::mcp
