package top.phj233.magplay.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class NativeStartResponse(
    val ok: Boolean,
    val port: Int = 0,
    val error: String? = null,
)

@Serializable
internal data class NativeReannounceRequest(
    @SerialName("info_hash") val infoHash: String,
    val trackers: List<String>,
)

@Serializable
internal data class NativeReannounceResponse(
    @SerialName("info_hash") val infoHash: String = "",
    @SerialName("peers_found") val peersFound: Int = 0,
    @SerialName("trackers_checked") val trackersChecked: Int = 0,
    @SerialName("trackers_succeeded") val trackersSucceeded: Int = 0,
    val message: String = "",
    val ok: Boolean = true,
    val error: String? = null,
)

@Serializable
internal data class RqbitTorrentList(
    val torrents: List<RqbitTorrentDetails> = emptyList(),
)

@Serializable
internal data class RqbitAddResponse(
    val id: Int? = null,
    val details: RqbitTorrentDetails,
    @SerialName("output_folder") val outputFolder: String = "",
)

@Serializable
internal data class RqbitTorrentDetails(
    val id: Int? = null,
    @SerialName("info_hash") val infoHash: String,
    val name: String? = null,
    @SerialName("output_folder") val outputFolder: String = "",
    val files: List<RqbitFileDetails>? = null,
    val stats: RqbitTorrentStats? = null,
)

@Serializable
internal data class RqbitFileDetails(
    val name: String,
    val components: List<String> = emptyList(),
    val length: Long = 0L,
    val included: Boolean = true,
)

@Serializable
internal data class RqbitTorrentStats(
    val state: String = "initializing",
    val error: String? = null,
    @SerialName("progress_bytes") val progressBytes: Long = 0L,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    val finished: Boolean = false,
    val live: RqbitLiveStats? = null,
)

@Serializable
internal data class RqbitLiveStats(
    val snapshot: RqbitSnapshot = RqbitSnapshot(),
    @SerialName("download_speed") val downloadSpeed: RqbitSpeed = RqbitSpeed(),
    @SerialName("upload_speed") val uploadSpeed: RqbitSpeed = RqbitSpeed(),
)

@Serializable
internal data class RqbitSnapshot(
    @SerialName("peer_stats") val peerStats: RqbitPeerStats = RqbitPeerStats(),
)

@Serializable
internal data class RqbitPeerStats(
    val live: Int = 0,
    val seen: Int = 0,
)

@Serializable
internal data class RqbitSpeed(
    val mbps: Double = 0.0,
)
