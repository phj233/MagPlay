#include "magplay_libtorrent.h"
#include "engine.hpp"
#include "network_diag.hpp"
#include "tracker_ops.hpp"

#include <cstdlib>
#include <cstring>
#include <string>
#include <vector>

#include <nlohmann/json.hpp>

namespace {

char* dup_string(const std::string& s) {
    char* out = static_cast<char*>(std::malloc(s.size() + 1));
    if (!out) return nullptr;
    std::memcpy(out, s.c_str(), s.size() + 1);
    return out;
}

std::string safe_str(const char* p) {
    return p ? std::string(p) : std::string();
}

} // namespace

extern "C" {

char* magplay_engine_start(const char* download_dir, const char* trackers_json, const char* config_json) {
    std::vector<std::string> trackers;
    const auto tj = nlohmann::json::parse(safe_str(trackers_json), nullptr, false);
    if (tj.is_array()) {
        for (const auto& t : tj) {
            if (t.is_string()) trackers.push_back(t.get<std::string>());
        }
    }
    const auto cj = nlohmann::json::parse(safe_str(config_json), nullptr, false);
    const auto cfg = magplay::EngineConfig::from_json(cj);
    uint16_t port = 0;
    const auto [ok, err] = magplay::TorrentEngine::instance().start(safe_str(download_dir), trackers, cfg, &port);
    nlohmann::json resp = {{"ok", ok}, {"port", port}};
    if (!err.empty()) resp["error"] = err;
    return dup_string(resp.dump());
}

void magplay_engine_update_limits(const char* limits_json) {
    const auto j = nlohmann::json::parse(safe_str(limits_json), nullptr, false);
    if (!j.is_object()) return;
    const int down = j.contains("download_bps") && j["download_bps"].is_number_integer() ? j["download_bps"].get<int>() : 0;
    const int up = j.contains("upload_bps") && j["upload_bps"].is_number_integer() ? j["upload_bps"].get<int>() : 0;
    magplay::TorrentEngine::instance().update_limits(down, up);
}

void magplay_engine_stop(void) {
    magplay::TorrentEngine::instance().stop();
}

uint16_t magplay_engine_port(void) {
    return magplay::TorrentEngine::instance().port();
}

char* magplay_probe_trackers(const char* request_json) {
    const auto j = nlohmann::json::parse(safe_str(request_json), nullptr, false);
    const std::string ih = j.is_object() ? j.value("info_hash", "") : "";
    std::vector<std::string> trackers;
    if (j.is_object() && j.contains("trackers") && j["trackers"].is_array()) {
        for (const auto& t : j["trackers"]) {
            if (t.is_string()) trackers.push_back(t.get<std::string>());
        }
    }
    return dup_string(magplay::probe_trackers(ih, trackers).dump());
}

char* magplay_reannounce(const char* request_json) {
    const auto j = nlohmann::json::parse(safe_str(request_json), nullptr, false);
    const std::string ih = j.is_object() ? j.value("info_hash", "") : "";
    std::vector<std::string> trackers;
    if (j.is_object() && j.contains("trackers") && j["trackers"].is_array()) {
        for (const auto& t : j["trackers"]) {
            if (t.is_string()) trackers.push_back(t.get<std::string>());
        }
    }
    return dup_string(magplay::TorrentEngine::instance().reannounce_torrent(ih, trackers).dump());
}

bool magplay_notify_network_changed(void) {
    return magplay::TorrentEngine::instance().notify_network_changed();
}

char* magplay_diagnose_network(void) {
    return dup_string(magplay::diagnose_network().dump());
}

void magplay_free_string(char* ptr) {
    std::free(ptr);
}

} // extern "C"
