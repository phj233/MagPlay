#pragma once

#include <string>
#include <vector>

#include <nlohmann/json.hpp>

namespace magplay {

/// 非破坏性并发探测 UDP（BEP 15）与 HTTP/HTTPS Tracker 可用性及节点数。
nlohmann::json probe_trackers(const std::string& info_hash_hex, const std::vector<std::string>& trackers);

} // namespace magplay
