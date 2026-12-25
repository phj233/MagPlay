package top.phj233.magplay.util

object TrackerNormalizer {
    private val supportedSchemes = arrayOf("udp://", "http://", "https://")

    fun isValidTracker(url: String): Boolean {
        val trimmed = url.trim()
        return supportedSchemes.any { trimmed.startsWith(it, ignoreCase = true) }
    }

    fun normalize(raw: Iterable<String>): List<String> {
        val seen = LinkedHashSet<String>()
        for (item in raw) {
            val trimmed = item.trim()
            if (isValidTracker(trimmed)) {
                seen += trimmed
            }
        }
        return seen.toList()
    }

    fun parseLines(text: String): List<String> = normalize(text.lineSequence().asIterable())
}
