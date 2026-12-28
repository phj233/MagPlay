#include "mcp_tools.hpp"
#include "../engine.hpp"

#include <algorithm>
#include <cstdint>
#include <vector>

namespace magplay::mcp {

void register_torrent_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "list_torrents",
        "列出所有磁力任务的紧凑摘要（id、hash、名称、状态、进度、实时速率、连接数）。",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            const auto raw = eng.list_torrents();
            nlohmann::json items = nlohmann::json::array();
            if (raw.contains("torrents") && raw["torrents"].is_array()) {
                for (const auto& t : raw["torrents"]) {
                    nlohmann::json row = {
                        {"id", t.value("id", 0)},
                        {"info_hash", t.value("info_hash", "")},
                        {"name", t.value("name", "")},
                        {"files_count", t.contains("files") && t["files"].is_array() ? t["files"].size() : 0}
                    };
                    if (t.contains("stats") && t["stats"].is_object()) {
                        const auto& st = t["stats"];
                        row["state"] = st.value("state", "");
                        row["total_bytes"] = st.value("total_bytes", std::int64_t{0});
                        row["progress_bytes"] = st.value("progress_bytes", std::int64_t{0});
                        if (st.contains("live") && st["live"].is_object()) {
                            const auto& live = st["live"];
                            row["download_bps"] = live.value("download_bps", std::int64_t{0});
                            row["upload_bps"] = live.value("upload_bps", std::int64_t{0});
                            if (live.contains("snapshot") && live["snapshot"].is_object()) {
                                const auto& snap = live["snapshot"];
                                row["fetched_bytes"] = snap.value("fetched_bytes", std::int64_t{0});
                                row["uploaded_bytes"] = snap.value("uploaded_bytes", std::int64_t{0});
                                if (snap.contains("peer_stats") && snap["peer_stats"].is_object()) {
                                    row["live_peers"] = snap["peer_stats"].value("live", 0);
                                    row["connecting_peers"] = snap["peer_stats"].value("connecting", 0);
                                    row["queued_peers"] = snap["peer_stats"].value("queued", 0);
                                }
                            }
                        }
                    }
                    items.push_back(std::move(row));
                }
            }
            return ok_json({{"count", items.size()}, {"torrents", std::move(items)}});
        }
    });

    out.push_back({
        "add_magnet",
        "解析或添加磁力链接（list_only=true 仅拉取元数据并自动清理临时任务）。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"magnet"})},
            {"properties", {
                {"magnet", {{"type", "string"}, {"description", "magnet:?xt=... 链接"}}},
                {"list_only", {{"type", "boolean"}, {"description", "是否仅解析元数据不开始下载"}}},
                {"overwrite", {{"type", "boolean"}, {"description", "是否覆盖已有任务"}}},
                {"only_files", {{"type", "array"}, {"items", {{"type", "integer"}}}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string magnet = arg_string(args, "magnet");
            if (magnet.empty()) return err_text("magnet is required");
            nlohmann::json body = {
                {"uri", magnet},
                {"list_only", arg_bool(args, "list_only", false)},
                {"overwrite", arg_bool(args, "overwrite", false)}
            };
            if (args.contains("only_files") && args["only_files"].is_array()) {
                body["only_files"] = args["only_files"];
            }
            std::string err;
            const auto res = eng.add_torrent(body, &err);
            if (!err.empty()) return err_text(err);
            return ok_json(res);
        }
    });

    out.push_back({
        "get_torrent_files",
        "获取指定任务的文件列表、索引、大小、勾选状态与本地流媒体 URL。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}, {"description", "任务数字 ID 或 info_hash"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            bool found = false;
            const auto d = eng.get_torrent_details(id, &found);
            if (!found) return err_text("torrent not found: " + id);
            const std::string base = "http://127.0.0.1:" + std::to_string(eng.port()) + "/torrents/" + id + "/stream/";
            nlohmann::json files = nlohmann::json::array();
            if (d.contains("files") && d["files"].is_array()) {
                int idx = 0;
                for (const auto& f : d["files"]) {
                    files.push_back({
                        {"index", idx},
                        {"name", f.value("name", "")},
                        {"length", f.value("length", std::int64_t{0})},
                        {"included", f.value("included", true)},
                        {"stream_url", base + std::to_string(idx)}
                    });
                    ++idx;
                }
            }
            return ok_json({
                {"id", d.value("id", 0)},
                {"info_hash", d.value("info_hash", "")},
                {"name", d.value("name", "")},
                {"files", std::move(files)}
            });
        }
    });

    out.push_back({
        "update_only_files",
        "更新指定任务勾选下载的文件索引列表。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "only_files"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"only_files", {{"type", "array"}, {"items", {{"type", "integer"}}}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            std::vector<int> only;
            if (args.contains("only_files") && args["only_files"].is_array()) {
                for (const auto& v : args["only_files"]) {
                    if (v.is_number_integer()) only.push_back(v.get<int>());
                }
            }
            if (!eng.update_only_files(id, only)) return err_text("torrent not found: " + id);
            return ok_json({{"ok", true}, {"id", id}, {"only_files", only}});
        }
    });

    out.push_back({
        "control_torrent",
        "控制任务生命周期：pause / resume / delete。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "action"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"action", {{"type", "string"}, {"enum", nlohmann::json::array({"pause", "resume", "delete"})}}},
                {"delete_files", {{"type", "boolean"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            const std::string action = arg_string(args, "action");
            bool ok = false;
            if (action == "pause") ok = eng.pause_torrent(id);
            else if (action == "resume") ok = eng.resume_torrent(id);
            else if (action == "delete") ok = eng.delete_torrent(id, arg_bool(args, "delete_files", false));
            else return err_text("unsupported action: " + action);
            if (!ok) return err_text("torrent not found or action failed: " + id);
            return ok_json({{"ok", true}, {"id", id}, {"action", action}});
        }
    });

    out.push_back({
        "set_sequential_mode",
        "实时开关指定任务的 libtorrent sequential_download（顺序下载）标志。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "enabled"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"enabled", {{"type", "boolean"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            const bool enabled = arg_bool(args, "enabled", true);
            if (!eng.set_sequential_download(id, enabled)) return err_text("torrent not found: " + id);
            return ok_json({{"ok", true}, {"id", id}, {"sequential_download", enabled}});
        }
    });

    out.push_back({
        "set_piece_priority",
        "调试用：手动调整指定分片区间 [start_piece, end_piece] 的下载优先级（0=跳过, 4=默认, 6=高, 7=最高）。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "start_piece", "end_piece", "priority"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"start_piece", {{"type", "integer"}}},
                {"end_piece", {{"type", "integer"}}},
                {"priority", {{"type", "integer"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            const int s = arg_int(args, "start_piece", 0);
            const int e = arg_int(args, "end_piece", s);
            const int prio = std::clamp(arg_int(args, "priority", 6), 0, 7);
            if (!eng.set_piece_priority_range(id, s, e, prio)) return err_text("torrent not found: " + id);
            return ok_json({{"ok", true}, {"id", id}, {"start_piece", s}, {"end_piece", e}, {"priority", prio}});
        }
    });
}

} // namespace magplay::mcp
