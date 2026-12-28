#pragma once

#include <cstdint>
#include <memory>
#include <string>
#include <thread>

namespace httplib {
class Server;
}

namespace magplay {

class TorrentEngine;

namespace mcp {
class McpServer;
}

/// 轻量 C++ 本地 HTTP/1.1 Range（206）流媒体与控制服务（仅绑定 127.0.0.1）。
class LocalHttpServer {
public:
    explicit LocalHttpServer(TorrentEngine& engine);
    ~LocalHttpServer();

    bool start(uint16_t* out_port, std::string* err_out);
    void stop();
    uint16_t port() const { return port_; }

private:
    void register_routes();

    TorrentEngine& engine_;
    std::unique_ptr<httplib::Server> server_;
    std::unique_ptr<mcp::McpServer> mcp_server_;
    std::thread thread_;
    uint16_t port_ = 0;
};

} // namespace magplay
