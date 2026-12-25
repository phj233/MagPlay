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
)

@Serializable
data class ReannounceReport(
    val infoHash: String = "",
    val peersFound: Int = 0,
    val trackersChecked: Int = 0,
    val trackersSucceeded: Int = 0,
    val message: String = "",
)
