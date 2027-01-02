#include "engine_helpers.hpp"

#include <algorithm>
#include <cctype>
#include <cstring>
#include <fstream>
#include <sstream>

#include <httplib.h>
#include <libtorrent/error_code.hpp>

namespace lt = libtorrent;

namespace magplay {

namespace {

inline unsigned char ascii_lower(unsigned char c) {
    return (c >= 'A' && c <= 'Z') ? static_cast<unsigned char>(c + ('a' - 'A')) : c;
}

std::uint32_t read_be32(const unsigned char* p) {
    return (static_cast<std::uint32_t>(p[0]) << 24) |
           (static_cast<std::uint32_t>(p[1]) << 16) |
           (static_cast<std::uint32_t>(p[2]) << 8) |
           static_cast<std::uint32_t>(p[3]);
}

std::uint64_t read_be64(const unsigned char* p) {
    return (static_cast<std::uint64_t>(read_be32(p)) << 32) |
           static_cast<std::uint64_t>(read_be32(p + 4));
}

} // namespace

std::string to_lower(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c) {
        return static_cast<char>(ascii_lower(c));
    });
    return s;
}

std::string trim(const std::string& s) {
    std::size_t a = 0;
    while (a < s.size() && std::isspace(static_cast<unsigned char>(s[a]))) ++a;
    std::size_t b = s.size();
    while (b > a && std::isspace(static_cast<unsigned char>(s[b - 1]))) --b;
    return s.substr(a, b - a);
}

bool contains_icase(std::string_view haystack, std::string_view needle_lower) {
    if (needle_lower.empty()) return true;
    if (haystack.size() < needle_lower.size()) return false;
    const std::size_t limit = haystack.size() - needle_lower.size();
    for (std::size_t i = 0; i <= limit; ++i) {
        std::size_t j = 0;
        while (j < needle_lower.size() &&
               ascii_lower(static_cast<unsigned char>(haystack[i + j])) == static_cast<unsigned char>(needle_lower[j])) {
            ++j;
        }
        if (j == needle_lower.size()) return true;
    }
    return false;
}

bool is_leech_client(const lt::peer_info& p) {
    // 零堆分配匹配客户端名称与 Peer ID 前缀，避免每秒轮询反复构造小写字符串
    static constexpr std::string_view kBlockedClients[] = {
        "gopeed", "xunlei", "thunder", "qqdownload", "cacaoweb",
    };
    for (std::string_view sig : kBlockedClients) {
        if (contains_icase(p.client, sig)) {
            return true;
        }
    }
    if (p.pid.size() >= 3) {
        static constexpr const char* kBlockedPrefixes[] = {
            "-XL", "-SD", "-XF", "-QD", "-BN",
        };
        const char* pid_data = p.pid.data();
        for (const char* pre : kBlockedPrefixes) {
            if (std::memcmp(pid_data, pre, 3) == 0) {
                return true;
            }
        }
    }
    return false;
}

std::string sha1_hex(const lt::info_hash_t& ih) {
    static constexpr char kHex[] = "0123456789abcdef";
    const char* raw = nullptr;
    if (ih.has_v1()) {
        raw = ih.v1.data();
    } else if (ih.has_v2()) {
        raw = ih.v2.data();
    } else {
        return {};
    }
    std::string out(40, '\0');
    for (std::size_t i = 0; i < 20; ++i) {
        const auto b = static_cast<unsigned char>(raw[i]);
        out[i * 2] = kHex[b >> 4];
        out[i * 2 + 1] = kHex[b & 0x0Fu];
    }
    return out;
}

std::string format_duration_eta(std::int64_t remaining_bytes, int download_rate) {
    if (remaining_bytes <= 0 || download_rate <= 0) {
        return "";
    }
    const std::int64_t secs = remaining_bytes / download_rate;
    if (secs >= 3600) {
        return std::to_string(secs / 3600) + "h " + std::to_string((secs % 3600) / 60) + "m";
    }
    if (secs >= 60) {
        return std::to_string(secs / 60) + "m " + std::to_string(secs % 60) + "s";
    }
    return std::to_string(secs) + "s";
}

std::string format_endpoint(const lt::tcp::endpoint& ep) {
    const auto addr = ep.address();
    const std::string ip = addr.to_string();
    const std::string port = std::to_string(ep.port());
    std::string out;
    if (addr.is_v6()) {
        out.reserve(ip.size() + port.size() + 3);
        out.push_back('[');
        out += ip;
        out += "]:";
        out += port;
    } else {
        out.reserve(ip.size() + port.size() + 1);
        out += ip;
        out.push_back(':');
        out += port;
    }
    return out;
}

std::int64_t tail_prefetch_for_file(std::int64_t file_size) {
    if (file_size > 2LL * 1024 * 1024 * 1024) return kTailPrefetchLarge;
    if (file_size > 500LL * 1024 * 1024) return kTailPrefetchMedium;
    return kTailPrefetchSmall;
}

std::vector<char> read_file_bytes(const fs::path& p) {
    std::ifstream ifs(p, std::ios::binary);
    if (!ifs) return {};
    return std::vector<char>((std::istreambuf_iterator<char>(ifs)), std::istreambuf_iterator<char>());
}

void write_file_bytes(const fs::path& p, const std::vector<char>& buf) {
    std::ofstream ofs(p, std::ios::binary | std::ios::trunc);
    if (!ofs) return;
    ofs.write(buf.data(), static_cast<std::streamsize>(buf.size()));
}

bool parse_peer_endpoint(const std::string& raw, lt::tcp::endpoint* out) {
    const std::string s = trim(raw);
    if (s.empty()) return false;
    std::string host;
    std::string port_str;
    if (s.front() == '[') {
        const auto close_br = s.find(']');
        if (close_br == std::string::npos || close_br + 2 >= s.size() || s[close_br + 1] != ':') {
            return false;
        }
        host = s.substr(1, close_br - 1);
        port_str = s.substr(close_br + 2);
    } else {
        const auto colon = s.rfind(':');
        if (colon == std::string::npos || colon == 0 || colon + 1 >= s.size()) {
            return false;
        }
        host = s.substr(0, colon);
        port_str = s.substr(colon + 1);
    }
    try {
        lt::error_code ec;
        const auto addr = lt::make_address(host, ec);
        if (ec) return false;
        const int port = std::stoi(port_str);
        if (port <= 0 || port > 65535) return false;
        if (out) *out = lt::tcp::endpoint(addr, static_cast<unsigned short>(port));
        return true;
    } catch (...) {
        return false;
    }
}

std::string load_text_from_url_or_path(const std::string& src) {
    if (src.empty()) return {};
    if (src.rfind("http://", 0) == 0 || src.rfind("https://", 0) == 0) {
        const auto scheme_end = src.find("://");
        const auto path_start = src.find('/', scheme_end + 3);
        const std::string host = path_start == std::string::npos ? src : src.substr(0, path_start);
        const std::string path = path_start == std::string::npos ? "/" : src.substr(path_start);
        httplib::Client cli(host);
        cli.set_follow_location(true);
        cli.set_connection_timeout(6, 0);
        cli.set_read_timeout(10, 0);
        if (auto res = cli.Get(path)) {
            if (res->status >= 200 && res->status < 300) {
                return res->body;
            }
        }
        return {};
    }
    const auto bytes = read_file_bytes(fs::u8path(src));
    return std::string(bytes.begin(), bytes.end());
}

int parse_ip_filter_lines(const std::string& text, lt::ip_filter* filter, int flags) {
    int count = 0;
    std::istringstream iss(text);
    std::string line;
    while (std::getline(iss, line)) {
        line = trim(line);
        if (line.empty() || line[0] == '#') continue;
        // 兼容 P2P 格式：Description:start_ip-end_ip
        const auto colon = line.rfind(':');
        const auto dash = line.find('-', colon == std::string::npos ? 0 : colon);
        if (dash != std::string::npos) {
            const auto after_colon = colon == std::string::npos ? 0 : colon + 1;
            const std::string start_s = trim(line.substr(after_colon, dash - after_colon));
            const std::string end_s = trim(line.substr(dash + 1));
            lt::error_code ec1, ec2;
            const auto a1 = lt::make_address(start_s, ec1);
            const auto a2 = lt::make_address(end_s, ec2);
            if (!ec1 && !ec2 && a1.is_v4() == a2.is_v4()) {
                filter->add_rule(a1, a2, flags);
                count++;
                continue;
            }
        }
        // 兼容 CIDR 格式：a.b.c.d/n（仅处理 IPv4 常见掩码）
        const auto slash = line.find('/');
        if (slash != std::string::npos) {
            lt::error_code ec;
            const auto addr = lt::make_address(trim(line.substr(0, slash)), ec);
            if (!ec && addr.is_v4()) {
                try {
                    const int prefix = std::stoi(trim(line.substr(slash + 1)));
                    if (prefix >= 0 && prefix <= 32) {
                        const std::uint32_t ip = addr.to_v4().to_uint();
                        const std::uint32_t mask = prefix == 0 ? 0u : (0xFFFFFFFFu << (32 - prefix));
                        const std::uint32_t lo = ip & mask;
                        const std::uint32_t hi = lo | (~mask);
                        filter->add_rule(lt::address_v4(lo), lt::address_v4(hi), flags);
                        count++;
                        continue;
                    }
                } catch (...) {
                }
            }
        }
        // 纯单 IP
        lt::error_code ec;
        const auto single = lt::make_address(line, ec);
        if (!ec) {
            filter->add_rule(single, single, flags);
            count++;
        }
    }
    return count;
}

bool probe_mp4_moov_bytes(
    const std::string& full_path,
    std::int64_t file_size,
    std::int64_t* out_start,
    std::int64_t* out_end,
    bool* out_faststart
) {
    if (full_path.empty() || file_size < 16) return false;
    std::ifstream ifs(fs::u8path(full_path), std::ios::binary);
    if (!ifs) return false;
    constexpr std::size_t kHeaderBuf = 64 * 1024;
    std::vector<unsigned char> buf(std::min<std::size_t>(kHeaderBuf, static_cast<std::size_t>(file_size)));
    ifs.read(reinterpret_cast<char*>(buf.data()), static_cast<std::streamsize>(buf.size()));
    const std::size_t got = static_cast<std::size_t>(ifs.gcount());
    if (got < 16) return false;
    // 校验首个 box 为 ftyp，兼容扩展名不规范的 MP4/M4V/MOV
    if (std::memcmp(buf.data() + 4, "ftyp", 4) != 0) return false;

    std::uint64_t pos = 0;
    const std::uint64_t fsize = static_cast<std::uint64_t>(file_size);
    while (pos + 8 <= got) {
        const unsigned char* hdr = buf.data() + pos;
        std::uint64_t box_size = read_be32(hdr);
        const char* type = reinterpret_cast<const char*>(hdr + 4);
        std::uint64_t hdr_len = 8;
        if (box_size == 1) {
            if (pos + 16 > got) break;
            box_size = read_be64(hdr + 8);
            hdr_len = 16;
        } else if (box_size == 0) {
            box_size = fsize - pos;
        }
        if (box_size < hdr_len || pos + box_size > fsize + 16) break;

        if (std::memcmp(type, "moov", 4) == 0) {
            const std::uint64_t end = std::min(fsize, pos + box_size);
            if (out_faststart) *out_faststart = (pos < (4ULL * 1024 * 1024));
            if (out_start) *out_start = static_cast<std::int64_t>(pos);
            if (out_end) *out_end = static_cast<std::int64_t>(end);
            return true;
        }
        if (std::memcmp(type, "mdat", 4) == 0) {
            const std::uint64_t after_mdat = pos + box_size;
            if (after_mdat < fsize) {
                // 大多数非 faststart MP4 的 moov 紧随 mdat 之后，直接精准锁定 [after_mdat, file_size)
                if (out_faststart) *out_faststart = false;
                if (out_start) *out_start = static_cast<std::int64_t>(after_mdat);
                if (out_end) *out_end = file_size;
                return true;
            }
            return false;
        }
        pos += box_size;
    }
    return false;
}

} // namespace magplay
