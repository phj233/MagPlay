package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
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
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.model.PieceMap
import top.phj233.magplay.model.ReannounceReport
import top.phj233.magplay.model.TorrentFileInfo

data class ActiveStreamState(
    val infoHash: String,
    val title: String,
    val fileIndex: Int,
    val fileName: String,
    val streamUrl: String,
    val task: DownloadTask? = null,
    val siblingVideos: List<TorrentFileInfo> = emptyList(),
    val peers: List<PeerInfo> = emptyList(),
    val pieceMap: PieceMap? = null,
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
        val fileName = info.files.getOrNull(fileIndex)?.name ?: info.name
        val baseReady = engine.streamBaseUrl != null
        if (baseReady) {
            // 种子在解析阶段已入会话时，立即跳转播放页避免串行请求阻塞 UI
            val url = engine.streamUrlFor(info.infoHash, fileIndex)
            _uiState.update {
                it.copy(
                    managedHashes = it.managedHashes + info.infoHash.lowercase(),
                    activeStream = ActiveStreamState(
                        infoHash = info.infoHash,
                        title = info.name,
                        fileIndex = fileIndex,
                        fileName = fileName,
                        streamUrl = url,
                        siblingVideos = info.files.filter { f -> f.isVideo },
                    ),
                )
            }
            onStarted()
        }

        viewModelScope.launch {
            sessionController.ensureReady().onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "引擎启动失败") }
                return@launch
            }
            engine.startStream(info.magnetLink, fileIndex, trackerRepository.enabledUrls())
                .onSuccess { (task, url) ->
                    _uiState.update {
                        val existing = it.activeStream?.takeIf { s -> s.infoHash.equals(task.infoHash, ignoreCase = true) }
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
                                peers = existing?.peers.orEmpty(),
                                pieceMap = existing?.pieceMap,
                            ),
                        )
                    }
                    if (!baseReady) onStarted()
                    refreshActiveStream()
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
        val hash = active.infoHash
        viewModelScope.launch {
            val taskDeferred = async { engine.getTask(hash).getOrNull() }
            val peersDeferred = async { engine.getLivePeers(hash).getOrNull() }
            val piecesDeferred = async { engine.getPieceMap(hash).getOrNull() }

            val task = taskDeferred.await()
            val peers = peersDeferred.await()
            val pieceMap = piecesDeferred.await()
            _uiState.update { state ->
                val cur = state.activeStream ?: return@update state
                if (!cur.infoHash.equals(hash, ignoreCase = true)) return@update state
                state.copy(
                    activeStream = cur.copy(
                        task = task ?: cur.task,
                        siblingVideos = task?.files?.filter { it.isVideo }?.ifEmpty { cur.siblingVideos }
                            ?: cur.siblingVideos,
                        peers = peers ?: cur.peers,
                        pieceMap = pieceMap ?: cur.pieceMap,
                    ),
                )
            }
        }
    }

    fun streamBaseUrl(): String? = engine.streamBaseUrl

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
