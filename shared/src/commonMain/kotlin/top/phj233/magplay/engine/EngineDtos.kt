package top.phj233.magplay.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.phj233.magplay.model.TrackerAnnounceStatus

/**
 * 播放页上报给内置 MCP 服务的状态快照 DTO（跨平台复用，避免 UI 层手拼 JSON）。
 */
@Serializable
data class PlayerStatePayload(
    @SerialName("info_hash") val infoHash: String,
    @SerialName("file_index") val fileIndex: Int,
    val title: String,
    @SerialName("is_playing") val isPlaying: Boolean,
    @SerialName("is_buffering") val isBuffering: Boolean,
    @SerialName("position_ms") val positionMs: Long,
    @SerialName("duration_ms") val durationMs: Long,
    @SerialName("buffered_position_ms") val bufferedPositionMs: Long,
    @SerialName("playback_speed") val playbackSpeed: Float,
    @SerialName("video_width") val videoWidth: Int,
    @SerialName("video_height") val videoHeight: Int,
    @SerialName("error_message") val errorMessage: String? = null,
)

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
    @SerialName("enable_natpmp") val enableNatPmp: Boolean? = null,
    @SerialName("enable_encryption") val enableEncryption: Boolean? = null,
    @SerialName("enable_webtorrent") val enableWebtorrent: Boolean? = null,
    @SerialName("enable_dht_aggressive") val enableDhtAggressive: Boolean? = null,
    @SerialName("enable_anti_leech") val enableAntiLeech: Boolean? = null,
    @SerialName("enable_mcp") val enableMcp: Boolean? = null,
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
internal data class NativeReannounceResponse(
    @SerialName("info_hash") val infoHash: String = "",
    @SerialName("peers_found") val peersFound: Int = 0,
    @SerialName("trackers_checked") val trackersChecked: Int = 0,
    @SerialName("trackers_succeeded") val trackersSucceeded: Int = 0,
    val message: String = "",
    // 直接复用领域模型 TrackerAnnounceStatus，消除重复 DTO 与二次 map 分配
    val details: List<TrackerAnnounceStatus> = emptyList(),
    val ok: Boolean = true,
    val error: String? = null,
)

@Serializable
internal data class EngineTorrentList(
    val torrents: List<EngineTorrentDetails> = emptyList(),
)

@Serializable
internal data class EngineAddResponse(
    val id: Int? = null,
    val details: EngineTorrentDetails,
    @SerialName("output_folder") val outputFolder: String = "",
    @SerialName("seen_peers") val seenPeers: List<String>? = null,
)

@Serializable
internal data class EngineTorrentDetails(
    val id: Int? = null,
    @SerialName("info_hash") val infoHash: String,
    val name: String? = null,
    @SerialName("output_folder") val outputFolder: String = "",
    val files: List<EngineFileDetails>? = null,
    val stats: EngineTorrentStats? = null,
)

@Serializable
internal data class EngineFileDetails(
    val name: String,
    val components: List<String> = emptyList(),
    val length: Long = 0L,
    val included: Boolean = true,
)

@Serializable
internal data class EngineTorrentStats(
    val state: String = "initializing",
    val error: String? = null,
    @SerialName("progress_bytes") val progressBytes: Long = 0L,
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    val finished: Boolean = false,
    val live: EngineLiveStats? = null,
)

@Serializable
internal data class EngineLiveStats(
    val snapshot: EngineSnapshot = EngineSnapshot(),
    @SerialName("download_speed") val downloadSpeed: EngineSpeed = EngineSpeed(),
    @SerialName("upload_speed") val uploadSpeed: EngineSpeed = EngineSpeed(),
    @SerialName("time_remaining") val timeRemaining: EngineTimeRemaining? = null,
)

@Serializable
internal data class EngineTimeRemaining(
    @SerialName("human_readable") val humanReadable: String? = null,
)

@Serializable
internal data class EngineSnapshot(
    @SerialName("fetched_bytes") val fetchedBytes: Long = 0L,
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("downloaded_and_checked_pieces") val checkedPieces: Int = 0,
    @SerialName("peer_stats") val peerStats: EnginePeerStats = EnginePeerStats(),
)

@Serializable
internal data class EnginePeerStats(
    val live: Int = 0,
    @SerialName("live_seeders") val liveSeeders: Int = 0,
    val connecting: Int = 0,
    val queued: Int = 0,
    val dead: Int = 0,
    val seen: Int = 0,
)

@Serializable
internal data class EnginePeerStatsResponse(
    val peers: Map<String, EnginePeerDetail> = emptyMap(),
)

@Serializable
internal data class EnginePeerDetail(
    val state: String = "",
    @SerialName("conn_kind") val connKind: String = "",
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("is_seeder") val isSeeder: Boolean = false,
    @SerialName("have_pieces") val havePieces: Int = 0,
    @SerialName("total_pieces") val totalPieces: Int = 0,
    @SerialName("i_am_choked") val isChoked: Boolean = false,
    @SerialName("inflight_requests") val inflightRequests: Int = 0,
    val counters: EnginePeerCounters = EnginePeerCounters(),
)

@Serializable
internal data class EnginePeerCounters(
    @SerialName("fetched_bytes") val fetchedBytes: Long = 0L,
    @SerialName("uploaded_bytes") val uploadedBytes: Long = 0L,
    @SerialName("downloaded_and_checked_pieces") val checkedPieces: Int = 0,
    val errors: Int = 0,
)

@Serializable
internal data class EngineSpeed(
    val mbps: Double = 0.0,
)
