package top.phj233.magplay.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import top.phj233.magplay.model.MagnetHistory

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
                ),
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
