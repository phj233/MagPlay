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
import top.phj233.magplay.data.IpGeoRepository
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.PlaybackProgressRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.model.PieceMap
import top.phj233.magplay.model.ReannounceReport
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.util.IpGeoUtils

data class ActiveStreamState(
    val infoHash: String,
    val title: String,
    val fileIndex: Int,
    val fileName: String,
    val streamUrl: String,
    /** 引擎确认任务已退出 PAUSED 并就绪后再挂载播放器，避免 ExoPlayer 首次请求失败 */
    val isReady: Boolean = false,
    /** 上次观看位置（毫秒），>0 时播放器自动续播 */
    val resumePositionMs: Long = 0L,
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
    private val ipGeoRepository: IpGeoRepository,
    private val playbackProgressRepository: PlaybackProgressRepository,
    private val trackerRepository: TrackerRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MagnetUiState())
    val uiState: StateFlow<MagnetUiState> = _uiState.asStateFlow()
    private val lastProbeAtMs = mutableMapOf<String, Long>()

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
                    probeTrackersQuietly(info.infoHash, info.trackers)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isParsing = false, error = err.message ?: "磁力链接解析失败") }
                }
        }
    }

    fun openStreamFromTask(task: DownloadTask, fileIndex: Int, onStarted: () -> Unit) {
        val url = engine.streamBaseUrl?.let { engine.streamUrlFor(task.infoHash, fileIndex) } ?: return
        val fileName = task.files.getOrNull(fileIndex)?.name ?: task.name
        val resumePos = playbackProgressRepository.getResumePosition(task.infoHash, fileIndex)
        _uiState.update {
            it.copy(
                managedHashes = it.managedHashes + task.infoHash.lowercase(),
                activeStream = ActiveStreamState(
                    infoHash = task.infoHash,
                    title = task.name,
                    fileIndex = fileIndex,
                    fileName = fileName,
                    streamUrl = url,
                    isReady = false,
                    resumePositionMs = resumePos,
                    task = task,
                    siblingVideos = task.files.filter { f -> f.isVideo },
                ),
            )
        }
        onStarted()

        viewModelScope.launch {
            engine.resumeTask(task.infoHash)
            _uiState.update { state ->
                val cur = state.activeStream ?: return@update state
                if (!cur.infoHash.equals(task.infoHash, ignoreCase = true) || cur.fileIndex != fileIndex) {
                    return@update state
                }
                state.copy(activeStream = cur.copy(isReady = true))
            }
            refreshActiveStream()
            probeTrackersQuietly(task.infoHash)
        }
    }

    fun startStream(info: MagnetInfo, fileIndex: Int, onStarted: () -> Unit) {
        val fileName = info.files.getOrNull(fileIndex)?.name ?: info.name
        val resumePos = playbackProgressRepository.getResumePosition(info.infoHash, fileIndex)
        val baseReady = engine.streamBaseUrl != null
        if (baseReady) {
            // 先立即跳转播放页并用 isReady=false 挡住播放器，等后端 resumeTask 确认完成后再起播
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
                        isReady = false,
                        resumePositionMs = resumePos,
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
                        val existing = it.activeStream?.takeIf { s ->
                            s.infoHash.equals(task.infoHash, ignoreCase = true) && s.fileIndex == fileIndex
                        }
                        it.copy(
                            managedHashes = it.managedHashes + task.infoHash.lowercase(),
                            activeStream = ActiveStreamState(
                                infoHash = task.infoHash,
                                title = info.name,
                                fileIndex = fileIndex,
                                fileName = fileName,
                                streamUrl = url,
                                isReady = true,
                                resumePositionMs = existing?.resumePositionMs ?: resumePos,
                                task = task,
                                siblingVideos = info.files.filter { f -> f.isVideo },
                                peers = existing?.peers.orEmpty(),
                                pieceMap = existing?.pieceMap,
                            ),
                        )
                    }
                    if (!baseReady) onStarted()
                    refreshActiveStream()
                    probeTrackersQuietly(task.infoHash, info.trackers)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(toastMessage = err.message ?: "启动边下边播失败") }
                }
        }
    }

    fun savePlaybackProgress(infoHash: String, fileIndex: Int, positionMs: Long, durationMs: Long) {
        playbackProgressRepository.save(infoHash, fileIndex, positionMs, durationMs)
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
                    probeTrackersQuietly(task.infoHash, info.trackers)
                }
                .onFailure { err -> _uiState.update { it.copy(toastMessage = err.message ?: "添加下载失败") } }
        }
    }

    fun reannounce(infoHash: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isReannouncing = true) }
            engine.reannounce(infoHash, trackerRepository.enabledUrls())
                .onSuccess { report ->
                    lastProbeAtMs[infoHash.lowercase()] = PlatformStorage.currentEpochMs()
                    trackerRepository.recordAnnounceResults(report.details)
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

    // 解析或起播后在后台并发探测各 Tracker 真实状态与节点数，不打断正在进行的流式播放
    private fun probeTrackersQuietly(infoHash: String, extraTrackers: List<String> = emptyList()) {
        val key = infoHash.lowercase()
        val now = PlatformStorage.currentEpochMs()
        val last = lastProbeAtMs[key] ?: 0L
        if (now - last < AUTO_PROBE_COOLDOWN_MS) return
        lastProbeAtMs[key] = now

        val candidates = (trackerRepository.enabledUrls() + extraTrackers).distinct()
        if (candidates.isEmpty()) return

        viewModelScope.launch {
            engine.probeTrackers(infoHash, candidates)
                .onSuccess { report ->
                    trackerRepository.recordAnnounceResults(report.details)
                }
                .onFailure {
                    // 探测失败允许下次重试，不弹出打扰用户的报错提示
                    lastProbeAtMs.remove(key)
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
            val rawPeers = peersDeferred.await()
            val peersWithCache = rawPeers?.map { peer ->
                val code = peer.countryCode.ifEmpty { ipGeoRepository.cachedCode(peer.address) }
                if (code == peer.countryCode) peer else peer.copy(countryCode = code)
            }
            val pieceMap = piecesDeferred.await()
            _uiState.update { state ->
                val cur = state.activeStream ?: return@update state
                if (!cur.infoHash.equals(hash, ignoreCase = true)) return@update state
                state.copy(
                    activeStream = cur.copy(
                        task = task ?: cur.task,
                        siblingVideos = task?.files?.filter { it.isVideo }?.ifEmpty { cur.siblingVideos }
                            ?: cur.siblingVideos,
                        peers = peersWithCache ?: cur.peers,
                        pieceMap = pieceMap ?: cur.pieceMap,
                    ),
                )
            }

            // 异步补全未缓存节点的国家/地区代码，不阻塞每秒刷新
            val missingAddresses = peersWithCache
                ?.take(60)
                ?.filter { it.countryCode.isEmpty() }
                ?.map { it.address }
                .orEmpty()
            if (missingAddresses.isNotEmpty()) {
                val resolved = ipGeoRepository.resolveMissing(missingAddresses)
                if (resolved.isNotEmpty()) {
                    _uiState.update { state ->
                        val cur = state.activeStream ?: return@update state
                        if (!cur.infoHash.equals(hash, ignoreCase = true)) return@update state
                        state.copy(
                            activeStream = cur.copy(
                                peers = cur.peers.map { peer ->
                                    val ip = IpGeoUtils.extractHostIp(peer.address)
                                    val code = resolved[ip] ?: return@map peer
                                    peer.copy(countryCode = code)
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    fun streamBaseUrl(): String? = engine.streamBaseUrl

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private companion object {
        const val AUTO_PROBE_COOLDOWN_MS = 30_000L
    }
}
