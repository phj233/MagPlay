#include "tracker_ops.hpp"

#include <algorithm>
#include <array>
#include <cctype>
#include <cstdint>
#include <cstring>
#include <future>
#include <string>
#include <vector>

#include <httplib.h>

#ifdef _WIN32
#include <winsock2.h>
#include <ws2tcpip.h>
using sock_t = SOCKET;
static inline void close_sock(sock_t s) { closesocket(s); }
#else
#include <arpa/inet.h>
#include <netdb.h>
#include <netinet/in.h>
#include <sys/socket.h>
#include <unistd.h>
using sock_t = int;
#ifndef INVALID_SOCKET
static constexpr sock_t INVALID_SOCKET = -1;
#endif
static inline void close_sock(sock_t s) { close(s); }
#endif

namespace magplay {

namespace {

bool hex_to_hash20(const std::string& hex, std::array<uint8_t, 20>* out) {
    if (hex.size() != 40) return false;
    auto val = [](char c) -> int {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        return -1;
    };
    for (std::size_t i = 0; i < 20; ++i) {
        const int hi = val(hex[i * 2]);
        const int lo = val(hex[i * 2 + 1]);
        if (hi < 0 || lo < 0) return false;
        (*out)[i] = static_cast<uint8_t>((hi << 4) | lo);
    }
    return true;
}

std::string percent_encode(const std::array<uint8_t, 20>& data) {
    static constexpr char kHex[] = "0123456789ABCDEF";
    std::string out;
    out.reserve(60);
    for (uint8_t b : data) {
        out.push_back('%');
        out.push_back(kHex[(b >> 4) & 0xF]);
        out.push_back(kHex[b & 0xF]);
    }
    return out;
}

void write_be32(uint8_t* p, uint32_t v) {
    p[0] = static_cast<uint8_t>((v >> 24) & 0xFF);
    p[1] = static_cast<uint8_t>((v >> 16) & 0xFF);
    p[2] = static_cast<uint8_t>((v >> 8) & 0xFF);
    p[3] = static_cast<uint8_t>(v & 0xFF);
}

void write_be64(uint8_t* p, uint64_t v) {
    write_be32(p, static_cast<uint32_t>(v >> 32));
    write_be32(p + 4, static_cast<uint32_t>(v & 0xFFFFFFFFu));
}

uint32_t read_be32(const uint8_t* p) {
    return (static_cast<uint32_t>(p[0]) << 24) |
           (static_cast<uint32_t>(p[1]) << 16) |
           (static_cast<uint32_t>(p[2]) << 8) |
           static_cast<uint32_t>(p[3]);
}

uint64_t read_be64(const uint8_t* p) {
    return (static_cast<uint64_t>(read_be32(p)) << 32) | read_be32(p + 4);
}

nlohmann::json probe_udp(const std::string& url, const std::array<uint8_t, 20>& ih) {
    // 解析 udp://host:port/...
    const std::string rest = url.substr(6);
    const auto slash = rest.find('/');
    const std::string authority = slash == std::string::npos ? rest : rest.substr(0, slash);
    const auto colon = authority.rfind(':');
    if (colon == std::string::npos) {
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "Invalid UDP tracker port"}};
    }
    const std::string host = authority.substr(0, colon);
    const std::string port = authority.substr(colon + 1);

    addrinfo hints{};
    hints.ai_family = AF_INET;
    hints.ai_socktype = SOCK_DGRAM;
    addrinfo* res = nullptr;
    if (getaddrinfo(host.c_str(), port.c_str(), &hints, &res) != 0 || !res) {
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "DNS resolution failed"}};
    }

    sock_t s = socket(res->ai_family, res->ai_socktype, res->ai_protocol);
    if (s == INVALID_SOCKET) {
        freeaddrinfo(res);
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "Failed to create UDP socket"}};
    }

#ifdef _WIN32
    DWORD tv = 3000;
    setsockopt(s, SOL_SOCKET, SO_RCVTIMEO, reinterpret_cast<const char*>(&tv), sizeof(tv));
#else
    struct timeval tv{3, 0};
    setsockopt(s, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
#endif

    // BEP 15 Step 1: connect
    uint8_t conn_req[16] = {};
    write_be64(conn_req, 0x41727101980ULL);
    write_be32(conn_req + 8, 0);
    write_be32(conn_req + 12, 0x4D500101u);

    const bool sent = sendto(s, reinterpret_cast<const char*>(conn_req), sizeof(conn_req), 0,
                             res->ai_addr, static_cast<int>(res->ai_addrlen)) == sizeof(conn_req);
    uint8_t conn_resp[64] = {};
    const auto cn = sent ? recvfrom(s, reinterpret_cast<char*>(conn_resp), sizeof(conn_resp), 0, nullptr, nullptr) : -1;
    if (cn < 16 || read_be32(conn_resp) != 0 || read_be32(conn_resp + 4) != 0x4D500101u) {
        close_sock(s);
        freeaddrinfo(res);
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "UDP connect timed out or invalid response"}};
    }
    const uint64_t conn_id = read_be64(conn_resp + 8);

    // BEP 15 Step 2: scrape
    uint8_t scrape_req[36] = {};
    write_be64(scrape_req, conn_id);
    write_be32(scrape_req + 8, 2);
    write_be32(scrape_req + 12, 0x4D500202u);
    std::memcpy(scrape_req + 16, ih.data(), 20);

    int peers = 0;
    bool ok = false;
    if (sendto(s, reinterpret_cast<const char*>(scrape_req), sizeof(scrape_req), 0,
               res->ai_addr, static_cast<int>(res->ai_addrlen)) == sizeof(scrape_req)) {
        uint8_t sresp[64] = {};
        const auto sn = recvfrom(s, reinterpret_cast<char*>(sresp), sizeof(sresp), 0, nullptr, nullptr);
        if (sn >= 20 && read_be32(sresp) == 2 && read_be32(sresp + 4) == 0x4D500202u) {
            const uint32_t seeders = read_be32(sresp + 8);
            const uint32_t leechers = read_be32(sresp + 16);
            peers = static_cast<int>(seeders + leechers);
            ok = true;
        }
    }
    close_sock(s);
    freeaddrinfo(res);
    return {
        {"url", url},
        {"ok", ok},
        {"peers", peers},
        {"error", ok ? nlohmann::json(nullptr) : nlohmann::json("UDP scrape timed out")},
    };
}

nlohmann::json probe_http(const std::string& url, const std::array<uint8_t, 20>& ih) {
    const bool is_https = url.rfind("https://", 0) == 0;
#ifndef MAGPLAY_HAS_OPENSSL
    if (is_https) {
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "OpenSSL not enabled in this build"}};
    }
#endif
    const std::string scheme = is_https ? "https://" : "http://";
    const std::string rest = url.substr(scheme.size());
    const auto slash = rest.find('/');
    const std::string authority = slash == std::string::npos ? rest : rest.substr(0, slash);
    std::string path = slash == std::string::npos ? "/scrape" : rest.substr(slash);
    // 将 /announce 替换为 /scrape 避免干扰真实汇报统计
    const auto ann_pos = path.find("/announce");
    if (ann_pos != std::string::npos) {
        path.replace(ann_pos, 9, "/scrape");
    }
    const std::string sep = path.find('?') == std::string::npos ? "?" : "&";
    path += sep + "info_hash=" + percent_encode(ih);

    httplib::Client cli(scheme + authority);
    cli.set_connection_timeout(3, 0);
    cli.set_read_timeout(4, 0);
    cli.set_follow_location(true);
    auto res = cli.Get(path);
    if (!res) {
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "HTTP request failed or timed out"}};
    }
    if (res->status < 200 || res->status >= 300) {
        return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "HTTP " + std::to_string(res->status)}};
    }
    auto extract_int = [&res](const std::string& key) -> int {
        const auto pos = res->body.find(key);
        if (pos == std::string::npos) return 0;
        const std::size_t num_start = pos + key.size();
        if (num_start >= res->body.size() || res->body[num_start] != 'i') return 0;
        const auto end = res->body.find('e', num_start + 1);
        if (end == std::string::npos) return 0;
        try {
            return std::max(0, std::stoi(res->body.substr(num_start + 1, end - num_start - 1)));
        } catch (...) {
            return 0;
        }
    };
    const int peers = extract_int("8:complete") + extract_int("10:incomplete");
    return {{"url", url}, {"ok", true}, {"peers", peers}, {"error", nullptr}};
}

} // namespace

nlohmann::json probe_trackers(const std::string& info_hash_hex, const std::vector<std::string>& trackers) {
    std::array<uint8_t, 20> ih{};
    if (!hex_to_hash20(info_hash_hex, &ih)) {
        return {
            {"ok", false},
            {"info_hash", info_hash_hex},
            {"peers_found", 0},
            {"trackers_checked", 0},
            {"trackers_succeeded", 0},
            {"message", "Invalid InfoHash"},
            {"details", nlohmann::json::array()},
        };
    }

    std::vector<std::future<nlohmann::json>> futs;
    futs.reserve(trackers.size());
    for (const auto& url : trackers) {
        futs.push_back(std::async(std::launch::async, [url, ih]() -> nlohmann::json {
            if (url.rfind("udp://", 0) == 0) {
                return probe_udp(url, ih);
            }
            if (url.rfind("http://", 0) == 0 || url.rfind("https://", 0) == 0) {
                return probe_http(url, ih);
            }
            return {{"url", url}, {"ok", false}, {"peers", 0}, {"error", "Unsupported tracker protocol"}};
        }));
    }

    nlohmann::json details = nlohmann::json::array();
    int succeeded = 0;
    int total_peers = 0;
    for (auto& f : futs) {
        auto item = f.get();
        if (item.value("ok", false)) {
            ++succeeded;
            total_peers = std::max(total_peers, item.value("peers", 0));
        }
        details.push_back(std::move(item));
    }

    return {
        {"ok", true},
        {"info_hash", info_hash_hex},
        {"peers_found", total_peers},
        {"trackers_checked", static_cast<int>(trackers.size())},
        {"trackers_succeeded", succeeded},
        {"message", "Probe completed (" + std::to_string(succeeded) + "/" + std::to_string(trackers.size()) + " reachable)"},
        {"details", std::move(details)},
    };
}

} // namespace magplay
