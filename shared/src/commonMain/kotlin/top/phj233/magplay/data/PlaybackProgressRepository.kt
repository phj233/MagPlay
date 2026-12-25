package top.phj233.magplay.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PlaybackProgressEntry(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtEpochMs: Long,
)

/**
 * 播放进度记忆仓库，按 (infoHash, fileIndex) 持久化上次观看位置。
 */
class PlaybackProgressRepository(private val json: Json) {
    private val fileName = "playback_progress.json"
    private var cache: MutableMap<String, PlaybackProgressEntry> = load().toMutableMap()

    /**
     * 读取可续播位置：不足 5 秒或距片尾不足 15 秒时视为从头播放，返回 0。
     */
    fun getResumePosition(infoHash: String, fileIndex: Int): Long {
        val entry = cache[keyOf(infoHash, fileIndex)] ?: return 0L
        if (entry.positionMs < MIN_RESUME_MS) return 0L
        if (entry.durationMs > 0L && entry.positionMs >= entry.durationMs - END_THRESHOLD_MS) return 0L
        return entry.positionMs
    }

    /**
     * 保存播放进度；接近片尾时自动清除记录，避免下次重看直接跳到结束。
     */
    fun save(infoHash: String, fileIndex: Int, positionMs: Long, durationMs: Long) {
        val key = keyOf(infoHash, fileIndex)
        if (positionMs < MIN_RESUME_MS) return
        if (durationMs > 0L && positionMs >= durationMs - COMPLETE_THRESHOLD_MS) {
            if (cache.remove(key) != null) persist()
            return
        }
        cache[key] = PlaybackProgressEntry(
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAtEpochMs = PlatformStorage.currentEpochMs(),
        )
        // 仅保留最近 200 条记录，避免文件无限膨胀
        if (cache.size > MAX_ENTRIES) {
            val oldest = cache.entries.sortedBy { it.value.updatedAtEpochMs }.take(cache.size - MAX_ENTRIES)
            oldest.forEach { cache.remove(it.key) }
        }
        persist()
    }

    private fun keyOf(infoHash: String, fileIndex: Int): String = "${infoHash.lowercase()}:$fileIndex"

    private fun load(): Map<String, PlaybackProgressEntry> {
        val text = PlatformStorage.readText(fileName) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, PlaybackProgressEntry>>(text) }
            .getOrDefault(emptyMap())
    }

    private fun persist() {
        PlatformStorage.writeText(fileName, json.encodeToString(cache))
    }

    companion object {
        private const val MIN_RESUME_MS = 5_000L
        private const val END_THRESHOLD_MS = 15_000L
        private const val COMPLETE_THRESHOLD_MS = 5_000L
        private const val MAX_ENTRIES = 200
    }
}
