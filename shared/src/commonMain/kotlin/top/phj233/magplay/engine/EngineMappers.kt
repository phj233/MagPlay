package top.phj233.magplay.engine

import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.util.MediaFileClassifier

/**
 * 引擎协议 DTO 与跨平台领域模型之间的映射函数。
 */
internal fun EnginePerformanceConfig.toNativeConfig(): NativeEngineConfig {
    val (clientName, peerPrefix) = resolveClientIdentity()
    return NativeEngineConfig(
        peerLimit = peerLimit.takeIf { it > 0 },
        maxRequestWindow = maxRequestWindow.takeIf { it > 0 },
        tokioWorkerThreads = tokioWorkerThreads.takeIf { it > 0 },
        blockingWorkerThreads = blockingWorkerThreads.takeIf { it > 0 },
        concurrentInitLimit = concurrentInitLimit.takeIf { it > 0 },
        downloadBps = downloadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
        uploadBps = uploadLimitKBps.takeIf { it > 0 }?.let { it.toLong() * 1024L },
        enableDht = enableDht,
        enableLsd = enableLsd,
        enableUtp = enableUtp,
        enableUpnp = enableUpnp,
        enableNatPmp = enableNatPmp,
        enableEncryption = enableEncryption,
        enableWebtorrent = enableWebtorrent,
        enableDhtAggressive = enableDhtAggressive,
        enableAntiLeech = enableAntiLeech,
        enableMcp = enableMcpServer,
        ipv4Only = ipv4Only,
        listenPort = listenPort.takeIf { it in 1024..65535 },
        connectTimeoutSec = connectTimeoutSec.takeIf { it > 0 },
        clientNameAndVersion = clientName,
        peerIdPrefix = peerPrefix,
        blocklistUrl = blocklistUrl.trim().takeIf(::isHttpUrl),
        allowlistUrl = allowlistUrl.trim().takeIf(::isHttpUrl),
    )
}

internal fun mapTorrentFiles(raw: List<EngineFileDetails>?): List<TorrentFileInfo> =
    raw.orEmpty().mapIndexed { index, file ->
        TorrentFileInfo(
            index = index,
            name = file.name,
            path = file.components.joinToString("/").ifBlank { file.name },
            size = file.length,
            isVideo = MediaFileClassifier.isVideo(file.name),
        )
    }

internal fun EnginePeerDetail.toDomain(address: String): PeerInfo = PeerInfo(
    address = address,
    clientName = clientName?.takeIf { it.isNotBlank() } ?: I18n.strings.unknownClient,
    connKind = connKind.uppercase().ifBlank { "TCP" },
    state = state,
    downloadedBytes = counters.fetchedBytes,
    uploadedBytes = counters.uploadedBytes,
    checkedPieces = counters.checkedPieces,
    errors = counters.errors,
    isSeeder = isSeeder,
    havePieces = havePieces,
    totalPieces = totalPieces,
    isChoked = isChoked,
    inflightRequests = inflightRequests,
)

internal fun EngineTorrentDetails.toDomain(magnetLink: String): DownloadTask {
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
        files = mapTorrentFiles(files),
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

private fun isHttpUrl(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
