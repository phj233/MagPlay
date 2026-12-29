package top.phj233.magplay.i18n

/**
 * `shared` 模块（无 Compose 依赖）所需的最小错误与状态文案接口。
 * 正式翻译唯一真源位于 `composeApp/src/commonMain/composeResources/values/strings.xml`（及 `values-zh`）。
 */
data class CoreStrings(
    val unknownClient: String = "Unknown Client",
    val errInvalidTrackerUrl: String = "Please enter a valid http:// or https:// TrackerList URL",
    val errInvalidMagnetUri: String = "Please enter a valid magnet: link",
    val errMissingInfoHash: String = "Magnet link is missing a valid info hash (xt)",
    val errEngineNotStarted: String = "Torrent engine is not running",
    val errEngineStartNativeFailed: String = "Failed to start libtorrent engine",
    val errTrackerReannounceFailed: String = "Tracker announce failed",
    val errReadPieceMapFailedTpl: String = "Failed to read piece bitmap (%1\$d)",
    val errEngineHttpFailedTpl: String = "Engine request failed (%1\$d): %2\$s",
    val errDeleteFilesRemainTpl: String = "%1\$d file(s) could not be deleted (%2\$s)",
    val msgProbeCompletedTpl: String = "Probe completed (%1\$d/%2\$d reachable)",
    val msgReannounceTriggeredTpl: String = "Re-announced (%1\$d/%2\$d)",
) {
    fun errReadPieceMapFailed(code: Int): String =
        errReadPieceMapFailedTpl.replace("%1\$d", code.toString())

    fun errEngineHttpFailed(code: Int, detail: String): String =
        errEngineHttpFailedTpl.replace("%1\$d", code.toString()).replace("%2\$s", detail)

    fun errDeleteFilesRemain(count: Int, sample: String): String =
        errDeleteFilesRemainTpl.replace("%1\$d", count.toString()).replace("%2\$s", sample)

    fun msgProbeCompleted(succeeded: Int, total: Int): String =
        msgProbeCompletedTpl.replace("%1\$d", succeeded.toString()).replace("%2\$d", total.toString())

    fun msgReannounceTriggered(succeeded: Int, checked: Int): String =
        msgReannounceTriggeredTpl.replace("%1\$d", succeeded.toString()).replace("%2\$d", checked.toString())
}
