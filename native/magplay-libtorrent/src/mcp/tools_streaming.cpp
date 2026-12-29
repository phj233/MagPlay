#include "mcp_tools.hpp"
#include "../engine.hpp"

#include <cstdint>

namespace magplay::mcp {

void register_streaming_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "get_torrent_stats",
        "Get detailed real-time stats plus header/footer and playback-window piece summary for a torrent.",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"file_index", {{"type", "integer"}, {"description", "Optional file index to inspect (default 0)"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            bool found = false;
            const auto stats = eng.get_stats_v1(id, &found);
            if (!found) return err_text("torrent not found: " + id);
            bool pfound = false;
            const auto pieces = eng.get_piece_summary(id, arg_int(args, "file_index", 0), 0, &pfound);
            return ok_json({
                {"id", id},
                {"stats", stats},
                {"pieces", pfound ? pieces : nlohmann::json(nullptr)}
            });
        }
    });

    out.push_back({
        "get_piece_map",
        "Return RLE-compressed owned piece ranges and missing head/tail/playback-cursor pieces.",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"file_index", {{"type", "integer"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            bool found = false;
            const auto summary = eng.get_piece_summary(id, arg_int(args, "file_index", 0), 0, &found);
            if (!found) return err_text("torrent not found: " + id);
            return ok_json(summary);
        }
    });

    out.push_back({
        "probe_file_stream",
        "Inspect whether pieces at a file/byte offset are ready, head/tail moov status, and local stream URL.",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "file_index"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"file_index", {{"type", "integer"}}},
                {"offset_bytes", {{"type", "integer"}, {"description", "Optional byte offset within the file"}}}
            }}
        },
        [](TorrentEngine& eng, const nlohmann::json& args) {
            const std::string id = arg_string(args, "id");
            const int fi = arg_int(args, "file_index", 0);
            const std::int64_t offset = std::max<std::int64_t>(0, arg_i64(args, "offset_bytes", 0));
            bool found = false;
            auto summary = eng.get_piece_summary(id, fi, offset, &found);
            if (!found) return err_text("stream target not found: " + id);
            summary["stream_url"] = "http://127.0.0.1:" + std::to_string(eng.port()) +
                "/torrents/" + id + "/stream/" + std::to_string(fi);
            return ok_json(summary);
        }
    });

    out.push_back({
        "get_player_state",
        "Get the latest player state snapshot pushed from the UI (playing/buffering, position, duration, resolution, error, age).",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            return ok_json(eng.get_player_state());
        }
    });
}

} // namespace magplay::mcp
