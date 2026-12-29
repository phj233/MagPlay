package top.phj233.magplay.util

import top.phj233.magplay.i18n.I18n

data class ParsedMagnetUri(
    val raw: String,
    val infoHash: String,
    val displayName: String?,
    val trackers: List<String>,
)

object MagnetUriParser {
    private const val MAGNET_PREFIX = "magnet:?"
    private const val BTIH_PREFIX = "urn:btih:"
    private const val BTMH_PREFIX = "urn:btmh:"

    fun isMagnetLink(input: String): Boolean =
        input.trim().startsWith(MAGNET_PREFIX, ignoreCase = true)

    /**
     * 从可能包含标题、换行等文字的分享文本中提取首个 magnet: 链接。
     */
    fun extractFirstMagnetLink(input: String?): String? {
        if (input.isNullOrBlank()) return null
        val start = input.indexOf(MAGNET_PREFIX, ignoreCase = true)
        if (start < 0) return null
        val end = input.indexOfAny(charArrayOf(' ', '\t', '\n', '\r', '"', '\'', '<', '>'), startIndex = start)
        return (if (end >= 0) input.substring(start, end) else input.substring(start))
            .trim()
            .takeIf { it.length > MAGNET_PREFIX.length }
    }

    fun parse(input: String): Result<ParsedMagnetUri> {
        val raw = input.trim()
        if (!isMagnetLink(raw)) {
            return Result.failure(IllegalArgumentException(I18n.strings.errInvalidMagnetUri))
        }

        val query = raw.substring(MAGNET_PREFIX.length)
        var infoHash: String? = null
        var displayName: String? = null
        val trackers = mutableListOf<String>()

        for (pair in query.split('&')) {
            val sep = pair.indexOf('=')
            if (sep <= 0) continue
            val key = pair.substring(0, sep).lowercase()
            val value = decodeComponent(pair.substring(sep + 1))
            when (key) {
                "xt" -> {
                    when {
                        value.startsWith(BTIH_PREFIX, ignoreCase = true) -> {
                            infoHash = value.substring(BTIH_PREFIX.length).lowercase()
                        }
                        value.startsWith(BTMH_PREFIX, ignoreCase = true) && infoHash == null -> {
                            infoHash = value.substring(BTMH_PREFIX.length).lowercase()
                        }
                    }
                }
                "dn" -> if (value.isNotBlank()) displayName = value
                "tr" -> if (value.isNotBlank()) trackers += value
            }
        }

        val resolvedHash = infoHash?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalArgumentException(I18n.strings.errMissingInfoHash))

        return Result.success(
            ParsedMagnetUri(
                raw = raw,
                infoHash = resolvedHash,
                displayName = displayName,
                trackers = TrackerNormalizer.normalize(trackers),
            )
        )
    }

    fun mergeTrackers(magnetLink: String, extraTrackers: List<String>): String {
        val parsed = parse(magnetLink).getOrNull() ?: return magnetLink.trim()
        val merged = TrackerNormalizer.normalize(parsed.trackers + extraTrackers)
        val base = buildString {
            append(MAGNET_PREFIX)
            append("xt=urn:btih:")
            append(parsed.infoHash)
            parsed.displayName?.let {
                append("&dn=")
                append(encodeComponent(it))
            }
        }
        return if (merged.isEmpty()) {
            base
        } else {
            base + merged.joinToString(separator = "") { "&tr=${encodeComponent(it)}" }
        }
    }

    fun decodeComponent(input: String): String {
        val bytes = ArrayList<Byte>(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '%' && i + 2 < input.length -> {
                    val value = input.substring(i + 1, i + 3).toIntOrNull(16)
                    if (value != null) {
                        bytes += value.toByte()
                        i += 3
                    } else {
                        bytes += ch.code.toByte()
                        i++
                    }
                }
                ch == '+' -> {
                    bytes += ' '.code.toByte()
                    i++
                }
                ch.code < 0x80 -> {
                    bytes += ch.code.toByte()
                    i++
                }
                else -> {
                    bytes.addAll(ch.toString().encodeToByteArray().toList())
                    i++
                }
            }
        }
        return bytes.toByteArray().decodeToString()
    }

    fun encodeComponent(input: String): String {
        val out = StringBuilder(input.length * 2)
        val hex = "0123456789ABCDEF"
        for (byte in input.encodeToByteArray()) {
            val c = byte.toInt() and 0xFF
            val isUnreserved = c in 'a'.code..'z'.code ||
                c in 'A'.code..'Z'.code ||
                c in '0'.code..'9'.code ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code
            if (isUnreserved) {
                out.append(c.toChar())
            } else {
                out.append('%')
                out.append(hex[c ushr 4])
                out.append(hex[c and 0x0F])
            }
        }
        return out.toString()
    }
}
