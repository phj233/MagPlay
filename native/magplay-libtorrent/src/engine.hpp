#pragma once

#include <atomic>
#include <chrono>
#include <condition_variable>
#include <cstdint>
#include <functional>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <unordered_map>
#include <unordered_set>
#include <vector>

#include <libtorrent/ip_filter.hpp>
#include <libtorrent/session.hpp>
#include <libtorrent/torrent_handle.hpp>
#include <nlohmann/json.hpp>

namespace magplay {

struct EngineConfig {
    int peer_limit = 160;
    int max_request_window = 64;
    int blocking_worker_threads = 0;   // 映射为 libtorrent aio_threads
    int concurrent_init_limit = 0;     // 映射为 libtorrent active_checking
    int download_bps = 0;
    int upload_bps = 0;
    bool enable_dht = true;
    bool enable_lsd = true;
    bool enable_utp = true;
    bool enable_upnp = true;
    bool enable_natpmp = true;
    bool enable_encryption = true;
    bool enable_webtorrent = true;
    bool enable_dht_aggressive = true;
    bool enable_anti_leech = true;
    bool enable_mcp = true;
    bool ipv4_only = false;
    int listen_port = 0;
    int connect_timeout_sec = 8;
    std::string client_name;
    std::string peer_id_prefix;
    std::string blocklist_url;
    std::string allowlist_url;

    static EngineConfig from_json(const nlohmann::json& j);
};

/// 单个磁力流媒体读取等待句柄，配合 piece_deadline 与 alert 唤醒降低起播与跳转延迟。
struct PieceWaitState {
    std::mutex mu;
    std::condition_variable cv;
    bool closed = false;
};

class TorrentEngine {
public:
    static TorrentEngine& instance();

    // 启动 libtorrent session 与本地 HTTP/1.1 Range 服务，返回监听端口。
    std::pair<bool, std::string> start(
        const std::string& download_dir,
        const std::vector<std::string>& default_trackers,
        const EngineConfig& cfg,
        uint16_t* out_port
    );

    void update_limits(int download_bps, int upload_bps);
    void stop();
    uint16_t port() const;

    // 网络切换时节流（5s）重新打开 socket 并触发活跃任务汇报。
    bool notify_network_changed();

    // HTTP API 对应业务操作
    nlohmann::json list_torrents();
    nlohmann::json add_torrent(const nlohmann::json& body, std::string* err_out);
    nlohmann::json get_torrent_details(const std::string& id_or_hash, bool* found);
    bool pause_torrent(const std::string& id_or_hash);
    bool resume_torrent(const std::string& id_or_hash);
    bool delete_torrent(const std::string& id_or_hash, bool delete_files);
    bool update_only_files(const std::string& id_or_hash, const std::vector<int>& only_files);
    nlohmann::json get_stats_v1(const std::string& id_or_hash, bool* found);
    nlohmann::json get_peer_stats(const std::string& id_or_hash, bool* found);
    std::vector<uint8_t> get_haves_bitmap(const std::string& id_or_hash, int* total_pieces, int* completed_pieces, bool* found);

    // 边下边播流媒体辅助：解析文件路径/长度、按字节区间置顶分片优先级与等待分片落盘。
    struct StreamTarget {
        libtorrent::torrent_handle handle;
        std::string info_hash_hex;
        std::string full_path;
        std::int64_t file_size = 0;
        std::int64_t file_offset_in_torrent = 0;
        int file_index = 0;
    };
    bool resolve_stream_target(const std::string& id_or_hash, int file_index, StreamTarget* out);
    bool is_tail_region(const StreamTarget& target, std::int64_t file_pos) const;
    void prewarm_file_metadata(const StreamTarget& target);
    void get_aggregate_rates(std::int64_t* download_bps, std::int64_t* upload_bps) const;
    std::uint64_t register_stream_request(const StreamTarget& target);
    bool is_stream_generation_current(const StreamTarget& target, std::uint64_t gen) const;
    void prioritize_stream_range(
        const StreamTarget& target,
        std::int64_t file_pos,
        std::int64_t bytes_hint,
        bool is_seek = false,
        bool is_metadata_only = false
    );
    bool wait_for_piece(
        const libtorrent::torrent_handle& h,
        libtorrent::piece_index_t piece,
        std::chrono::milliseconds timeout,
        const std::function<bool()>& should_abort = nullptr
    );

    // Tracker 手动重汇报与真实状态返回
    nlohmann::json reannounce_torrent(const std::string& info_hash_hex, const std::vector<std::string>& trackers);
    std::string download_dir() const;
    std::vector<std::string> default_trackers() const;

    // 内置 MCP 调试接口辅助
    bool mcp_enabled() const { return mcp_enabled_.load(); }
    int anti_leech_blocked_count() const;
    EngineConfig current_config() const;
    void set_player_state(const nlohmann::json& state);
    nlohmann::json get_player_state() const;
    void set_app_settings(const nlohmann::json& settings);
    nlohmann::json get_app_settings() const;
    void enqueue_settings_patch(const nlohmann::json& patch);
    nlohmann::json drain_settings_patches();
    bool set_sequential_download(const std::string& id_or_hash, bool enabled);
    bool set_piece_priority_range(const std::string& id_or_hash, int start_piece, int end_piece, int priority);
    nlohmann::json get_torrent_trackers(const std::string& id_or_hash, bool* found);
    nlohmann::json get_piece_summary(const std::string& id_or_hash, int file_index, std::int64_t offset_bytes, bool* found);
    nlohmann::json get_peer_debug_list(const std::string& id_or_hash, bool* found);

    std::shared_ptr<PieceWaitState> wait_state() const { return wait_state_; }

private:
    TorrentEngine() = default;
    ~TorrentEngine();

    libtorrent::torrent_handle find_handle(const std::string& id_or_hash) const;
    std::string hash_hex_of(const libtorrent::torrent_handle& h) const;
    nlohmann::json serialize_details(const libtorrent::torrent_handle& h, int numeric_id) const;
    void alert_loop();
    void load_resume_data();
    void trigger_save_resume_data(bool force_all);
    void save_dht_state() const;
    void apply_ip_filters(const EngineConfig& cfg);
    void rebuild_ip_filter_locked();
    void scan_anti_leech_peers();
    void prewarm_torrent_file(const libtorrent::torrent_handle& h, int file_index);
    struct MoovRange {
        bool faststart = false;
        int start_piece = -1;
        int end_piece = -1;
    };
    bool resolve_meta_tail_pieces(
        const StreamTarget& target,
        int* out_tail_start,
        int* out_tail_end,
        bool* out_exact_moov,
        bool* out_faststart
    );
    void apply_file_middle_priority(const StreamTarget& target, int head_end, int tail_start, int tail_end, libtorrent::download_priority_t prio);
    void notify_piece_finished(const libtorrent::torrent_handle& h);

    mutable std::mutex mu_;
    mutable std::mutex player_state_mu_;
    std::shared_ptr<libtorrent::session> session_;
    std::unique_ptr<class LocalHttpServer> http_server_;
    std::atomic<uint16_t> port_{0};
    std::atomic<bool> running_{false};
    std::atomic<bool> mcp_enabled_{true};
    std::thread alert_thread_;
    std::thread ip_filter_thread_;
    std::shared_ptr<PieceWaitState> wait_state_ = std::make_shared<PieceWaitState>();

    std::string download_dir_;
    std::string session_dir_;
    std::string resume_dir_;
    std::vector<std::string> default_trackers_;
    EngineConfig config_;
    nlohmann::json player_state_ = nlohmann::json::object();
    std::chrono::steady_clock::time_point player_state_updated_{};
    nlohmann::json app_settings_ = nlohmann::json::object();
    std::chrono::steady_clock::time_point app_settings_updated_{};
    nlohmann::json pending_settings_patches_ = nlohmann::json::array();

    // 为稳定兼容 LibtorrentHttpEngine 的整数 ID 或 info_hash 寻址
    std::unordered_map<std::string, int> hash_to_id_;
    std::unordered_map<std::string, int> last_stream_piece_;
    std::unordered_map<std::string, std::uint64_t> stream_generations_;
    std::unordered_map<std::string, MoovRange> cached_moov_ranges_;
    std::unordered_set<std::string> startup_gate_active_;
    std::unordered_set<std::string> anti_leech_blocked_ips_;
    libtorrent::ip_filter user_ip_filter_;
    bool has_user_ip_filter_ = false;
    int next_id_ = 1;
    std::chrono::steady_clock::time_point last_net_sync_{};
    std::chrono::steady_clock::time_point last_resume_save_{};
    std::chrono::steady_clock::time_point last_anti_leech_scan_{};
    std::chrono::steady_clock::time_point last_auto_reannounce_{};
};

} // namespace magplay
