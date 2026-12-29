#include "mcp_server.hpp"
#include "../engine.hpp"

#include <httplib.h>

namespace magplay::mcp {

namespace {

bool is_allowed_origin(const httplib::Request& req) {
    if (!req.has_header("Origin")) return true;
    const std::string origin = req.get_header_value("Origin");
    if (origin.empty()) return true;
    // 防止浏览器侧 DNS Rebinding / CSRF 攻击本地回环调试端口
    return origin.rfind("http://127.0.0.1", 0) == 0 ||
        origin.rfind("http://localhost", 0) == 0 ||
        origin.rfind("https://127.0.0.1", 0) == 0 ||
        origin.rfind("https://localhost", 0) == 0;
}

nlohmann::json rpc_error(const nlohmann::json& id, int code, const std::string& message) {
    return {
        {"jsonrpc", "2.0"},
        {"id", id},
        {"error", {
            {"code", code},
            {"message", message}
        }}
    };
}

} // namespace

McpServer::McpServer(TorrentEngine& engine) : engine_(engine) {
    register_engine_tools(tools_);
    register_torrent_tools(tools_);
    register_streaming_tools(tools_);
    register_peers_trackers_tools(tools_);
    register_settings_tools(tools_);
}

nlohmann::json McpServer::handle_rpc(const nlohmann::json& req) {
    if (!req.is_object()) {
        return rpc_error(nullptr, -32600, "Invalid Request");
    }
    const nlohmann::json id = req.contains("id") ? req["id"] : nlohmann::json(nullptr);
    const std::string method = arg_string(req, "method");
    const nlohmann::json params = req.contains("params") && req["params"].is_object()
        ? req["params"]
        : nlohmann::json::object();

    if (method == "initialize") {
        return {
            {"jsonrpc", "2.0"},
            {"id", id},
            {"result", {
                {"protocolVersion", "2025-03-26"},
                {"capabilities", {
                    {"tools", {{"listChanged", false}}}
                }},
                {"serverInfo", {
                    {"name", "magplay-mcp"},
                    {"version", "0.7.0"}
                }}
            }}
        };
    }
    if (method == "notifications/initialized" || method == "notifications/cancelled") {
        // 通知类消息无需响应体
        return nlohmann::json();
    }
    if (method == "ping") {
        return {{"jsonrpc", "2.0"}, {"id", id}, {"result", nlohmann::json::object()}};
    }
    if (method == "tools/list") {
        nlohmann::json arr = nlohmann::json::array();
        for (const auto& t : tools_) {
            arr.push_back({
                {"name", t.name},
                {"description", t.description},
                {"inputSchema", t.input_schema}
            });
        }
        return {{"jsonrpc", "2.0"}, {"id", id}, {"result", {{"tools", std::move(arr)}}}};
    }
    if (method == "tools/call") {
        const std::string name = arg_string(params, "name");
        const nlohmann::json args = params.contains("arguments") && params["arguments"].is_object()
            ? params["arguments"]
            : nlohmann::json::object();
        for (const auto& t : tools_) {
            if (t.name == name) {
                try {
                    return {{"jsonrpc", "2.0"}, {"id", id}, {"result", t.handler(engine_, args)}};
                } catch (const std::exception& e) {
                    return {{"jsonrpc", "2.0"}, {"id", id}, {"result", err_text(e.what())}};
                }
            }
        }
        return rpc_error(id, -32601, "Unknown tool: " + name);
    }
    return rpc_error(id, -32601, "Method not found: " + method);
}

void McpServer::mount(httplib::Server& server) {
    // 便于人工或 Agent 快速探活发现端口、协议版本与工具列表数量
    server.Get("/mcp", [this](const httplib::Request& req, httplib::Response& res) {
        if (!is_allowed_origin(req)) {
            res.status = 403;
            res.set_content(R"({"error":"forbidden origin"})", "application/json; charset=utf-8");
            return;
        }
        if (!engine_.mcp_enabled()) {
            res.status = 403;
            res.set_content(R"({"error":"mcp disabled in settings"})", "application/json; charset=utf-8");
            return;
        }
        nlohmann::json names = nlohmann::json::array();
        for (const auto& t : tools_) names.push_back(t.name);
        const nlohmann::json info = {
            {"name", "magplay-mcp"},
            {"version", "0.7.0"},
            {"protocol", "2025-03-26"},
            {"transport", "streamable-http"},
            {"endpoint", "http://127.0.0.1:" + std::to_string(engine_.port()) + "/mcp"},
            {"tool_count", tools_.size()},
            {"tools", std::move(names)}
        };
        res.status = 200;
        res.set_content(info.dump(), "application/json; charset=utf-8");
    });

    server.Post("/mcp", [this](const httplib::Request& req, httplib::Response& res) {
        if (!is_allowed_origin(req)) {
            res.status = 403;
            res.set_content(rpc_error(nullptr, -32000, "Forbidden Origin").dump(), "application/json; charset=utf-8");
            return;
        }
        if (!engine_.mcp_enabled()) {
            res.status = 403;
            res.set_content(rpc_error(nullptr, -32001, "MCP server is disabled in MagPlay settings").dump(), "application/json; charset=utf-8");
            return;
        }
        nlohmann::json body;
        try {
            body = nlohmann::json::parse(req.body);
        } catch (const std::exception& e) {
            res.status = 400;
            res.set_content(rpc_error(nullptr, -32700, std::string("Parse error: ") + e.what()).dump(), "application/json; charset=utf-8");
            return;
        }

        if (body.is_array()) {
            nlohmann::json batch = nlohmann::json::array();
            for (const auto& item : body) {
                auto out = handle_rpc(item);
                if (!out.is_null()) batch.push_back(std::move(out));
            }
            if (batch.empty()) {
                res.status = 202;
                return;
            }
            res.status = 200;
            res.set_content(batch.dump(), "application/json; charset=utf-8");
            return;
        }

        auto out = handle_rpc(body);
        if (out.is_null()) {
            res.status = 202;
            return;
        }
        res.status = 200;
        res.set_content(out.dump(), "application/json; charset=utf-8");
    });

    // 接收 UI 侧周期性推送的 ExoPlayer / AVPlayer 实时播放状态快照（仅限本地回环）
    server.Post("/debug/player_state", [this](const httplib::Request& req, httplib::Response& res) {
        if (!is_allowed_origin(req)) {
            res.status = 403;
            return;
        }
        try {
            auto j = nlohmann::json::parse(req.body);
            if (j.is_object()) {
                engine_.set_player_state(j);
                res.status = 200;
                res.set_content(R"({"ok":true})", "application/json; charset=utf-8");
                return;
            }
        } catch (...) {
        }
        res.status = 400;
        res.set_content(R"({"ok":false})", "application/json; charset=utf-8");
    });

    // Receive app settings snapshots from UI and return queued patches from MCP tools (loopback only)
    server.Post("/debug/app_settings", [this](const httplib::Request& req, httplib::Response& res) {
        if (!is_allowed_origin(req)) {
            res.status = 403;
            return;
        }
        try {
            auto j = nlohmann::json::parse(req.body);
            if (j.is_object()) {
                engine_.set_app_settings(j);
                const nlohmann::json resp = {
                    {"ok", true},
                    {"pending_patches", engine_.drain_settings_patches()}
                };
                res.status = 200;
                res.set_content(resp.dump(), "application/json; charset=utf-8");
                return;
            }
        } catch (...) {
        }
        res.status = 400;
        res.set_content(R"({"ok":false})", "application/json; charset=utf-8");
    });
}

} // namespace magplay::mcp
