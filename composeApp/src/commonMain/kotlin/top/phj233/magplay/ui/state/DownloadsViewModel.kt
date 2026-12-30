package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.vm_delete_files_partial_failed
import top.phj233.magplay.generated.resources.vm_history_deleted
import top.phj233.magplay.generated.resources.vm_history_deleted_no_task
import top.phj233.magplay.generated.resources.vm_history_deleted_with_files
import top.phj233.magplay.generated.resources.vm_reannounce_failed
import top.phj233.magplay.generated.resources.vm_remove_task_failed
import top.phj233.magplay.generated.resources.vm_task_not_found_for_delete
import top.phj233.magplay.generated.resources.vm_task_removed_only_record
import top.phj233.magplay.generated.resources.vm_task_removed_with_files
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.util.SessionPathUtils
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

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
                successWithFiles = getString(Res.string.vm_task_removed_with_files),
                successOnlyRecord = getString(Res.string.vm_task_removed_only_record),
                notFoundMessage = getString(Res.string.vm_task_not_found_for_delete),
            )
            _uiState.update { it.copy(message = message) }
            refreshNow()
        }
    }

    fun deleteByHash(infoHash: String, deleteFiles: Boolean, onDone: (String) -> Unit) {
        viewModelScope.launch {
            if (!deleteFiles) {
                onDone(getString(Res.string.vm_history_deleted))
                return@launch
            }
            val message = removeTaskAndFiles(
                idOrHash = infoHash,
                knownTask = null,
                deleteFiles = true,
                successWithFiles = getString(Res.string.vm_history_deleted_with_files),
                successOnlyRecord = getString(Res.string.vm_history_deleted),
                notFoundMessage = getString(Res.string.vm_history_deleted_no_task),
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
                onFailure = { err -> err.message ?: getString(Res.string.vm_remove_task_failed) },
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
        val relPaths = buildList {
            addAll(snapshot.files.map { it.path })
            if (snapshot.infoHash.isNotBlank()) {
                add(".${snapshot.infoHash.lowercase()}.parts")
            }
        }
        var diskRes = PlatformStorage.deleteTorrentFiles(
            baseDirs = candidateDirs,
            relativePaths = relPaths,
            protectedRootDir = currentDir,
        )
        // libtorrent remove_torrent(delete_files) 在 Android FUSE 上异步删除 8 GB 稀疏文件可能耗时数百毫秒，
        // 仅在首次校验仍剩余文件时退避重试（最多 4 次 × 300ms），避免误报“删除失败”
        var retries = 0
        while (diskRes.isFailure && retries < 4) {
            retries++
            delay(300.milliseconds)
            diskRes = PlatformStorage.deleteTorrentFiles(
                baseDirs = candidateDirs,
                relativePaths = relPaths,
                protectedRootDir = currentDir,
            )
        }
        return when {
            diskRes.isFailure -> diskRes.exceptionOrNull()?.message ?: getString(Res.string.vm_delete_files_partial_failed)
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
                .onFailure { err ->
                    val fallback = getString(Res.string.vm_reannounce_failed)
                    _uiState.update { it.copy(message = err.message ?: fallback) }
                }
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
