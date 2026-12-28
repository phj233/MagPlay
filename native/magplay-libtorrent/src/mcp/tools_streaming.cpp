#include "mcp_tools.hpp"
#include "../engine.hpp"

#include <cstdint>

namespace magplay::mcp {

void register_streaming_tools(std::vector<ToolDef>& out) {
    out.push_back({
        "get_torrent_stats",
        "获取指定任务的详细实时指标与首尾/播放窗口分片摘要（替代截图查速度、进度、连接池与连续缓冲）。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"file_index", {{"type", "integer"}, {"description", "可选：要检查首尾/连续缓冲的文件索引，默认 0"}}}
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
        "返回指定任务的 RLE 压缩已拥有分片区间与缺失的首尾/播放游标邻近分片索引，极低 token 开销。",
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
        "检查指定文件与可选字节偏移处对应的分片是否已就绪、首尾 moov 分片状态与流地址。",
        {
            {"type", "object"},
            {"required", nlohmann::json::array({"id", "file_index"})},
            {"properties", {
                {"id", {{"type", "string"}}},
                {"file_index", {{"type", "integer"}}},
                {"offset_bytes", {{"type", "integer"}, {"description", "可选：检查的文件内字节偏移"}}}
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
        "获取 UI 侧推送的最新播放器状态快照（播放/缓冲、进度、时长、分辨率、报错信息与更新时间）。",
        {{"type", "object"}, {"properties", nlohmann::json::object()}},
        [](TorrentEngine& eng, const nlohmann::json&) {
            return ok_json(eng.get_player_state());
        }
    });
}

} // namespace magplay::mcp
