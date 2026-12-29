package top.phj233.magplay.data

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.DefaultTrackers
import top.phj233.magplay.model.TrackerAnnounceStatus
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.model.TrackerStatus
import top.phj233.magplay.util.TrackerNormalizer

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

    /**
     * 写回各 Tracker 最近一次汇报的工作状态与返回节点数。
     */
    fun recordAnnounceResults(details: List<TrackerAnnounceStatus>) {
        if (details.isEmpty()) return
        val statusByUrl = details.associateBy { it.url.trim().lowercase() }
        var changed = false
        val updated = _trackers.value.map { entry ->
            val result = statusByUrl[entry.url.trim().lowercase()] ?: return@map entry
            changed = true
            entry.copy(
                status = if (result.ok) TrackerStatus.WORKING else TrackerStatus.FAILED,
                lastPeers = if (result.ok) result.peers else 0,
                lastError = if (result.ok) null else result.error?.takeIf { it.isNotBlank() },
            )
        }
        if (changed) {
            persist(updated)
        }
    }

    fun resetDefaults() {
        persist(DefaultTrackers.builtIn.map { TrackerEntry(url = it, enabled = true, isBuiltIn = true) })
    }

    suspend fun fetchBestTrackers(): Result<Int> = importFromUrl(DefaultTrackers.BEST_TRACKERS_URL)

    suspend fun importFromUrl(url: String): Result<Int> = runCatching {
        val target = url.trim()
        require(target.startsWith("http://", ignoreCase = true) || target.startsWith("https://", ignoreCase = true)) {
            I18n.strings.errInvalidTrackerUrl
        }
        val text = httpClient.get(target).bodyAsText()
        addTrackers(text)
    }

    fun exportText(): String = _trackers.value.joinToString("\n") { it.url }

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
