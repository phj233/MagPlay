#pragma once

#include <cstdint>
#include <filesystem>
#include <string>
#include <string_view>
#include <vector>

#include <libtorrent/address.hpp>
#include <libtorrent/info_hash.hpp>
#include <libtorrent/ip_filter.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/socket.hpp>

namespace magplay {

namespace fs = std::filesystem;

inline constexpr std::int64_t kHeadPrefetchBytes = 4LL * 1024 * 1024;
inline constexpr std::int64_t kTailPrefetchSmall = 4LL * 1024 * 1024;
inline constexpr std::int64_t kTailPrefetchMedium = 12LL * 1024 * 1024;
inline constexpr std::int64_t kTailPrefetchLarge = 24LL * 1024 * 1024;
inline constexpr std::int64_t kLookaheadBytes = 32LL * 1024 * 1024;
inline constexpr std::int64_t kMaxLookaheadBytes = 64LL * 1024 * 1024;

std::string to_lower(std::string s);
std::string trim(const std::string& s);
bool contains_icase(std::string_view haystack, std::string_view needle_lower);
bool is_leech_client(const libtorrent::peer_info& p);
std::string sha1_hex(const libtorrent::info_hash_t& ih);
std::string format_duration_eta(std::int64_t remaining_bytes, int download_rate);
std::string format_endpoint(const libtorrent::tcp::endpoint& ep);
std::int64_t tail_prefetch_for_file(std::int64_t file_size);

std::vector<char> read_file_bytes(const fs::path& p);
void write_file_bytes(const fs::path& p, const std::vector<char>& buf);
bool parse_peer_endpoint(const std::string& raw, libtorrent::tcp::endpoint* out);
std::string load_text_from_url_or_path(const std::string& src);
int parse_ip_filter_lines(const std::string& text, libtorrent::ip_filter* filter, int flags);

/// 从已落盘的 MP4 文件头解析顶层 box 链，精确计算 moov 所在字节区间。
bool probe_mp4_moov_bytes(
    const std::string& full_path,
    std::int64_t file_size,
    std::int64_t* out_start,
    std::int64_t* out_end,
    bool* out_faststart
);

template <typename Map>
void erase_map_by_prefix(Map& m, const std::string& prefix) {
    for (auto it = m.begin(); it != m.end(); ) {
        it = (it->first.rfind(prefix, 0) == 0) ? m.erase(it) : std::next(it);
    }
}

template <typename Set>
void erase_set_by_prefix(Set& s, const std::string& prefix) {
    for (auto it = s.begin(); it != s.end(); ) {
        it = (it->rfind(prefix, 0) == 0) ? s.erase(it) : std::next(it);
    }
}

} // namespace magplay
