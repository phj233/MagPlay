package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import top.phj233.magplay.data.HistoryRepository
import top.phj233.magplay.data.IpGeoRepository
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.PlaybackProgressRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.vm_add_download_failed
import top.phj233.magplay.generated.resources.vm_added_to_queue
import top.phj233.magplay.generated.resources.vm_engine_start_failed
import top.phj233.magplay.generated.resources.vm_magnet_parse_failed
import top.phj233.magplay.generated.resources.vm_reannounce_failed
import top.phj233.magplay.generated.resources.vm_start_stream_failed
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
    val isProbingTrackers: Boolean = false,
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
    private var lastPeerHash: String = ""
    private var lastPeerSamples: Map<String, PeerSpeedSample> = emptyMap()

    fun parse(magnetLink: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, error = null, reannounceReport = null) }
            sessionController.ensureReady().onFailure { err ->
                val fallback = getString(Res.string.vm_engine_start_failed)
                _uiState.update { it.copy(isParsing = false, error = err.message ?: fallback) }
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
                    val fallback = getString(Res.string.vm_magnet_parse_failed)
                    _uiState.update { it.copy(isParsing = false, error = err.message ?: fallback) }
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
                val fallback = getString(Res.string.vm_engine_start_failed)
                _uiState.update { it.copy(toastMessage = err.message ?: fallback) }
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
                    // 启动命令偶发竞态失败时仍放行挂载播放器（若任务已在引擎内可由 ExoPlayer 自动退避重试），避免无限转圈
                    val fallback = getString(Res.string.vm_start_stream_failed)
                    _uiState.update { state ->
                        val cur = state.activeStream
                        state.copy(
                            toastMessage = err.message ?: fallback,
                            activeStream = if (cur != null && cur.infoHash.equals(info.infoHash, ignoreCase = true) && cur.fileIndex == fileIndex) {
                                cur.copy(isReady = true)
                            } else {
                                cur
                            },
                        )
                    }
                    if (!baseReady) onStarted()
                }
        }
    }

    fun savePlaybackProgress(infoHash: String, fileIndex: Int, positionMs: Long, durationMs: Long) {
        playbackProgressRepository.save(infoHash, fileIndex, positionMs, durationMs)
    }

    fun startDownload(info: MagnetInfo, fileIndex: Int? = null) {
        viewModelScope.launch {
            sessionController.ensureReady().onFailure { err ->
                val fallback = getString(Res.string.vm_engine_start_failed)
                _uiState.update { it.copy(toastMessage = err.message ?: fallback) }
                return@launch
            }
            val targets = if (fileIndex != null) listOf(fileIndex) else emptyList()
            engine.startDownload(info.magnetLink, targets, trackerRepository.enabledUrls())
                .onSuccess { task ->
                    val addedMsg = getString(Res.string.vm_added_to_queue)
                    _uiState.update {
                        it.copy(
                            managedHashes = it.managedHashes + task.infoHash.lowercase(),
                            toastMessage = addedMsg,
                        )
                    }
                    probeTrackersQuietly(task.infoHash, info.trackers)
                }
                .onFailure { err ->
                    val fallback = getString(Res.string.vm_add_download_failed)
                    _uiState.update { it.copy(toastMessage = err.message ?: fallback) }
                }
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
                    val fallback = getString(Res.string.vm_reannounce_failed)
                    _uiState.update {
                        it.copy(
                            isReannouncing = false,
                            toastMessage = err.message ?: fallback,
                        )
                    }
                }
        }
    }

    /**
     * 供播放页 Tracker Tab 等界面周期性触发非破坏性实时探测。
     */
    fun probeTrackers(infoHash: String, force: Boolean = false) {
        if (force) {
            lastProbeAtMs.remove(infoHash.lowercase())
        }
        probeTrackersQuietly(infoHash)
    }

    // 解析或起播后在后台并发探测各 Tracker 真实状态与节点数，不打断正在进行的流式播放
    private fun probeTrackersQuietly(infoHash: String, extraTrackers: List<String> = emptyList()) {
        val key = infoHash.lowercase()
        val now = PlatformStorage.currentEpochMs()
        val last = lastProbeAtMs[key] ?: 0L
        if (now - last < AUTO_PROBE_COOLDOWN_MS || _uiState.value.isProbingTrackers) return
        lastProbeAtMs[key] = now

        val candidates = (trackerRepository.enabledUrls() + extraTrackers).distinct()
        if (candidates.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProbingTrackers = true) }
            engine.probeTrackers(infoHash, candidates)
                .onSuccess { report ->
                    trackerRepository.recordAnnounceResults(report.details)
                }
                .onFailure {
                    // 探测失败允许下次重试，不弹出打扰用户的报错提示
                    lastProbeAtMs.remove(key)
                }
            _uiState.update { it.copy(isProbingTrackers = false) }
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
            val nowMs = PlatformStorage.currentEpochMs()
            if (!lastPeerHash.equals(hash, ignoreCase = true)) {
                lastPeerHash = hash
                lastPeerSamples = emptyMap()
            }
            val nextSamples = mutableMapOf<String, PeerSpeedSample>()
            val peersWithCache = rawPeers?.map { peer ->
                val prev = lastPeerSamples[peer.address]
                val elapsedMs = if (prev != null) nowMs - prev.sampleMs else 0L
                val (sample, downSpeed, upSpeed) = when {
                    prev == null -> PeerSpeedSample(
                        downloadedBytes = peer.downloadedBytes,
                        uploadedBytes = peer.uploadedBytes,
                        sampleMs = nowMs,
                        smoothDownBps = 0L,
                        smoothUpBps = 0L,
                    ).let { Triple(it, 0L, 0L) }
                    // 忽略过短间隔（如手动连续点刷新），保留上次平滑速率避免算出尖峰
                    elapsedMs < MIN_PEER_SAMPLE_INTERVAL_MS -> Triple(prev, prev.smoothDownBps, prev.smoothUpBps)
                    else -> {
                        val instantDown = if (peer.downloadedBytes >= prev.downloadedBytes) {
                            ((peer.downloadedBytes - prev.downloadedBytes) * 1000L) / elapsedMs
                        } else {
                            0L
                        }
                        val instantUp = if (peer.uploadedBytes >= prev.uploadedBytes) {
                            ((peer.uploadedBytes - prev.uploadedBytes) * 1000L) / elapsedMs
                        } else {
                            0L
                        }
                        val smoothDown = smoothPeerSpeed(prev.smoothDownBps, instantDown)
                        val smoothUp = smoothPeerSpeed(prev.smoothUpBps, instantUp)
                        val updated = PeerSpeedSample(
                            downloadedBytes = peer.downloadedBytes,
                            uploadedBytes = peer.uploadedBytes,
                            sampleMs = nowMs,
                            smoothDownBps = smoothDown,
                            smoothUpBps = smoothUp,
                        )
                        Triple(updated, smoothDown, smoothUp)
                    }
                }
                nextSamples[peer.address] = sample
                val code = peer.countryCode.ifEmpty { ipGeoRepository.cachedCode(peer.address) }
                peer.copy(
                    countryCode = code,
                    downloadSpeedBps = downSpeed,
                    uploadSpeedBps = upSpeed,
                )
            }
            if (rawPeers != null) {
                lastPeerSamples = nextSamples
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

    private data class PeerSpeedSample(
        val downloadedBytes: Long,
        val uploadedBytes: Long,
        val sampleMs: Long,
        val smoothDownBps: Long,
        val smoothUpBps: Long,
    )

    private fun smoothPeerSpeed(prevBps: Long, instantBps: Long): Long {
        if (prevBps <= 0L) return instantBps
        val smoothed = (prevBps * (1.0 - PEER_SPEED_EMA_ALPHA) + instantBps * PEER_SPEED_EMA_ALPHA).toLong()
        return if (smoothed < PEER_SPEED_ZERO_THRESHOLD_BPS) 0L else smoothed
    }

    private companion object {
        const val AUTO_PROBE_COOLDOWN_MS = 10_000L
        const val MIN_PEER_SAMPLE_INTERVAL_MS = 500L
        // 指数移动平均权重：兼顾响应速度与抑制 BT 分块突发抖动
        const val PEER_SPEED_EMA_ALPHA = 0.45
        const val PEER_SPEED_ZERO_THRESHOLD_BPS = 16L
    }
}
