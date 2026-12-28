#pragma once

#include <string>
#include <vector>

#include "mcp_tools.hpp"

namespace httplib {
class Server;
}

namespace magplay {

class TorrentEngine;

namespace mcp {

/// 基于现有本地 127.0.0.1 HTTP 服务的轻量 MCP（JSON-RPC 2.0 Streamable HTTP）处理器。
/// 挂载 `/mcp` 供外部 Agent（经 `adb forward`）或手机本机 Agent 调试查询与控制引擎。
class McpServer {
public:
    explicit McpServer(TorrentEngine& engine);

    void mount(httplib::Server& server);
    nlohmann::json handle_rpc(const nlohmann::json& req);
    std::size_t tool_count() const { return tools_.size(); }

private:
    TorrentEngine& engine_;
    std::vector<ToolDef> tools_;
};

} // namespace mcp
} // namespace magplay
