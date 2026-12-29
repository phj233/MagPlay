package top.phj233.magplay.engine

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.model.PieceMap
import top.phj233.magplay.model.ReannounceReport
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.model.TrackerAnnounceStatus
import top.phj233.magplay.util.MagnetUriParser
import top.phj233.magplay.util.MediaFileClassifier
import top.phj233.magplay.util.TrackerNormalizer

/**
 * 基于 libtorrent 内置 HTTP Range API 的跨平台引擎实现。
 */
class LibtorrentHttpEngine(
    private val httpClient: HttpClient,
    private val json: Json,
) : TorrentEngine {
    private val startMutex = Mutex()
    private var port: Int = 0
    // 缓存解析阶段（list_only）已发现的节点地址，点击播放或下载时直接作为 initial_peers 复用加速建连
    private val cachedSeenPeers = mutableMapOf<String, List<String>>()

    override val streamBaseUrl: String?
        get() = port.takeIf { it > 0 }?.let { "http://127.0.0.1:$it" }

    override suspend fun ensureStarted(
        downloadDir: String,
        trackers: List<String>,
        config: EnginePerformanceConfig,
    ): Result<Int> =
        startMutex.withLock {
            if (port > 0) return@withLock Result.success(port)
            withContext(Dispatchers.Default) {
                runCatching {
                    val normalized = TrackerNormalizer.normalize(trackers)
                    val (clientName, peerPrefix) = config.resolveClientIdentity()
                    val configDto = NativeEngineConfig(
                        peerLimit = config.peerLimit.takeIf { it > 0 },
                        maxRequestWindow = config.maxRequestWindow.takeIf { it > 0 },
                        tokioWorkerThreads = config.tokioWorkerThreads.takeIf { it > 0 },
                        blockingWorkerThreads = config.blockingWorkerThreads.takeIf { it > 0 },
                        concurrentInitLimit = config.concurrentInitLimit.takeIf { it > 0 },
                        downloadBps = config.downloadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
                        uploadBps = config.uploadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
                        enableDht = config.enableDht,
                        enableLsd = config.enableLsd,
                        enableUtp = config.enableUtp,
                        enableUpnp = config.enableUpnp,
                        enableNatPmp = config.enableNatPmp,
                        enableEncryption = config.enableEncryption,
                        enableWebtorrent = config.enableWebtorrent,
                        enableDhtAggressive = config.enableDhtAggressive,
                        enableAntiLeech = config.enableAntiLeech,
                        enableMcp = config.enableMcpServer,
                        ipv4Only = config.ipv4Only,
                        listenPort = config.listenPort.takeIf { it in 1024..65535 },
                        connectTimeoutSec = config.connectTimeoutSec.takeIf { it > 0 },
                        clientNameAndVersion = clientName,
                        peerIdPrefix = peerPrefix,
                        blocklistUrl = config.blocklistUrl.trim().takeIf {
                            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                        },
                        allowlistUrl = config.allowlistUrl.trim().takeIf {
                            it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
                        },
                    )
                    val raw = TorrentBridge.start(
                        downloadDir = downloadDir,
                        trackersJson = json.encodeToString(normalized),
                        configJson = json.encodeToString(configDto),
                    )
                    val parsed = json.decodeFromString<NativeStartResponse>(raw)
                    if (!parsed.ok || parsed.port <= 0) {
                        error(parsed.error ?: I18n.strings.errEngineStartNativeFailed)
                    }
                    port = parsed.port
                    parsed.port
                }
            }
        }

    override suspend fun updateRateLimits(downloadLimitKBps: Int, uploadLimitKBps: Int) {
        if (port <= 0) return
        withContext(Dispatchers.Default) {
            val dto = NativeRateLimits(
                downloadBps = downloadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
                uploadBps = uploadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
            )
            TorrentBridge.updateLimits(json.encodeToString(dto))
        }
    }

    override suspend fun stop() = startMutex.withLock {
        withContext(Dispatchers.Default) {
            TorrentBridge.stop()
            port = 0
            cachedSeenPeers.clear()
        }
    }

    override suspend fun parseMagnet(
        magnetLink: String,
        extraTrackers: List<String>,
    ): Result<MagnetInfo> = runCatching {
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers.take(MAX_PARSE_TRACKERS))
        val parsedUri = MagnetUriParser.parse(merged).getOrThrow()

        // 优先复用会话内已管理的种子元数据（含 fastresume 恢复任务），避免重复请求或误暂停正在下载的任务
        val cached = findManagedDetails(parsedUri.infoHash)

        val details = if (cached != null && !cached.files.isNullOrEmpty()) {
            cached
        } else {
            // 使用 libtorrent 原生 list_only=true 仅拉取元数据与文件列表，避免解析后自动建任务或开始下载
            val added = addTorrent(
                magnetLink = merged,
                onlyFiles = null,
                overwrite = false,
                listOnly = true,
            )
            added.seenPeers?.takeIf { it.isNotEmpty() }?.let { peers ->
                cachedSeenPeers[added.details.infoHash.lowercase()] = peers.distinct().take(MAX_INITIAL_PEERS)
            }
            added.details
        }

        val files = details.files.orEmpty().mapIndexed { index, file ->
            TorrentFileInfo(
                index = index,
                name = file.name,
                path = file.components.joinToString("/").ifBlank { file.name },
                size = file.length,
                isVideo = MediaFileClassifier.isVideo(file.name),
            )
        }
        MagnetInfo(
            infoHash = details.infoHash,
            name = details.name ?: parsedUri.displayName ?: details.infoHash,
            totalSize = files.sumOf { it.size },
            files = files,
            magnetLink = merged,
            trackers = parsedUri.trackers,
        )
    }

    override suspend fun startStream(
        magnetLink: String,
        fileIndex: Int,
        extraTrackers: List<String>,
    ): Result<Pair<DownloadTask, String>> = runCatching {
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers.take(MAX_PARSE_TRACKERS))
        val parsedUri = MagnetUriParser.parse(merged).getOrThrow()
        val details = findManagedDetails(parsedUri.infoHash)
            ?: addTorrent(
                magnetLink = merged,
                onlyFiles = listOf(fileIndex),
                overwrite = false,
                initialPeers = cachedSeenPeers[parsedUri.infoHash.lowercase()],
            ).details
        val idOrHash = details.id?.toString() ?: details.infoHash
        // 单文件种子无需过滤 only_files；多文件种子处于 initializing 态时先直接启动流式播放
        if (details.files.orEmpty().size > 1) {
            try {
                updateOnlyFiles(idOrHash, listOf(fileIndex))
            } catch (e: CancellationException) {
                throw e
            } catch (err: Exception) {
                if (err.message?.contains("initializing", ignoreCase = true) != true) throw err
            }
        }
        // 确保种子退出 PAUSED 状态并进入活跃下载（避免 ExoPlayer 首次打开即失败）
        var lastResumeError: Throwable? = null
        for (attempt in 0 until 3) {
            val res = resumeTask(idOrHash)
            if (res.isSuccess) {
                lastResumeError = null
                break
            }
            val msg = res.exceptionOrNull()?.message.orEmpty()
            if (msg.contains("already", ignoreCase = true) ||
                msg.contains("live", ignoreCase = true) ||
                msg.contains("initializing", ignoreCase = true)
            ) {
                lastResumeError = null
                break
            }
            lastResumeError = res.exceptionOrNull()
            if (attempt < 2) delay(400L)
        }
        if (lastResumeError != null) throw lastResumeError
        val task = details.toDomain(magnetLink = merged)
        // 使用 infoHash 作为流地址标识，避免重新汇报刷新会话 ID 后流地址失效
        task to streamUrlFor(task.infoHash, fileIndex)
    }

    override suspend fun startDownload(
        magnetLink: String,
        fileIndices: List<Int>,
        extraTrackers: List<String>,
    ): Result<DownloadTask> = runCatching {
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers.take(MAX_PARSE_TRACKERS))
        val parsedUri = MagnetUriParser.parse(merged).getOrThrow()
        val added = addTorrent(
            magnetLink = merged,
            onlyFiles = fileIndices.takeIf { it.isNotEmpty() },
            overwrite = true,
            initialPeers = cachedSeenPeers[parsedUri.infoHash.lowercase()],
        )
        val idOrHash = added.id?.toString() ?: added.details.infoHash
        resumeTask(idOrHash).onFailure { /* 已处于 live/initializing 状态无需中断 */ }
        added.details.toDomain(magnetLink = merged)
    }

    override suspend fun listTasks(): Result<List<DownloadTask>> = runCatching {
        val base = requireBaseUrl()
        val text = httpClient.get("$base/torrents").bodyOrThrow()
        val list = json.decodeFromString<EngineTorrentList>(text)
        list.torrents.map { details ->
            val stats = fetchStats(base, details.id?.toString() ?: details.infoHash)
            details.copy(stats = stats).toDomain(magnetLink = "magnet:?xt=urn:btih:${details.infoHash}")
        }
    }

    override suspend fun getTask(idOrHash: String): Result<DownloadTask> = runCatching {
        val base = requireBaseUrl()
        val detailsText = httpClient.get("$base/torrents/$idOrHash").bodyOrThrow()
        val details = json.decodeFromString<EngineTorrentDetails>(detailsText)
        val stats = fetchStats(base, idOrHash)
        details.copy(stats = stats).toDomain(magnetLink = "magnet:?xt=urn:btih:${details.infoHash}")
    }

    override suspend fun pauseTask(idOrHash: String): Result<Unit> = runCatching {
        httpClient.post("${requireBaseUrl()}/torrents/$idOrHash/pause").bodyOrThrow()
    }

    override suspend fun resumeTask(idOrHash: String): Result<Unit> = runCatching {
        httpClient.post("${requireBaseUrl()}/torrents/$idOrHash/start").bodyOrThrow()
    }

    override suspend fun deleteTask(idOrHash: String, deleteFiles: Boolean): Result<Unit> = runCatching {
        val path = if (deleteFiles) "$idOrHash/delete" else "$idOrHash/forget"
        // libtorrent 2.1.3 的 forget / delete 路由均为 POST 方法
        httpClient.post("${requireBaseUrl()}/torrents/$path").bodyOrThrow()
        cachedSeenPeers.remove(idOrHash.lowercase())
    }

    override suspend fun getLivePeers(idOrHash: String): Result<List<PeerInfo>> = runCatching {
        val base = requireBaseUrl()
        val text = httpClient.get("$base/torrents/$idOrHash/peer_stats") {
            parameter("state", "live")
        }.bodyOrThrow()
        val parsed = json.decodeFromString<EnginePeerStatsResponse>(text)
        parsed.peers.entries.map { (addr, detail) ->
            PeerInfo(
                address = addr,
                clientName = detail.clientName?.takeIf { it.isNotBlank() } ?: I18n.strings.unknownClient,
                connKind = detail.connKind.uppercase().ifBlank { "TCP" },
                state = detail.state,
                downloadedBytes = detail.counters.fetchedBytes,
                uploadedBytes = detail.counters.uploadedBytes,
                checkedPieces = detail.counters.checkedPieces,
                errors = detail.counters.errors,
                isSeeder = detail.isSeeder,
                havePieces = detail.havePieces,
                totalPieces = detail.totalPieces,
                isChoked = detail.isChoked,
                inflightRequests = detail.inflightRequests,
            )
        }.sortedByDescending { it.downloadedBytes + it.uploadedBytes }
    }

    override suspend fun getPieceMap(idOrHash: String): Result<PieceMap> = runCatching {
        val base = requireBaseUrl()
        val response = httpClient.get("$base/torrents/$idOrHash/haves") {
            header(HttpHeaders.Accept, "application/octet-stream")
        }
        if (!response.status.isSuccess()) {
            error(I18n.strings.errReadPieceMapFailed(response.status.value))
        }
        val bytes = response.readRawBytes()
        val total = response.headers["x-bitfield-len"]?.toIntOrNull()
            ?: response.headers["X-Total-Pieces"]?.toIntOrNull()
            ?: (bytes.size * 8)
        var completed = 0
        for (i in 0 until total) {
            val byteIdx = i / 8
            if (byteIdx < bytes.size && (bytes[byteIdx].toInt() and (0x80 ushr (i % 8))) != 0) {
                completed++
            }
        }
        PieceMap(totalPieces = total, completedPieces = completed, bitfield = bytes)
    }

    override suspend fun probeTrackers(
        infoHash: String,
        trackers: List<String>,
    ): Result<ReannounceReport> = runTrackerCommand(infoHash, trackers, isProbe = true, TorrentBridge::probeTrackers)

    override suspend fun reannounce(
        infoHash: String,
        trackers: List<String>,
    ): Result<ReannounceReport> = runTrackerCommand(infoHash, trackers, isProbe = false, TorrentBridge::reannounce)

    private suspend fun runTrackerCommand(
        infoHash: String,
        trackers: List<String>,
        isProbe: Boolean,
        invokeNative: (String) -> String,
    ): Result<ReannounceReport> = withContext(Dispatchers.Default) {
        runCatching {
            val request = NativeReannounceRequest(
                infoHash = infoHash,
                trackers = TrackerNormalizer.normalize(trackers),
            )
            val raw = invokeNative(json.encodeToString(request))
            val parsed = json.decodeFromString<NativeReannounceResponse>(raw)
            if (!parsed.ok) {
                error(parsed.error ?: I18n.strings.errTrackerReannounceFailed)
            }
            val localizedMessage = if (isProbe) {
                I18n.strings.msgProbeCompleted(parsed.trackersSucceeded, parsed.trackersChecked)
            } else {
                I18n.strings.msgReannounceTriggered(parsed.trackersSucceeded, parsed.trackersChecked)
            }
            ReannounceReport(
                infoHash = parsed.infoHash.ifBlank { infoHash },
                peersFound = parsed.peersFound,
                trackersChecked = parsed.trackersChecked,
                trackersSucceeded = parsed.trackersSucceeded,
                message = localizedMessage,
                details = parsed.details.map { detail ->
                    TrackerAnnounceStatus(
                        url = detail.url,
                        ok = detail.ok,
                        peers = detail.peers,
                        error = detail.error,
                    )
                },
            )
        }
    }

    override suspend fun reportPlayerState(stateJson: String) {
        val base = streamBaseUrl ?: return
        try {
            httpClient.post("$base/debug/player_state") {
                contentType(ContentType.Application.Json)
                setBody(stateJson)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 调试遥测上报失败不应影响播放主流程
        }
    }

    override suspend fun syncAppSettings(settingsJson: String): String? {
        val base = streamBaseUrl ?: return null
        return try {
            val response = httpClient.post("$base/debug/app_settings") {
                contentType(ContentType.Application.Json)
                setBody(settingsJson)
            }
            if (response.status.isSuccess()) response.bodyAsText() else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    override fun streamUrlFor(idOrHash: String, fileIndex: Int): String =
        "${requireBaseUrl()}/torrents/$idOrHash/stream/$fileIndex"

    private suspend fun findManagedDetails(infoHash: String): EngineTorrentDetails? =
        try {
            val base = requireBaseUrl()
            json.decodeFromString<EngineTorrentDetails>(
                httpClient.get("$base/torrents/$infoHash").bodyOrThrow(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun addTorrent(
        magnetLink: String,
        onlyFiles: List<Int>?,
        overwrite: Boolean = true,
        listOnly: Boolean = false,
        initialPeers: List<String>? = null,
    ): EngineAddResponse {
        val base = requireBaseUrl()
        val response = httpClient.post("$base/torrents") {
            parameter("overwrite", overwrite)
            parameter("is_url", true)
            if (listOnly) {
                parameter("list_only", true)
            }
            if (!onlyFiles.isNullOrEmpty()) {
                parameter("only_files", onlyFiles.joinToString(","))
            }
            if (!initialPeers.isNullOrEmpty()) {
                parameter("initial_peers", initialPeers.joinToString(","))
            }
            contentType(ContentType.Text.Plain)
            setBody(magnetLink)
        }
        val added = json.decodeFromString<EngineAddResponse>(response.bodyOrThrow())
        if (!listOnly && !onlyFiles.isNullOrEmpty() && added.details.files.orEmpty().size > 1) {
            val idOrHash = added.id?.toString() ?: added.details.infoHash
            try {
                updateOnlyFiles(idOrHash, onlyFiles)
            } catch (e: CancellationException) {
                throw e
            } catch (err: Exception) {
                if (err.message?.contains("initializing", ignoreCase = true) != true) throw err
            }
        }
        return added
    }

    private suspend fun updateOnlyFiles(idOrHash: String, onlyFiles: List<Int>) {
        val base = requireBaseUrl()
        val payload = """{"only_files":[${onlyFiles.joinToString(",")}]}"""
        httpClient.post("$base/torrents/$idOrHash/update_only_files") {
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.bodyOrThrow()
    }

    private suspend fun fetchStats(base: String, idOrHash: String): EngineTorrentStats? {
        val response = httpClient.get("$base/torrents/$idOrHash/stats/v1")
        if (!response.status.isSuccess()) return null
        return json.decodeFromString<EngineTorrentStats>(response.bodyAsText())
    }

    private fun requireBaseUrl(): String =
        streamBaseUrl ?: error(I18n.strings.errEngineNotStarted)

    private companion object {
        // 避免将上百条 Tracker 全部拼入 magnet URI，其余由会话默认列表与 reannounce 覆盖
        const val MAX_PARSE_TRACKERS = 25
        // 复用解析阶段发现的节点上限，避免 URL query 过长
        const val MAX_INITIAL_PEERS = 80
    }

    private suspend fun HttpResponse.bodyOrThrow(): String {
        val text = bodyAsText()
        if (!status.isSuccess()) {
            error(I18n.strings.errEngineHttpFailed(status.value, text))
        }
        return text
    }

    private fun EngineTorrentDetails.toDomain(magnetLink: String): DownloadTask {
        val s = stats
        val total = s?.totalBytes ?: files?.sumOf { it.length } ?: 0L
        val progressBytes = s?.progressBytes ?: 0L
        val progress = when {
            s?.finished == true -> 1f
            total > 0L -> (progressBytes.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
            else -> 0f
        }
        val state = when {
            s?.finished == true -> DownloadState.COMPLETED
            s?.state == "paused" -> DownloadState.PAUSED
            s?.state == "error" -> DownloadState.ERROR
            s?.state == "live" -> DownloadState.DOWNLOADING
            else -> DownloadState.INITIALIZING
        }
        val downBps = ((s?.live?.downloadSpeed?.mbps ?: 0.0) * 1_000_000.0 / 8.0).toLong()
        val upBps = ((s?.live?.uploadSpeed?.mbps ?: 0.0) * 1_000_000.0 / 8.0).toLong()
        return DownloadTask(
            id = id ?: -1,
            infoHash = infoHash,
            name = name ?: infoHash,
            magnetLink = magnetLink,
            outputFolder = outputFolder,
            totalBytes = total,
            progressBytes = progressBytes,
            progress = progress,
            downloadSpeedBytesPerSec = downBps,
            uploadSpeedBytesPerSec = upBps,
            connectedPeers = s?.live?.snapshot?.peerStats?.live ?: 0,
            totalPeers = s?.live?.snapshot?.peerStats?.seen ?: 0,
            state = state,
            files = files.orEmpty().mapIndexed { index, file ->
                TorrentFileInfo(
                    index = index,
                    name = file.name,
                    path = file.components.joinToString("/").ifBlank { file.name },
                    size = file.length,
                    isVideo = MediaFileClassifier.isVideo(file.name),
                )
            },
            error = s?.error,
            uploadedBytes = s?.uploadedBytes ?: s?.live?.snapshot?.uploadedBytes ?: 0L,
            fetchedBytes = s?.live?.snapshot?.fetchedBytes ?: 0L,
            checkedPieces = s?.live?.snapshot?.checkedPieces ?: 0,
            seeders = s?.live?.snapshot?.peerStats?.liveSeeders ?: 0,
            connectingPeers = s?.live?.snapshot?.peerStats?.connecting ?: 0,
            queuedPeers = s?.live?.snapshot?.peerStats?.queued ?: 0,
            deadPeers = s?.live?.snapshot?.peerStats?.dead ?: 0,
            etaText = s?.live?.timeRemaining?.humanReadable,
        )
    }
}
