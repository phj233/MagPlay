package top.phj233.magplay.engine

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.model.ReannounceReport
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.util.MagnetUriParser
import top.phj233.magplay.util.MediaFileClassifier
import top.phj233.magplay.util.TrackerNormalizer

/**
 * 基于 librqbit 内置 HTTP Range API 的跨平台引擎实现。
 */
class RqbitHttpEngine(
    private val httpClient: HttpClient,
    private val json: Json,
) : TorrentEngine {
    private val startMutex = Mutex()
    private var port: Int = 0

    override val streamBaseUrl: String?
        get() = port.takeIf { it > 0 }?.let { "http://127.0.0.1:$it" }

    override suspend fun ensureStarted(downloadDir: String, trackers: List<String>): Result<Int> =
        startMutex.withLock {
            if (port > 0) return@withLock Result.success(port)
            withContext(Dispatchers.Default) {
                runCatching {
                    val normalized = TrackerNormalizer.normalize(trackers)
                    val raw = RqbitBridge.start(downloadDir, json.encodeToString(normalized))
                    val parsed = json.decodeFromString<NativeStartResponse>(raw)
                    if (!parsed.ok || parsed.port <= 0) {
                        error(parsed.error ?: "启动 librqbit 引擎失败")
                    }
                    port = parsed.port
                    parsed.port
                }
            }
        }

    override suspend fun stop() = startMutex.withLock {
        withContext(Dispatchers.Default) {
            RqbitBridge.stop()
            port = 0
        }
    }

    override suspend fun parseMagnet(
        magnetLink: String,
        extraTrackers: List<String>,
    ): Result<MagnetInfo> = runCatching {
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers)
        val parsedUri = MagnetUriParser.parse(merged).getOrThrow()
        val response = addTorrent(merged, listOnly = true, onlyFiles = null)
        val files = response.details.files.orEmpty().mapIndexed { index, file ->
            TorrentFileInfo(
                index = index,
                name = file.name,
                path = file.components.joinToString("/").ifBlank { file.name },
                size = file.length,
                isVideo = MediaFileClassifier.isVideo(file.name),
            )
        }
        MagnetInfo(
            infoHash = response.details.infoHash,
            name = response.details.name ?: parsedUri.displayName ?: response.details.infoHash,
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
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers)
        val added = addTorrent(merged, listOnly = false, onlyFiles = listOf(fileIndex))
        val task = added.details.toDomain(magnetLink = merged)
        // 使用 infoHash 作为流地址标识，避免重新汇报刷新会话 ID 后流地址失效
        task to streamUrlFor(task.infoHash, fileIndex)
    }

    override suspend fun startDownload(
        magnetLink: String,
        fileIndices: List<Int>,
        extraTrackers: List<String>,
    ): Result<DownloadTask> = runCatching {
        val merged = MagnetUriParser.mergeTrackers(magnetLink, extraTrackers)
        val added = addTorrent(
            magnetLink = merged,
            listOnly = false,
            onlyFiles = fileIndices.takeIf { it.isNotEmpty() },
        )
        added.details.toDomain(magnetLink = merged)
    }

    override suspend fun listTasks(): Result<List<DownloadTask>> = runCatching {
        val base = requireBaseUrl()
        val text = httpClient.get("$base/torrents").bodyOrThrow()
        val list = json.decodeFromString<RqbitTorrentList>(text)
        list.torrents.map { details ->
            val stats = fetchStats(base, details.id?.toString() ?: details.infoHash)
            details.copy(stats = stats).toDomain(magnetLink = "magnet:?xt=urn:btih:${details.infoHash}")
        }
    }

    override suspend fun getTask(idOrHash: String): Result<DownloadTask> = runCatching {
        val base = requireBaseUrl()
        val detailsText = httpClient.get("$base/torrents/$idOrHash").bodyOrThrow()
        val details = json.decodeFromString<RqbitTorrentDetails>(detailsText)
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
        // librqbit 9.1.0 的 forget / delete 路由均为 POST 方法
        httpClient.post("${requireBaseUrl()}/torrents/$path").bodyOrThrow()
    }

    override suspend fun reannounce(
        infoHash: String,
        trackers: List<String>,
    ): Result<ReannounceReport> = withContext(Dispatchers.Default) {
        runCatching {
            val request = NativeReannounceRequest(
                infoHash = infoHash,
                trackers = TrackerNormalizer.normalize(trackers),
            )
            val raw = RqbitBridge.reannounce(json.encodeToString(request))
            val parsed = json.decodeFromString<NativeReannounceResponse>(raw)
            if (!parsed.ok) {
                error(parsed.error ?: "Tracker 重新汇报失败")
            }
            ReannounceReport(
                infoHash = parsed.infoHash.ifBlank { infoHash },
                peersFound = parsed.peersFound,
                trackersChecked = parsed.trackersChecked,
                trackersSucceeded = parsed.trackersSucceeded,
                message = parsed.message,
            )
        }
    }

    override fun streamUrlFor(idOrHash: String, fileIndex: Int): String =
        "${requireBaseUrl()}/torrents/$idOrHash/stream/$fileIndex"

    private suspend fun addTorrent(
        magnetLink: String,
        listOnly: Boolean,
        onlyFiles: List<Int>?,
    ): RqbitAddResponse {
        val base = requireBaseUrl()
        val response = httpClient.post("$base/torrents") {
            parameter("overwrite", true)
            parameter("is_url", true)
            if (listOnly) parameter("list_only", true)
            if (!onlyFiles.isNullOrEmpty()) {
                parameter("only_files", onlyFiles.joinToString(","))
            }
            contentType(ContentType.Text.Plain)
            setBody(magnetLink)
        }
        return json.decodeFromString(response.bodyOrThrow())
    }

    private suspend fun fetchStats(base: String, idOrHash: String): RqbitTorrentStats? {
        val response = httpClient.get("$base/torrents/$idOrHash/stats/v1")
        if (!response.status.isSuccess()) return null
        return json.decodeFromString<RqbitTorrentStats>(response.bodyAsText())
    }

    private fun requireBaseUrl(): String =
        streamBaseUrl ?: error("磁力引擎尚未启动")

    private suspend fun HttpResponse.bodyOrThrow(): String {
        val text = bodyAsText()
        if (!status.isSuccess()) {
            error("引擎请求失败 (${status.value}): $text")
        }
        return text
    }

    private fun RqbitTorrentDetails.toDomain(magnetLink: String): DownloadTask {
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
        )
    }
}
