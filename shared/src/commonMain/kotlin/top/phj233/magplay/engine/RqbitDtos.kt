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
internal data class NativeEngineConfig(
    @SerialName("peer_limit") val peerLimit: Int? = null,
    @SerialName("max_request_window") val maxRequestWindow: Int? = null,
    @SerialName("tokio_worker_threads") val tokioWorkerThreads: Int? = null,
    @SerialName("blocking_worker_threads") val blockingWorkerThreads: Int? = null,
    @SerialName("concurrent_init_limit") val concurrentInitLimit: Int? = null,
    @SerialName("download_bps") val downloadBps: Long? = null,
    @SerialName("upload_bps") val uploadBps: Long? = null,
    @SerialName("enable_dht") val enableDht: Boolean? = null,
    @SerialName("enable_lsd") val enableLsd: Boolean? = null,
    @SerialName("enable_utp") val enableUtp: Boolean? = null,
    @SerialName("enable_upnp") val enableUpnp: Boolean? = null,
    @SerialName("ipv4_only") val ipv4Only: Boolean? = null,
    @SerialName("listen_port") val listenPort: Int? = null,
    @SerialName("connect_timeout_sec") val connectTimeoutSec: Int? = null,
    @SerialName("client_name_and_version") val clientNameAndVersion: String? = null,
    @SerialName("peer_id_prefix") val peerIdPrefix: String? = null,
    @SerialName("blocklist_url") val blocklistUrl: String? = null,
    @SerialName("allowlist_url") val allowlistUrl: String? = null,
)

@Serializable
internal data class NativeRateLimits(
    @SerialName("download_bps") val downloadBps: Long? = null,
    @SerialName("upload_bps") val uploadBps: Long? = null,
)

@Serializable
internal data class NativeReannounceRequest(
    @SerialName("info_hash") val infoHash: String,
    val trackers: List<String>,
)

@Serializable
internal data class NativeTrackerAnnounceDetail(
    val url: String = "",
    val ok: Boolean = false,
    val peers: Int = 0,
    val error: String? = null,
)

@Serializable
internal data class NativeReannounceResponse(
    @SerialName("info_hash") val infoHash: String = "",
    @SerialName("peers_found") val peersFound: Int = 0,
    @SerialName("trackers_checked") val trackersChecked: Int = 0,
    @SerialName("trackers_succeeded") val trackersSucceeded: Int = 0,
    val message: String = "",
    val details: List<NativeTrackerAnnounceDetail> = emptyList(),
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
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    val finished: Boolean = false,
    val live: RqbitLiveStats? = null,
)

@Serializable
internal data class RqbitLiveStats(
    val snapshot: RqbitSnapshot = RqbitSnapshot(),
    @SerialName("download_speed") val downloadSpeed: RqbitSpeed = RqbitSpeed(),
    @SerialName("upload_speed") val uploadSpeed: RqbitSpeed = RqbitSpeed(),
    @SerialName("time_remaining") val timeRemaining: RqbitTimeRemaining? = null,
)

@Serializable
internal data class RqbitTimeRemaining(
    @SerialName("human_readable") val humanReadable: String? = null,
)

@Serializable
internal data class RqbitSnapshot(
    @SerialName("fetched_bytes") val fetchedBytes: Long = 0L,
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("downloaded_and_checked_pieces") val checkedPieces: Int = 0,
    @SerialName("peer_stats") val peerStats: RqbitPeerStats = RqbitPeerStats(),
)

@Serializable
internal data class RqbitPeerStats(
    val live: Int = 0,
    @SerialName("live_seeders") val liveSeeders: Int = 0,
    val connecting: Int = 0,
    val queued: Int = 0,
    val dead: Int = 0,
    val seen: Int = 0,
)

@Serializable
internal data class RqbitPeerStatsResponse(
    val peers: Map<String, RqbitPeerDetail> = emptyMap(),
)

@Serializable
internal data class RqbitPeerDetail(
    val state: String = "",
    @SerialName("conn_kind") val connKind: String = "",
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("is_seeder") val isSeeder: Boolean = false,
    @SerialName("have_pieces") val havePieces: Int = 0,
    @SerialName("total_pieces") val totalPieces: Int = 0,
    val counters: RqbitPeerCounters = RqbitPeerCounters(),
)

@Serializable
internal data class RqbitPeerCounters(
    @SerialName("fetched_bytes") val fetchedBytes: Long = 0L,
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("downloaded_and_checked_pieces") val checkedPieces: Int = 0,
    val errors: Int = 0,
)

@Serializable
internal data class RqbitSpeed(
    val mbps: Double = 0.0,
)
