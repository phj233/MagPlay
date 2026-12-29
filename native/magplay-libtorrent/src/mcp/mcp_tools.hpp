#pragma once

#include <functional>
#include <string>
#include <vector>

#include <nlohmann/json.hpp>

namespace magplay {

class TorrentEngine;

namespace mcp {

/// 单个 MCP 工具定义与处理函数，按领域分包注册。
struct ToolDef {
    std::string name;
    std::string description;
    nlohmann::json input_schema;
    std::function<nlohmann::json(TorrentEngine&, const nlohmann::json& args)> handler;
};

/// 构造成功的 MCP JSON 文本返回体（紧凑序列化以节省 Agent token）。
inline nlohmann::json ok_json(const nlohmann::json& payload) {
    return {
        {"content", nlohmann::json::array({
            {{"type", "text"}, {"text", payload.dump()}}
        })},
        {"isError", false}
    };
}

/// 构造失败的 MCP 工具返回体。
inline nlohmann::json err_text(const std::string& message) {
    return {
        {"content", nlohmann::json::array({
            {{"type", "text"}, {"text", message}}
        })},
        {"isError", true}
    };
}

inline std::string arg_string(const nlohmann::json& args, const char* key, const std::string& def = "") {
    if (!args.is_object() || !args.contains(key)) return def;
    if (args[key].is_string()) return args[key].get<std::string>();
    if (args[key].is_number_integer()) return std::to_string(args[key].get<std::int64_t>());
    return def;
}

inline int arg_int(const nlohmann::json& args, const char* key, int def = 0) {
    if (!args.is_object() || !args.contains(key) || !args[key].is_number_integer()) return def;
    return args[key].get<int>();
}

inline std::int64_t arg_i64(const nlohmann::json& args, const char* key, std::int64_t def = 0) {
    if (!args.is_object() || !args.contains(key) || !args[key].is_number_integer()) return def;
    return args[key].get<std::int64_t>();
}

inline bool arg_bool(const nlohmann::json& args, const char* key, bool def = false) {
    if (!args.is_object() || !args.contains(key) || !args[key].is_boolean()) return def;
    return args[key].get<bool>();
}

// 各领域分包注册函数
void register_engine_tools(std::vector<ToolDef>& out);
void register_torrent_tools(std::vector<ToolDef>& out);
void register_streaming_tools(std::vector<ToolDef>& out);
void register_peers_trackers_tools(std::vector<ToolDef>& out);
void register_settings_tools(std::vector<ToolDef>& out);

} // namespace mcp
} // namespace magplay
