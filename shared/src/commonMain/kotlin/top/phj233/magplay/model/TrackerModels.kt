package top.phj233.magplay.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackerStatus {
    UNKNOWN,
    WORKING,
    FAILED,
}

@Serializable
data class TrackerEntry(
    val url: String,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val status: TrackerStatus = TrackerStatus.UNKNOWN,
    val lastPeers: Int = 0,
    val lastError: String? = null,
)

@Serializable
data class TrackerAnnounceStatus(
    val url: String,
    val ok: Boolean,
    val peers: Int = 0,
    val error: String? = null,
)

object DefaultTrackers {
    const val BEST_TRACKERS_URL =
        "https://cdn.jsdmirror.com/gh/XIU2/TrackersListCollection/best.txt"

    val builtIn: List<String> = listOf(
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://open.tracker.cl:1337/announce",
        "udp://tracker.openbittorrent.com:6969/announce",
        "http://tracker.openbittorrent.com:80/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://open.stealth.si:80/announce",
    )
}
