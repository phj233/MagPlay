package top.phj233.magplay.model

import kotlinx.serialization.Serializable

@Serializable
data class TorrentFileInfo(
    val index: Int,
    val name: String,
    val path: String,
    val size: Long,
    val isVideo: Boolean = false,
)

@Serializable
data class MagnetInfo(
    val infoHash: String,
    val name: String,
    val totalSize: Long,
    val files: List<TorrentFileInfo>,
    val magnetLink: String,
    val trackers: List<String> = emptyList(),
)

@Serializable
enum class DownloadState {
    INITIALIZING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    ERROR,
}

@Serializable
data class DownloadTask(
    val id: Int,
    val infoHash: String,
    val name: String,
    val magnetLink: String,
    val outputFolder: String,
    val totalBytes: Long,
    val progressBytes: Long,
    val progress: Float,
    val downloadSpeedBytesPerSec: Long,
    val uploadSpeedBytesPerSec: Long,
    val connectedPeers: Int,
    val totalPeers: Int,
    val state: DownloadState,
    val files: List<TorrentFileInfo> = emptyList(),
    val error: String? = null,
    val uploadedBytes: Long = 0L,
    val fetchedBytes: Long = 0L,
    val checkedPieces: Int = 0,
    val seeders: Int = 0,
    val connectingPeers: Int = 0,
    val queuedPeers: Int = 0,
    val deadPeers: Int = 0,
    val etaText: String? = null,
)

/**
 * 单个连接节点（Peer）的实时传输详情，对齐 qBittorrent 节点面板。
 */
@Serializable
data class PeerInfo(
    val address: String,
    val clientName: String,
    val connKind: String,
    val state: String,
    val downloadedBytes: Long,
    val uploadedBytes: Long,
    val checkedPieces: Int,
    val errors: Int,
    /** ISO 3166-1 两位国家/地区代码（如 "CN" / "US"），内网地址为 "LAN"，未解析为空 */
    val countryCode: String = "",
    /** 由两次轮询差值平滑计算的下载速度（字节/秒） */
    val downloadSpeedBps: Long = 0L,
    /** 由两次轮询差值平滑计算的上传速度（字节/秒） */
    val uploadSpeedBps: Long = 0L,
    /** 对端是否已完成整个种子（做种节点） */
    val isSeeder: Boolean = false,
    /** 对端 bitfield 中已持有的分片数 */
    val havePieces: Int = 0,
    /** 种子总分片数 */
    val totalPieces: Int = 0,
    /** 对端当前是否阻塞了我们的下载请求（Choke） */
    val isChoked: Boolean = false,
    /** 当前已向该节点派发的在飞分块请求数 */
    val inflightRequests: Int = 0,
) {
    /** 对端对当前种子的真实完成率（0..1） */
    val completionProgress: Float
        get() = when {
            isSeeder -> 1f
            totalPieces > 0 -> (havePieces.toFloat() / totalPieces.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
}

/**
 * 种子分片（Piece）拥有位图与占比统计，供播放器分片分布图绘制使用。
 */
data class PieceMap(
    val totalPieces: Int,
    val completedPieces: Int,
    val bitfield: ByteArray,
) {
    val ratio: Float
        get() = if (totalPieces > 0) (completedPieces.toFloat() / totalPieces.toFloat()).coerceIn(0f, 1f) else 0f

    fun hasPiece(index: Int): Boolean {
        val byteIndex = index / 8
        if (byteIndex !in bitfield.indices) return false
        val mask = 0x80 ushr (index % 8)
        return (bitfield[byteIndex].toInt() and mask) != 0
    }

    /**
     * 计算从 [startPiece] 起始向后连续已校验完成的块数（用于展示真实连续可播缓冲长度）。
     */
    fun contiguousPiecesFrom(startPiece: Int): Int {
        if (totalPieces <= 0) return 0
        var count = 0
        var idx = startPiece.coerceIn(0, totalPieces)
        while (idx < totalPieces && hasPiece(idx)) {
            count++
            idx++
        }
        return count
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PieceMap) return false
        return totalPieces == other.totalPieces &&
            completedPieces == other.completedPieces &&
            bitfield.contentEquals(other.bitfield)
    }

    override fun hashCode(): Int {
        var result = totalPieces
        result = 31 * result + completedPieces
        result = 31 * result + bitfield.contentHashCode()
        return result
    }
}

/**
 * 轻量网络与 NAT 可达性自检结果（按需触发、无任何遥测上报）。
 */
@Serializable
data class NetworkDiagReport(
    val hasGlobalIpv6: Boolean = false,
    val localIpv6: String = "",
    val localIpv4: String = "",
    val isPrivateIpv4: Boolean = false,
    val stunOk: Boolean = false,
    val stunServer: String = "",
    val externalAddr: String = "",
    val rttMs: Long = 0L,
    val natCode: String = "",
    val natSummary: String = "",
)

@Serializable
data class ReannounceReport(
    val infoHash: String = "",
    val peersFound: Int = 0,
    val trackersChecked: Int = 0,
    val trackersSucceeded: Int = 0,
    val message: String = "",
    val details: List<TrackerAnnounceStatus> = emptyList(),
)
