package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.phj233.magplay.data.HistoryRepository
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.model.TrackerEntry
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

    fun clearAll() = historyRepository.clear()
}

data class DownloadsUiState(
    val tasks: List<DownloadTask> = emptyList(),
    val message: String? = null,
)

class DownloadsViewModel(
    private val engine: TorrentEngine,
    private val sessionController: EngineSessionController,
    private val trackerRepository: TrackerRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                if (engine.streamBaseUrl != null) {
                    engine.listTasks().onSuccess { list ->
                        _uiState.update { it.copy(tasks = list) }
                    }
                }
                delay(1_500)
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            sessionController.ensureReady()
            engine.listTasks()
                .onSuccess { list -> _uiState.update { it.copy(tasks = list) } }
                .onFailure { err -> _uiState.update { it.copy(message = err.message) } }
        }
    }

    fun togglePause(task: DownloadTask) {
        viewModelScope.launch {
            val id = if (task.id >= 0) task.id.toString() else task.infoHash
            val res = if (task.state.name == "PAUSED") engine.resumeTask(id) else engine.pauseTask(id)
            res.onFailure { err -> _uiState.update { it.copy(message = err.message) } }
            refreshNow()
        }
    }

    fun delete(task: DownloadTask, deleteFiles: Boolean) {
        viewModelScope.launch {
            val id = if (task.id >= 0) task.id.toString() else task.infoHash
            engine.deleteTask(id, deleteFiles)
                .onFailure { err -> _uiState.update { it.copy(message = err.message) } }
            refreshNow()
        }
    }

    fun reannounce(task: DownloadTask) {
        viewModelScope.launch {
            engine.reannounce(task.infoHash, trackerRepository.enabledUrls())
                .onSuccess { report -> _uiState.update { it.copy(message = report.message) } }
                .onFailure { err -> _uiState.update { it.copy(message = err.message ?: "汇报失败") } }
        }
    }

    fun fetchTaskDetail(infoHash: String, onLoaded: (DownloadTask) -> Unit) {
        viewModelScope.launch {
            engine.getTask(infoHash)
                .onSuccess(onLoaded)
                .onFailure { err -> _uiState.update { it.copy(message = err.message) } }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val trackers: StateFlow<List<TrackerEntry>> = trackerRepository.trackers

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = settingsRepository.update { it.copy(themeMode = mode) }

    fun setDownloadDir(path: String) = settingsRepository.update { it.copy(downloadDirectory = path.trim()) }

    fun setAutoDetectClipboard(enabled: Boolean) =
        settingsRepository.update { it.copy(autoDetectClipboard = enabled) }

    fun addTrackers(rawInput: String) {
        val added = trackerRepository.addTrackers(rawInput)
        _statusMessage.value = if (added > 0) "已添加 $added 个 Tracker" else "未检测到新的有效 Tracker"
    }

    fun toggleTracker(url: String) = trackerRepository.toggle(url)

    fun removeTracker(url: String) = trackerRepository.remove(url)

    fun resetTrackers() {
        trackerRepository.resetDefaults()
        _statusMessage.value = "已恢复默认 Tracker 列表"
    }

    fun fetchBestTrackers() {
        viewModelScope.launch {
            _statusMessage.value = "正在拉取公共 Tracker 列表..."
            trackerRepository.fetchBestTrackers()
                .onSuccess { count -> _statusMessage.value = "已同步并新增 $count 个 Tracker" }
                .onFailure { err -> _statusMessage.value = "同步失败: ${err.message}" }
        }
    }

    fun consumeMessage() {
        _statusMessage.value = null
    }
}
