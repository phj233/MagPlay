package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import top.phj233.magplay.data.HistoryRepository
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.util.MagnetUriParser

class HistoryViewModel(
    private val historyRepository: HistoryRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val filteredHistory: StateFlow<List<MagnetHistory>> = combine(
        historyRepository.items,
        _query,
    ) { items, q ->
        val keyword = q.trim().lowercase()
        if (keyword.isEmpty()) {
            items
        } else {
            items.filter {
                it.title.lowercase().contains(keyword) ||
                    it.note.lowercase().contains(keyword) ||
                    it.infoHash.lowercase().contains(keyword)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateQuery(value: String) {
        _query.value = value
    }

    fun addManual(title: String, magnetLink: String, note: String): Result<Unit> {
        val parsed = MagnetUriParser.parse(magnetLink).getOrElse { return Result.failure(it) }
        historyRepository.create(
            title = title.ifBlank { parsed.displayName ?: parsed.infoHash },
            magnetLink = parsed.raw,
            infoHash = parsed.infoHash,
            note = note,
        )
        return Result.success(Unit)
    }

    fun updateEntry(entry: MagnetHistory, newTitle: String, newNote: String) {
        historyRepository.update(
            entry.copy(
                title = newTitle.ifBlank { entry.title },
                note = newNote.trim(),
            ),
        )
    }

    fun deleteEntry(id: Long) = historyRepository.delete(id)
}
