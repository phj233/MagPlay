#include "network_diag.hpp"

#include <algorithm>
#include <chrono>
#include <cstdint>
#include <cstring>
#include <string>

#ifdef _WIN32
#ifndef NOMINMAX
#define NOMINMAX
#endif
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
static constexpr sock_t INVALID_SOCKET = -1;
static inline void close_sock(sock_t s) { close(s); }
#endif

namespace magplay {

namespace {

constexpr uint32_t kStunCookie = 0x2112A442u;

bool is_global_ipv6(const std::string& ip) {
    struct in6_addr addr{};
    if (inet_pton(AF_INET6, ip.c_str(), &addr) != 1) return false;
    return (addr.s6_addr[0] & 0xE0u) == 0x20u;
}

bool is_private_or_cgnat_v4(const std::string& ip) {
    struct in_addr addr{};
    if (inet_pton(AF_INET, ip.c_str(), &addr) != 1) return false;
    const auto* b = reinterpret_cast<const unsigned char*>(&addr.s_addr);
    return b[0] == 10 || b[0] == 127 || (b[0] == 172 && b[1] >= 16 && b[1] <= 31) ||
           (b[0] == 192 && b[1] == 168) || (b[0] == 100 && b[1] >= 64 && b[1] <= 127);
}

std::string probe_local_ip(int family, const char* dst_ip) {
    sock_t s = socket(family, SOCK_DGRAM, 0);
    if (s == INVALID_SOCKET) return "";
    char buf[INET6_ADDRSTRLEN] = {};
    if (family == AF_INET) {
        sockaddr_in dst{};
        dst.sin_family = AF_INET;
        dst.sin_port = htons(53);
        inet_pton(AF_INET, dst_ip, &dst.sin_addr);
        if (connect(s, reinterpret_cast<sockaddr*>(&dst), sizeof(dst)) == 0) {
            sockaddr_in local{};
            socklen_t len = sizeof(local);
            if (getsockname(s, reinterpret_cast<sockaddr*>(&local), &len) == 0) {
                inet_ntop(AF_INET, &local.sin_addr, buf, sizeof(buf));
            }
        }
    } else {
        sockaddr_in6 dst{};
        dst.sin6_family = AF_INET6;
        dst.sin6_port = htons(53);
        inet_pton(AF_INET6, dst_ip, &dst.sin6_addr);
        if (connect(s, reinterpret_cast<sockaddr*>(&dst), sizeof(dst)) == 0) {
            sockaddr_in6 local{};
            socklen_t len = sizeof(local);
            if (getsockname(s, reinterpret_cast<sockaddr*>(&local), &len) == 0) {
                inet_ntop(AF_INET6, &local.sin6_addr, buf, sizeof(buf));
            }
        }
    }
    close_sock(s);
    return buf;
}

bool probe_stun(const char* host, const char* port, std::string* ext_out, std::int64_t* rtt_out) {
    addrinfo hints{};
    hints.ai_family = AF_INET;
    hints.ai_socktype = SOCK_DGRAM;
    addrinfo* res = nullptr;
    if (getaddrinfo(host, port, &hints, &res) != 0 || !res) return false;
    sock_t s = socket(res->ai_family, res->ai_socktype, res->ai_protocol);
    if (s == INVALID_SOCKET) {
        freeaddrinfo(res);
        return false;
    }
#ifdef _WIN32
    DWORD tv = 2500;
    setsockopt(s, SOL_SOCKET, SO_RCVTIMEO, reinterpret_cast<const char*>(&tv), sizeof(tv));
#else
    struct timeval tv{2, 500000};
    setsockopt(s, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
#endif
    uint8_t req[20] = {};
    req[0] = 0x00;
    req[1] = 0x01;
    req[4] = 0x21;
    req[5] = 0x12;
    req[6] = 0xA4;
    req[7] = 0x42;
    const auto now = std::chrono::steady_clock::now().time_since_epoch().count();
    std::memcpy(req + 8, &now, sizeof(now));

    const auto t0 = std::chrono::steady_clock::now();
    const bool ok_send = sendto(s, reinterpret_cast<const char*>(req), sizeof(req), 0, res->ai_addr, static_cast<int>(res->ai_addrlen)) == sizeof(req);
    uint8_t resp[512] = {};
    const auto n = ok_send ? recvfrom(s, reinterpret_cast<char*>(resp), sizeof(resp), 0, nullptr, nullptr) : -1;
    const auto rtt = std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now() - t0).count();
    close_sock(s);
    freeaddrinfo(res);
    if (n < 20 || resp[0] != 0x01 || resp[1] != 0x01 || std::memcmp(resp + 8, req + 8, 12) != 0) {
        return false;
    }
    const int msg_len = (static_cast<int>(resp[2]) << 8) | resp[3];
    const int end = std::min(static_cast<int>(n), 20 + msg_len);
    for (int pos = 20; pos + 4 <= end;) {
        const uint16_t type = static_cast<uint16_t>((resp[pos] << 8) | resp[pos + 1]);
        const int len = (static_cast<int>(resp[pos + 2]) << 8) | resp[pos + 3];
        pos += 4;
        if (pos + len > end) break;
        if ((type == 0x0020 || type == 0x0001) && len >= 8 && resp[pos + 1] == 0x01) {
            uint16_t p = static_cast<uint16_t>((resp[pos + 2] << 8) | resp[pos + 3]);
            uint8_t ipb[4] = {resp[pos + 4], resp[pos + 5], resp[pos + 6], resp[pos + 7]};
            if (type == 0x0020) {
                p ^= static_cast<uint16_t>(kStunCookie >> 16);
                ipb[0] ^= 0x21;
                ipb[1] ^= 0x12;
                ipb[2] ^= 0xA4;
                ipb[3] ^= 0x42;
            }
            if (ext_out) {
                *ext_out = std::to_string(ipb[0]) + "." + std::to_string(ipb[1]) + "." +
                           std::to_string(ipb[2]) + "." + std::to_string(ipb[3]) + ":" + std::to_string(p);
            }
            if (rtt_out) *rtt_out = rtt;
            return true;
        }
        pos += (len + 3) & ~3;
    }
    return false;
}

} // namespace

nlohmann::json diagnose_network() {
    const std::string local_v4 = probe_local_ip(AF_INET, "1.1.1.1");
    const std::string local_v6 = probe_local_ip(AF_INET6, "2606:4700:4700::1111");
    const bool has_v6 = !local_v6.empty() && is_global_ipv6(local_v6);
    const bool priv_v4 = !local_v4.empty() && is_private_or_cgnat_v4(local_v4);

    std::string ext_addr;
    std::string server_used;
    std::int64_t rtt = 0;
    bool stun_ok = probe_stun("stun.miwifi.com", "3478", &ext_addr, &rtt);
    if (stun_ok) {
        server_used = "stun.miwifi.com:3478";
    } else if (probe_stun("stun.cloudflare.com", "3478", &ext_addr, &rtt)) {
        stun_ok = true;
        server_used = "stun.cloudflare.com:3478";
    }

    std::string nat_code;
    std::string summary;
    if (!stun_ok && !has_v6) {
        nat_code = "stun_timeout_no_ipv6";
        summary = "STUN timed out and no global IPv6 (restricted or UDP blocked)";
    } else if (has_v6 && !stun_ok) {
        nat_code = "ipv6_only";
        summary = "Global IPv6 reachable; IPv4 STUN timed out";
    } else if (stun_ok && !priv_v4 && !local_v4.empty() && ext_addr.rfind(local_v4 + ":", 0) == 0) {
        nat_code = "ipv4_direct";
        summary = "Direct public IPv4";
    } else if (stun_ok && has_v6) {
        nat_code = "dual_stack_nat";
        summary = "IPv4 behind NAT/CGNAT, global IPv6 available";
    } else {
        nat_code = "nat_cgnat";
        summary = "IPv4 behind NAT/CGNAT (BEP 55 / UPnP / NAT-PMP enabled)";
    }

    return {
        {"has_global_ipv6", has_v6},
        {"local_ipv6", local_v6},
        {"local_ipv4", local_v4},
        {"is_private_ipv4", priv_v4},
        {"stun_ok", stun_ok},
        {"stun_server", server_used},
        {"external_addr", ext_addr},
        {"rtt_ms", rtt},
        {"nat_code", nat_code},
        {"nat_summary", summary},
    };
}

} // namespace magplay
