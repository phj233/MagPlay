package top.phj233.magplay.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.DefaultTrackers
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.util.TrackerNormalizer

/**
 * 解析历史记录仓库，提供完整 CRUD 能力并通过 StateFlow 向界面推送变更。
 */
class HistoryRepository(private val json: Json) {
    private val fileName = "magnet_history.json"
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<MagnetHistory>> = _items.asStateFlow()

    fun create(
        title: String,
        magnetLink: String,
        infoHash: String,
        totalSize: Long = 0L,
        fileCount: Int = 0,
        note: String = "",
    ): MagnetHistory {
        val now = PlatformStorage.currentEpochMs()
        val existing = _items.value.firstOrNull { it.infoHash.equals(infoHash, ignoreCase = true) }
        if (existing != null) {
            return update(
                existing.copy(
                    title = title.ifBlank { existing.title },
                    magnetLink = magnetLink,
                    totalSize = if (totalSize > 0L) totalSize else existing.totalSize,
                    fileCount = if (fileCount > 0) fileCount else existing.fileCount,
                    note = note.ifBlank { existing.note },
                    updatedAtEpochMs = now,
                )
            )
        }
        val nextId = (_items.value.maxOfOrNull { it.id } ?: 0L) + 1L
        val created = MagnetHistory(
            id = nextId,
            title = title.ifBlank { infoHash },
            magnetLink = magnetLink,
            infoHash = infoHash.lowercase(),
            totalSize = totalSize,
            fileCount = fileCount,
            note = note,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        persist(listOf(created) + _items.value)
        return created
    }

    fun update(updated: MagnetHistory): MagnetHistory {
        val stamped = updated.copy(updatedAtEpochMs = PlatformStorage.currentEpochMs())
        val next = _items.value
            .map { if (it.id == stamped.id) stamped else it }
            .sortedByDescending { it.updatedAtEpochMs }
        persist(next)
        return stamped
    }

    fun delete(id: Long) {
        persist(_items.value.filterNot { it.id == id })
    }

    fun clear() {
        persist(emptyList())
    }

    private fun load(): List<MagnetHistory> {
        val text = PlatformStorage.readText(fileName) ?: return emptyList()
        return runCatching { json.decodeFromString<List<MagnetHistory>>(text) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.updatedAtEpochMs }
    }

    private fun persist(list: List<MagnetHistory>) {
        _items.value = list
        PlatformStorage.writeText(fileName, json.encodeToString(list))
    }
}

/**
 * Tracker 列表仓库，支持自定义增删改启停与拉取公共 best.txt。
 */
class TrackerRepository(
    private val httpClient: HttpClient,
    private val json: Json,
) {
    private val fileName = "trackers.json"
    private val _trackers = MutableStateFlow(load())
    val trackers: StateFlow<List<TrackerEntry>> = _trackers.asStateFlow()

    fun enabledUrls(): List<String> = _trackers.value.filter { it.enabled }.map { it.url }

    fun addTrackers(rawInput: String): Int {
        val urls = TrackerNormalizer.parseLines(rawInput)
        if (urls.isEmpty()) return 0
        val existing = _trackers.value.map { it.url }.toSet()
        val additions = urls.filterNot { it in existing }.map { TrackerEntry(url = it, enabled = true) }
        if (additions.isNotEmpty()) {
            persist(_trackers.value + additions)
        }
        return additions.size
    }

    fun toggle(url: String) {
        persist(_trackers.value.map { if (it.url == url) it.copy(enabled = !it.enabled) else it })
    }

    fun remove(url: String) {
        persist(_trackers.value.filterNot { it.url == url })
    }

    fun resetDefaults() {
        persist(DefaultTrackers.builtIn.map { TrackerEntry(url = it, enabled = true, isBuiltIn = true) })
    }

    suspend fun fetchBestTrackers(): Result<Int> = runCatching {
        val text = httpClient.get(DefaultTrackers.BEST_TRACKERS_URL).bodyAsText()
        addTrackers(text)
    }

    private fun load(): List<TrackerEntry> {
        val text = PlatformStorage.readText(fileName)
        if (text.isNullOrBlank()) {
            return DefaultTrackers.builtIn.map { TrackerEntry(url = it, enabled = true, isBuiltIn = true) }
        }
        return runCatching { json.decodeFromString<List<TrackerEntry>>(text) }
            .getOrDefault(DefaultTrackers.builtIn.map { TrackerEntry(url = it, enabled = true, isBuiltIn = true) })
    }

    private fun persist(list: List<TrackerEntry>) {
        _trackers.value = list
        PlatformStorage.writeText(fileName, json.encodeToString(list))
    }
}

/**
 * 应用设置仓库，持久化下载目录、主题模式与剪贴板自动检测开关。
 */
class SettingsRepository(private val json: Json) {
    private val fileName = "settings.json"
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        PlatformStorage.writeText(fileName, json.encodeToString(next))
    }

    fun resolvedDownloadDir(): String =
        _settings.value.downloadDirectory.ifBlank { PlatformStorage.defaultDownloadDir() }

    private fun load(): AppSettings {
        val text = PlatformStorage.readText(fileName) ?: return AppSettings(
            downloadDirectory = PlatformStorage.defaultDownloadDir(),
        )
        return runCatching { json.decodeFromString<AppSettings>(text) }
            .getOrDefault(AppSettings(downloadDirectory = PlatformStorage.defaultDownloadDir()))
    }
}
