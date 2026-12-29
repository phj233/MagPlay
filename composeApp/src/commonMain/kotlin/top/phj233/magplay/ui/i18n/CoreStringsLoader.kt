package top.phj233.magplay.ui.i18n

import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.getString
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_unknown_client
import top.phj233.magplay.generated.resources.err_delete_files_remain
import top.phj233.magplay.generated.resources.err_engine_http_failed
import top.phj233.magplay.generated.resources.err_engine_not_started
import top.phj233.magplay.generated.resources.err_engine_start_native_failed
import top.phj233.magplay.generated.resources.err_invalid_magnet_uri
import top.phj233.magplay.generated.resources.err_invalid_tracker_url
import top.phj233.magplay.generated.resources.err_missing_info_hash
import top.phj233.magplay.generated.resources.err_read_piece_map_failed
import top.phj233.magplay.generated.resources.err_tracker_reannounce_failed
import top.phj233.magplay.generated.resources.msg_probe_completed
import top.phj233.magplay.generated.resources.msg_reannounce_triggered
import top.phj233.magplay.i18n.CoreStrings

/**
 * 从官方 `composeResources` XML 加载 `shared` 层所需的 12 条核心错误/状态文案。
 */
internal suspend fun loadCoreStrings(env: ResourceEnvironment): CoreStrings = CoreStrings(
    unknownClient = getString(env, Res.string.common_unknown_client),
    errInvalidTrackerUrl = getString(env, Res.string.err_invalid_tracker_url),
    errInvalidMagnetUri = getString(env, Res.string.err_invalid_magnet_uri),
    errMissingInfoHash = getString(env, Res.string.err_missing_info_hash),
    errEngineNotStarted = getString(env, Res.string.err_engine_not_started),
    errEngineStartNativeFailed = getString(env, Res.string.err_engine_start_native_failed),
    errTrackerReannounceFailed = getString(env, Res.string.err_tracker_reannounce_failed),
    errReadPieceMapFailedTpl = getString(env, Res.string.err_read_piece_map_failed),
    errEngineHttpFailedTpl = getString(env, Res.string.err_engine_http_failed),
    errDeleteFilesRemainTpl = getString(env, Res.string.err_delete_files_remain),
    msgProbeCompletedTpl = getString(env, Res.string.msg_probe_completed),
    msgReannounceTriggeredTpl = getString(env, Res.string.msg_reannounce_triggered),
)
