package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.DownloadTask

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
                delay(1.5.seconds)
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

    fun deleteByHash(infoHash: String, deleteFiles: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            if (!deleteFiles) {
                onDone("已删除历史记录")
                return@launch
            }
            if (engine.streamBaseUrl == null) {
                sessionController.ensureReady()
            }
            engine.deleteTask(infoHash, deleteFiles = true)
                .onSuccess {
                    onDone("已删除记录并清理本地文件")
                    refreshNow()
                }
                .onFailure {
                    onDone("已删除记录（引擎中暂无对应下载任务）")
                }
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
