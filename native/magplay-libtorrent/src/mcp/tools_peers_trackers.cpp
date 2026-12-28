#include "mcp_tools.hpp"
#include "../engine.hpp"
#include "../tracker_ops.hpp"

#include <algorithm>
#include <cstdint>
#include <map>
#include <string>
#include <vector>

namespace magplay::mcp {

void register_peers_trackers_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "list_peers",
        "列出已连接节点（直接读取 libtorrent 实时速率、协议、加密与完成率，默认返回前 20 条）。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"limit", {{"type", "integer"}, {"description", "返回条数 1..100，默认 20"}}},
                {"sort", {{"type", "string"}, {"enum", nlohmann::json::array({"down", "up", "progress"})}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            const int limit = std::clamp(arg_int(args, "limit", 20), 1, 100);
            const std::string sort_by = arg_string(args, "sort", "down");
            bool found = false;
            auto rows_json = eng.get_peer_debug_list(id, &found);
            if (!found) return err_text("torrent not found: " + id);

            std::vector<nlohmann::json> rows;
            rows.reserve(rows_json.size());
            for (auto& p : rows_json) rows.push_back(std::move(p));

            std::sort(rows.begin(), rows.end(), [&sort_by](const nlohmann::json& a, const nlohmann::json& b) {
                if (sort_by == "up") return a.value("up_bps", std::int64_t{0}) > b.value("up_bps", std::int64_t{0});
                if (sort_by == "progress") return a.value("progress", 0.0) > b.value("progress", 0.0);
                return a.value("down_bps", std::int64_t{0}) > b.value("down_bps", std::int64_t{0});
            });
            const std::size_t total = rows.size();
            if (rows.size() > static_cast<std::size_t>(limit)) {
                rows.resize(static_cast<std::size_t>(limit));
            }
            return ok_json({{"total", total}, {"returned", rows.size()}, {"peers", std::move(rows)}});
        }
    });

    out.push_back({
        "get_peer_summary",
        "聚合统计当前任务节点的协议分布（TCP/uTP/WebRTC）、IPv6/MSE 加密/做种/阻塞比例与客户端家族。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            bool found = false;
            const auto rows = eng.get_peer_debug_list(id, &found);
            if (!found) return err_text("torrent not found: " + id);

            int total = 0, seeds = 0, choked = 0, encrypted = 0, ipv6 = 0;
            std::map<std::string, int> by_proto;
            std::map<std::string, int> by_client;
            for (const auto& p : rows) {
                ++total;
                const std::string addr = p.value("addr", "");
                if (!addr.empty() && addr.front() == '[') ++ipv6;
                if (p.value("seed", false)) ++seeds;
                if (p.value("choked", false)) ++choked;
                if (p.value("encrypted", false)) ++encrypted;
                ++by_proto[p.value("proto", "unknown")];
                std::string client = p.value("client", "unknown");
                const auto slash = client.find('/');
                if (slash != std::string::npos) client = client.substr(0, slash);
                if (client.empty()) client = "unknown";
                ++by_client[client];
            }
            return ok_json({
                {"total", total},
                {"seeds", seeds},
                {"choked", choked},
                {"encrypted", encrypted},
                {"ipv6", ipv6},
                {"by_proto", by_proto},
                {"by_client", by_client}
            });
        }
    });

    out.push_back({
        "list_torrent_trackers",
        "查询任务内 libtorrent 实际注册的 Tracker 列表、层级与最近汇报状态。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"limit", {{"type", "integer"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            bool found = false;
            auto res = eng.get_torrent_trackers(id, &found);
            if (!found) return err_text("torrent not found: " + id);
            const int limit = std::clamp(arg_int(args, "limit", 40), 1, 200);
            if (res.contains("trackers") && res["trackers"].is_array() && res["trackers"].size() > static_cast<std::size_t>(limit)) {
                nlohmann::json sliced = nlohmann::json::array();
                for (int i = 0; i < limit; ++i) sliced.push_back(std::move(res["trackers"][i]));
                res["trackers"] = std::move(sliced);
                res["truncated"] = true;
            }
            return ok_json(res);
        }
    });

    out.push_back({
        "probe_trackers",
        "对指定 info_hash 并发探测 Tracker（默认复用引擎已启用 Tracker 列表）。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"info_hash"})},
            {"properties", {
                {"info_hash", {{"type", "string"}}},
                {"trackers", {{"type", "array"}, {"items", {{"type", "string"}}}}},
                {"limit", {{"type", "integer"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string ih = arg_string(args, "info_hash");
            std::vector<std::string> urls;
            if (args.contains("trackers") && args["trackers"].is_array()) {
                for (const auto& u : args["trackers"]) {
                    if (u.is_string()) urls.push_back(u.get<std::string>());
                }
            } else {
                urls = eng.default_trackers();
            }
            auto parsed = probe_trackers(ih, urls);
            int ok_cnt = 0, fail_cnt = 0;
            if (parsed.contains("results") && parsed["results"].is_array()) {
                for (const auto& r : parsed["results"]) {
                    if (r.value("ok", false)) ++ok_cnt;
                    else ++fail_cnt;
                }
                const int limit = std::clamp(arg_int(args, "limit", 20), 1, 200);
                if (parsed["results"].size() > static_cast<std::size_t>(limit)) {
                    nlohmann::json sliced = nlohmann::json::array();
                    for (int i = 0; i < limit; ++i) sliced.push_back(std::move(parsed["results"][i]));
                    parsed["results"] = std::move(sliced);
                    parsed["truncated"] = true;
                }
            }
            parsed["ok_count"] = ok_cnt;
            parsed["fail_count"] = fail_cnt;
            return ok_json(parsed);
        }
    });

    out.push_back({
        "reannounce_torrent",
        "强制对指定任务触发一次全量 Tracker re-announce 并返回实际汇报结果。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"info_hash"})},
            {"properties", {
                {"info_hash", {{"type", "string"}}},
                {"trackers", {{"type", "array"}, {"items", {{"type", "string"}}}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string ih = arg_string(args, "info_hash");
            std::vector<std::string> urls;
            if (args.contains("trackers") && args["trackers"].is_array()) {
                for (const auto& u : args["trackers"]) {
                    if (u.is_string()) urls.push_back(u.get<std::string>());
                }
            }
            return ok_json(eng.reannounce_torrent(ih, urls));
        }
    });
}

} // namespace magplay::mcp
