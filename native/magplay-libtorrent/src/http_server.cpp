#include "http_server.hpp"
#include "engine.hpp"
#include "mcp/mcp_server.hpp"

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <memory>
#include <string>
#include <vector>

#include <httplib.h>
#include <nlohmann/json.hpp>

namespace magplay {

namespace {

std::string mime_for_path(const std::string& path) {
    const auto dot = path.find_last_of('.');
    if (dot == std::string::npos) return "application/octet-stream";
    std::string ext = path.substr(dot + 1);
    std::transform(ext.begin(), ext.end(), ext.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    if (ext == "mp4" || ext == "m4v") return "video/mp4";
    if (ext == "mkv") return "video/x-matroska";
    if (ext == "webm") return "video/webm";
    if (ext == "mov") return "video/quicktime";
    if (ext == "avi") return "video/x-msvideo";
    if (ext == "ts" || ext == "m2ts") return "video/mp2t";
    return "application/octet-stream";
}

void write_json(httplib::Response& res, int status, const nlohmann::json& j) {
    res.status = status;
    res.set_content(j.dump(), "application/json; charset=utf-8");
}

} // namespace

LocalHttpServer::LocalHttpServer(TorrentEngine& engine) : engine_(engine) {}

LocalHttpServer::~LocalHttpServer() {
    stop();
}

bool LocalHttpServer::start(uint16_t* out_port, std::string* err_out) {
    server_ = std::make_unique<httplib::Server>();
    // 默认 8 线程易被 ExoPlayer 长流与缩略图并发 Range 占满，调大线程池避免 /mcp 与状态轮询饥饿
    server_->new_task_queue = [] { return new httplib::ThreadPool(24); };
    server_->set_keep_alive_timeout(5);
    register_routes();
    mcp_server_ = std::make_unique<mcp::McpServer>(engine_);
    mcp_server_->mount(*server_);

    const int bound = server_->bind_to_any_port("127.0.0.1");
    if (bound <= 0) {
        if (err_out) *err_out = "Failed to bind loopback HTTP port";
        server_.reset();
        return false;
    }
    port_ = static_cast<uint16_t>(bound);
    if (out_port) *out_port = port_;

    thread_ = std::thread([this]() {
        server_->listen_after_bind();
    });
    return true;
}

void LocalHttpServer::stop() {
    if (server_) {
        server_->stop();
    }
    if (thread_.joinable()) {
        thread_.join();
    }
    server_.reset();
    port_ = 0;
}

void LocalHttpServer::register_routes() {
    server_->Get("/torrents", [this](const httplib::Request&, httplib::Response& res) {
        write_json(res, 200, engine_.list_torrents());
    });

    server_->Post("/torrents", [this](const httplib::Request& req, httplib::Response& res) {
        nlohmann::json body = nlohmann::json::object();
        const std::string ct = req.get_header_value("Content-Type");
        if (ct.find("application/json") != std::string::npos && !req.body.empty()) {
            body = nlohmann::json::parse(req.body, nullptr, false);
            if (!body.is_object()) body = nlohmann::json::object();
        } else if (!req.body.empty()) {
            body["uri"] = req.body;
        }
        if (req.has_param("list_only")) {
            body["list_only"] = req.get_param_value("list_only") == "true";
        }
        if (req.has_param("only_files")) {
            nlohmann::json arr = nlohmann::json::array();
            const std::string spec = req.get_param_value("only_files");
            std::size_t pos = 0;
            while (pos < spec.size()) {
                const auto comma = spec.find(',', pos);
                const auto token = spec.substr(pos, comma == std::string::npos ? std::string::npos : comma - pos);
                if (!token.empty()) arr.push_back(std::stoi(token));
                if (comma == std::string::npos) break;
                pos = comma + 1;
            }
            body["only_files"] = std::move(arr);
        }
        if (req.has_param("initial_peers")) {
            nlohmann::json arr = nlohmann::json::array();
            const std::string spec = req.get_param_value("initial_peers");
            std::size_t pos = 0;
            while (pos < spec.size()) {
                const auto comma = spec.find(',', pos);
                const auto token = spec.substr(pos, comma == std::string::npos ? std::string::npos : comma - pos);
                if (!token.empty()) arr.push_back(token);
                if (comma == std::string::npos) break;
                pos = comma + 1;
            }
            body["initial_peers"] = std::move(arr);
        }
        if (req.has_param("overwrite")) {
            body["overwrite"] = req.get_param_value("overwrite") == "true";
        }
        if (req.has_param("is_url")) {
            body["is_url"] = req.get_param_value("is_url") == "true";
        }
        std::string err;
        const auto result = engine_.add_torrent(body, &err);
        if (!err.empty()) {
            write_json(res, 400, {{"error", err}});
            return;
        }
        write_json(res, 200, result);
    });

    server_->Get(R"(/torrents/([^/]+))", [this](const httplib::Request& req, httplib::Response& res) {
        bool found = false;
        const auto details = engine_.get_torrent_details(req.matches[1].str(), &found);
        if (!found) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, details);
    });

    server_->Post(R"(/torrents/([^/]+)/pause)", [this](const httplib::Request& req, httplib::Response& res) {
        if (!engine_.pause_torrent(req.matches[1].str())) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, {{"ok", true}});
    });

    server_->Post(R"(/torrents/([^/]+)/start)", [this](const httplib::Request& req, httplib::Response& res) {
        if (!engine_.resume_torrent(req.matches[1].str())) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, {{"ok", true}});
    });

    server_->Post(R"(/torrents/([^/]+)/delete)", [this](const httplib::Request& req, httplib::Response& res) {
        if (!engine_.delete_torrent(req.matches[1].str(), true)) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, {{"ok", true}});
    });

    server_->Post(R"(/torrents/([^/]+)/forget)", [this](const httplib::Request& req, httplib::Response& res) {
        if (!engine_.delete_torrent(req.matches[1].str(), false)) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, {{"ok", true}});
    });

    server_->Post(R"(/torrents/([^/]+)/update_only_files)", [this](const httplib::Request& req, httplib::Response& res) {
        std::vector<int> only;
        const auto body = nlohmann::json::parse(req.body, nullptr, false);
        if (body.is_object() && body.contains("only_files") && body["only_files"].is_array()) {
            for (const auto& x : body["only_files"]) {
                if (x.is_number_integer()) only.push_back(x.get<int>());
            }
        }
        if (!engine_.update_only_files(req.matches[1].str(), only)) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, {{"ok", true}});
    });

    server_->Get(R"(/torrents/([^/]+)/stats/v1)", [this](const httplib::Request& req, httplib::Response& res) {
        bool found = false;
        const auto stats = engine_.get_stats_v1(req.matches[1].str(), &found);
        if (!found) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, stats);
    });

    server_->Get(R"(/torrents/([^/]+)/peer_stats)", [this](const httplib::Request& req, httplib::Response& res) {
        bool found = false;
        const auto peers = engine_.get_peer_stats(req.matches[1].str(), &found);
        if (!found) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        write_json(res, 200, peers);
    });

    server_->Get(R"(/torrents/([^/]+)/haves)", [this](const httplib::Request& req, httplib::Response& res) {
        bool found = false;
        int total = 0;
        int completed = 0;
        const auto bitmap = engine_.get_haves_bitmap(req.matches[1].str(), &total, &completed, &found);
        if (!found) {
            write_json(res, 404, {{"error", "torrent not found"}});
            return;
        }
        res.status = 200;
        res.set_header("X-Bitfield-Len", std::to_string(total));
        res.set_header("X-Total-Pieces", std::to_string(total));
        res.set_header("X-Completed-Pieces", std::to_string(completed));
        res.set_content(std::string(reinterpret_cast<const char*>(bitmap.data()), bitmap.size()), "application/octet-stream");
    });

    // 核心边下边播 HTTP/1.1 Range（206 Partial Content）流媒体端点：
    // 直接把完整 file_size 交给 cpp-httplib 的 content_provider，由框架统一解析 Range、
    // 校验 416、生成 Content-Range 并以绝对文件偏移 offset 回调，避免二次切片导致 416 或 2*start 偏移错乱
    server_->Get(R"(/torrents/([^/]+)/stream/(\d+))", [this](const httplib::Request& req, httplib::Response& res) {
        const std::string id_or_hash = req.matches[1].str();
        const int file_index = std::stoi(req.matches[2].str());
        TorrentEngine::StreamTarget target;
        if (!engine_.resolve_stream_target(id_or_hash, file_index, &target) || target.file_size <= 0) {
            write_json(res, 404, {{"error", "stream target not found"}});
            return;
        }

        res.set_header("Accept-Ranges", "bytes");
        const bool is_preview = req.has_param("purpose") && req.get_param_value("purpose") == "preview";
        const std::int64_t start_pos = (!req.ranges.empty() && req.ranges[0].first >= 0 && req.ranges[0].first < target.file_size)
            ? static_cast<std::int64_t>(req.ranges[0].first)
            : 0;
        if (is_preview) {
            // 预览探测分片未就绪时在响应头发出前返回 503，避免发出 206 后中断空 body
            auto ti = target.handle.torrent_file();
            if (!ti || ti->piece_length() <= 0) {
                write_json(res, 503, {{"error", "metadata not ready"}});
                return;
            }
            const auto start_piece = libtorrent::piece_index_t(
                static_cast<int>((target.file_offset_in_torrent + start_pos) / ti->piece_length())
            );
            if (!engine_.wait_for_piece(target.handle, start_piece, std::chrono::milliseconds(300))) {
                res.set_header("Retry-After", "1");
                write_json(res, 503, {{"error", "piece not ready"}});
                return;
            }
        }
        const bool is_tail_probe = engine_.is_tail_region(target, start_pos);
        std::uint64_t stream_gen = 0;
        if (!is_preview) {
            if (!is_tail_probe) {
                stream_gen = engine_.register_stream_request(target);
            }
            engine_.prioritize_stream_range(target, start_pos, 0, /*is_seek=*/true, /*is_metadata_only=*/is_tail_probe);
        }

        const std::string mime = mime_for_path(target.full_path);
        const auto file_size = static_cast<std::size_t>(target.file_size);
        auto reader_target = std::move(target);
        auto last_piece = std::make_shared<std::atomic<int>>(-1);
        auto cached_ifs = std::make_shared<std::ifstream>();
        res.set_content_provider(
            file_size,
            mime.c_str(),
            [this, reader_target, last_piece, cached_ifs, is_preview, is_tail_probe, stream_gen](
                std::size_t offset,
                std::size_t length,
                httplib::DataSink& sink
            ) -> bool {
                const auto should_abort = [this, &sink, &reader_target, is_preview, is_tail_probe, stream_gen]() -> bool {
                    if (!sink.is_writable()) return true;
                    if (!is_preview && !is_tail_probe && !engine_.is_stream_generation_current(reader_target, stream_gen)) {
                        return true;
                    }
                    return false;
                };
                if (should_abort()) return false;

                const std::int64_t cur_pos = static_cast<std::int64_t>(offset);
                auto ti = reader_target.handle.torrent_file();
                if (!ti) return false;
                const std::int64_t pl = ti->piece_length();
                if (pl <= 0) return false;
                const std::int64_t abs_pos = reader_target.file_offset_in_torrent + cur_pos;
                const int piece_idx = static_cast<int>(abs_pos / pl);
                const auto piece = libtorrent::piece_index_t(piece_idx);

                // 按单分片边界切分回传：cpp-httplib 会按已写入字节数循环回调本函数，
                // 避免在超长 Range(bytes=0-) 下只等首片就直读未下载的稀疏文件区域
                const std::int64_t piece_end_abs = static_cast<std::int64_t>(piece_idx + 1) * pl;
                const std::size_t to_piece_end = static_cast<std::size_t>(std::max<std::int64_t>(1, piece_end_abs - abs_pos));
                const std::size_t batch_len = std::min(length, to_piece_end);

                if (last_piece->exchange(piece_idx) != piece_idx) {
                    if (!is_preview) {
                        engine_.prioritize_stream_range(
                            reader_target,
                            cur_pos,
                            static_cast<std::int64_t>(batch_len),
                            /*is_seek=*/false,
                            /*is_metadata_only=*/is_tail_probe
                        );
                    }
                    const auto wait_timeout = is_preview
                        ? std::chrono::milliseconds(300)
                        : std::chrono::milliseconds(90000);
                    if (!engine_.wait_for_piece(reader_target.handle, piece, wait_timeout, should_abort)) {
                        return false;
                    }
                } else if (!reader_target.handle.have_piece(piece)) {
                    const auto wait_timeout = is_preview
                        ? std::chrono::milliseconds(300)
                        : std::chrono::milliseconds(90000);
                    if (!engine_.wait_for_piece(reader_target.handle, piece, wait_timeout, should_abort)) {
                        return false;
                    }
                }

                if (!cached_ifs->is_open()) {
                    cached_ifs->open(std::filesystem::u8path(reader_target.full_path), std::ios::binary);
                    if (!cached_ifs->is_open()) return false;
                }
                cached_ifs->clear();
                cached_ifs->seekg(cur_pos, std::ios::beg);
                constexpr std::size_t kChunk = 64 * 1024;
                std::vector<char> buf(std::min(batch_len, kChunk));
                std::size_t remaining = batch_len;
                while (remaining > 0) {
                    if (should_abort()) return false;
                    const std::size_t want = std::min(remaining, buf.size());
                    cached_ifs->read(buf.data(), static_cast<std::streamsize>(want));
                    const std::streamsize got = cached_ifs->gcount();
                    if (got <= 0) return false;
                    if (!sink.write(buf.data(), static_cast<std::size_t>(got))) {
                        return false;
                    }
                    remaining -= static_cast<std::size_t>(got);
                }
                return true;
            }
        );
    });
}

} // namespace magplay
