package top.phj233.magplay.util

/**
 * 跨平台 IP 解析与 ISO 3166-1 国家/地区旗帜转换工具（不依赖 JVM/平台 API）。
 */
object IpGeoUtils {
    /**
     * 从 `"ip:port"` 或 `"[ipv6]:port"` 提取纯 IP 地址。
     */
    fun extractHostIp(address: String): String {
        val raw = address.trim()
        if (raw.startsWith('[')) {
            val close = raw.indexOf(']')
            if (close > 1) return raw.substring(1, close)
        }
        val firstColon = raw.indexOf(':')
        val lastColon = raw.lastIndexOf(':')
        // 仅当只有一个冒号时视为 IPv4:port，多个冒号则为裸 IPv6
        return if (firstColon > 0 && firstColon == lastColon) {
            raw.substring(0, lastColon)
        } else {
            raw
        }
    }

    /**
     * 判断是否为回环、私有局域网或链路本地地址，避免无效 GeoIP 请求。
     */
    fun isLocalOrPrivateIp(ip: String): Boolean {
        val lower = ip.lowercase()
        if (lower == "::1" || lower.startsWith("fe80:") || lower.startsWith("fc") || lower.startsWith("fd")) {
            return true
        }
        val parts = lower.split('.')
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        return a == 127 ||
            a == 10 ||
            a == 0 ||
            (a == 192 && b == 168) ||
            (a == 172 && b in 16..31) ||
            (a == 169 && b == 254)
    }

    /**
     * 将两位 ISO 国家/地区代码转换为 Unicode Emoji 旗帜（"CN" -> "🇨🇳"，"LAN" -> "🏠"）。
     */
    fun countryCodeToFlag(code: String): String {
        val upper = code.uppercase()
        if (upper == "LAN") return "\uD83C\uDFE0"
        if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return ""
        return buildString(4) {
            for (ch in upper) {
                val offset = (0x1F1E6 + (ch - 'A')) - 0x10000
                append((0xD800 + (offset ushr 10)).toChar())
                append((0xDC00 + (offset and 0x3FF)).toChar())
            }
        }
    }
}
