#include "mcp_tools.hpp"
#include "../engine.hpp"

#include <algorithm>
#include <cstdint>
#include <vector>

namespace magplay::mcp {

void register_torrent_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "list_torrents",
        "List compact summaries of all torrents (id, info_hash, name, state, progress, speeds, peer counts).",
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
        "Parse or add a magnet link (list_only=true fetches metadata without starting downloads).",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"magnet"})},
            {"properties", {
                {"magnet", {{"type", "string"}, {"description", "magnet:?xt=... URI"}}},
                {"list_only", {{"type", "boolean"}, {"description", "Fetch metadata only without downloading"}}},
                {"overwrite", {{"type", "boolean"}, {"description", "Overwrite existing task"}}},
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
        "Get file list, indices, sizes, selection state, and local stream URLs for a torrent.",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}, {"description", "Numeric task ID or info_hash"}}}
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
        "Update the selected file indices for a torrent.",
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
        "Control torrent lifecycle: pause / resume / delete.",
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
        "Toggle libtorrent sequential_download flag on a torrent.",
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
        "Debug: set download priority for pieces [start_piece, end_piece] (0=skip, 4=default, 6=high, 7=top).",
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
