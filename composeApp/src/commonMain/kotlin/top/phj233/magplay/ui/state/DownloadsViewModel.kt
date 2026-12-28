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
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.util.SessionPathUtils

data class DownloadsUiState(
    val tasks: List<DownloadTask> = emptyList(),
    val message: String? = null,
)

class DownloadsViewModel(
    private val engine: TorrentEngine,
    private val sessionController: EngineSessionController,
    private val settingsRepository: SettingsRepository,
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
            val message = removeTaskAndFiles(
                idOrHash = task.infoHash.ifBlank { task.id.toString() },
                knownTask = task,
                deleteFiles = deleteFiles,
                successWithFiles = "已移除任务并清理本地文件",
                successOnlyRecord = "已仅从队列移除任务",
                notFoundMessage = "任务已不在队列中，未能定位文件",
            )
            _uiState.update { it.copy(message = message) }
            refreshNow()
        }
    }

    fun deleteByHash(infoHash: String, deleteFiles: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            if (!deleteFiles) {
                onDone("已删除历史记录")
                return@launch
            }
            val message = removeTaskAndFiles(
                idOrHash = infoHash,
                knownTask = null,
                deleteFiles = true,
                successWithFiles = "已删除记录并清理本地文件",
                successOnlyRecord = "已删除历史记录",
                notFoundMessage = "已删除记录（引擎中暂无对应下载任务）",
            )
            onDone(message)
            refreshNow()
        }
    }

    private suspend fun removeTaskAndFiles(
        idOrHash: String,
        knownTask: DownloadTask?,
        deleteFiles: Boolean,
        successWithFiles: String,
        successOnlyRecord: String,
        notFoundMessage: String,
    ): String {
        if (engine.streamBaseUrl == null) {
            sessionController.ensureReady()
        }
        if (!deleteFiles) {
            return engine.deleteTask(idOrHash, deleteFiles = false).fold(
                onSuccess = { successOnlyRecord },
                onFailure = { err -> err.message ?: "移除任务失败" },
            )
        }
        // 删除前先抓取任务目录与文件清单，避免 libtorrent 静默忽略删文件错误或迁移后路径失配
        val snapshot = engine.getTask(idOrHash).getOrNull() ?: knownTask
        val engineRes = engine.deleteTask(idOrHash, deleteFiles = true)
        if (snapshot == null) {
            return if (engineRes.isSuccess) successWithFiles else notFoundMessage
        }
        val currentDir = settingsRepository.resolvedDownloadDir()
        val candidateDirs = SessionPathUtils.candidateTaskBaseDirs(snapshot.outputFolder, currentDir)
        val diskRes = PlatformStorage.deleteTorrentFiles(
            baseDirs = candidateDirs,
            relativePaths = snapshot.files.map { it.path },
            protectedRootDir = currentDir,
        )
        return when {
            diskRes.isFailure -> diskRes.exceptionOrNull()?.message ?: "部分本地文件未能删除"
            engineRes.isFailure && (diskRes.getOrDefault(0) > 0) -> successWithFiles
            engineRes.isFailure -> notFoundMessage
            else -> successWithFiles
        }
    }

    fun reannounce(task: DownloadTask) {
        viewModelScope.launch {
            engine.reannounce(task.infoHash, trackerRepository.enabledUrls())
                .onSuccess { report ->
                    trackerRepository.recordAnnounceResults(report.details)
                    _uiState.update { it.copy(message = report.message) }
                }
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
