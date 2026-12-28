#pragma once

#include <nlohmann/json.hpp>

namespace magplay {

/// 按需执行轻量公网 IPv6 / 内网 CGNAT IPv4 / RFC 5389 STUN 诊断（无任何遥测上报）。
nlohmann::json diagnose_network();

} // namespace magplay
