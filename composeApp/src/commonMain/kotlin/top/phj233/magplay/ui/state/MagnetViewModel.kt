package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import top.phj233.magplay.data.HistoryRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.model.ReannounceReport

data class ActiveStreamState(
    val infoHash: String,
    val title: String,
    val fileIndex: Int,
    val fileName: String,
    val streamUrl: String,
    val task: DownloadTask? = null,
    val siblingVideos: List<top.phj233.magplay.model.TorrentFileInfo> = emptyList(),
)

data class MagnetUiState(
    val isParsing: Boolean = false,
    val parsedInfo: MagnetInfo? = null,
    val error: String? = null,
    val reannounceReport: ReannounceReport? = null,
    val isReannouncing: Boolean = false,
    val activeStream: ActiveStreamState? = null,
    val managedHashes: Set<String> = emptySet(),
    val toastMessage: String? = null,
)

class MagnetViewModel(
    private val engine: TorrentEngine,
    private val sessionController: EngineSessionController,
    private val historyRepository: HistoryRepository,
    private val trackerRepository: TrackerRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MagnetUiState())
    val uiState: StateFlow<MagnetUiState> = _uiState.asStateFlow()

    fun parse(magnetLink: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, error = null, reannounceReport = null) }
            sessionController.ensureReady().onFailure { err ->
                _uiState.update { it.copy(isParsing = false, error = err.message ?: "引擎启动失败") }
                return@launch
            }

            engine.parseMagnet(magnetLink, trackerRepository.enabledUrls())
                .onSuccess { info ->
                    // 解析成功后自动写入或更新历史记录
                    historyRepository.create(
                        title = info.name,
                        magnetLink = info.magnetLink,
                        infoHash = info.infoHash,
                        totalSize = info.totalSize,
                        fileCount = info.files.size,
                    )
                    _uiState.update { it.copy(isParsing = false, parsedInfo = info, error = null) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isParsing = false, error = err.message ?: "磁力链接解析失败") }
                }
        }
    }

    fun streamUrlFor(infoHash: String, fileIndex: Int): String? =
        engine.streamBaseUrl?.let { engine.streamUrlFor(infoHash, fileIndex) }

    fun openStreamFromTask(task: DownloadTask, fileIndex: Int, onStarted: () -> Unit) {
        val url = engine.streamBaseUrl?.let { engine.streamUrlFor(task.infoHash, fileIndex) } ?: return
        val fileName = task.files.getOrNull(fileIndex)?.name ?: task.name
        _uiState.update {
            it.copy(
                managedHashes = it.managedHashes + task.infoHash.lowercase(),
                activeStream = ActiveStreamState(
                    infoHash = task.infoHash,
                    title = task.name,
                    fileIndex = fileIndex,
                    fileName = fileName,
                    streamUrl = url,
                    task = task,
                    siblingVideos = task.files.filter { f -> f.isVideo },
                ),
            )
        }
        onStarted()
    }

    fun startStream(info: MagnetInfo, fileIndex: Int, onStarted: () -> Unit) {
        viewModelScope.launch {
            sessionController.ensureReady().onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "引擎启动失败") }
                return@launch
            }
            val fileName = info.files.getOrNull(fileIndex)?.name ?: info.name
            engine.startStream(info.magnetLink, fileIndex, trackerRepository.enabledUrls())
                .onSuccess { (task, url) ->
                    _uiState.update {
                        it.copy(
                            managedHashes = it.managedHashes + task.infoHash.lowercase(),
                            activeStream = ActiveStreamState(
                                infoHash = task.infoHash,
                                title = info.name,
                                fileIndex = fileIndex,
                                fileName = fileName,
                                streamUrl = url,
                                task = task,
                                siblingVideos = info.files.filter { f -> f.isVideo },
                            ),
                        )
                    }
                    onStarted()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(toastMessage = err.message ?: "启动边下边播失败") }
                }
        }
    }

    fun startDownload(info: MagnetInfo, fileIndex: Int? = null) {
        viewModelScope.launch {
            sessionController.ensureReady().onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "引擎启动失败") }
                return@launch
            }
            val targets = if (fileIndex != null) listOf(fileIndex) else emptyList()
            engine.startDownload(info.magnetLink, targets, trackerRepository.enabledUrls())
                .onSuccess { task ->
                    _uiState.update {
                        it.copy(
                            managedHashes = it.managedHashes + task.infoHash.lowercase(),
                            toastMessage = "已加入下载队列",
                        )
                    }
                }
                .onFailure { err -> _uiState.update { it.copy(toastMessage = err.message ?: "添加下载失败") } }
        }
    }

    fun reannounce(infoHash: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isReannouncing = true) }
            engine.reannounce(infoHash, trackerRepository.enabledUrls())
                .onSuccess { report ->
                    _uiState.update {
                        it.copy(
                            isReannouncing = false,
                            reannounceReport = report,
                            toastMessage = report.message,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isReannouncing = false,
                            toastMessage = err.message ?: "重新汇报 Tracker 失败",
                        )
                    }
                }
        }
    }

    fun refreshActiveStream() {
        val active = _uiState.value.activeStream ?: return
        viewModelScope.launch {
            engine.getTask(active.infoHash).onSuccess { task ->
                _uiState.update { state ->
                    state.copy(
                        activeStream = state.activeStream?.copy(
                            task = task,
                            siblingVideos = task.files.filter { it.isVideo }.ifEmpty {
                                state.activeStream.siblingVideos
                            },
                        ),
                    )
                }
            }
        }
    }

    fun streamBaseUrl(): String? = engine.streamBaseUrl

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
