package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_unlimited
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassIntSliderRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.generated.resources.common_default
import top.phj233.magplay.generated.resources.engine_badge_hot_reload
import top.phj233.magplay.generated.resources.engine_badge_instant
import top.phj233.magplay.generated.resources.engine_concurrency_section
import top.phj233.magplay.generated.resources.engine_concurrent_init_summary
import top.phj233.magplay.generated.resources.engine_concurrent_init_title
import top.phj233.magplay.generated.resources.engine_download_limit_summary
import top.phj233.magplay.generated.resources.engine_download_limit_title
import top.phj233.magplay.generated.resources.engine_io_threads_summary
import top.phj233.magplay.generated.resources.engine_io_threads_title
import top.phj233.magplay.generated.resources.engine_limits_section
import top.phj233.magplay.generated.resources.engine_peer_count_value
import top.phj233.magplay.generated.resources.engine_peer_limit_summary
import top.phj233.magplay.generated.resources.engine_peer_limit_title
import top.phj233.magplay.generated.resources.engine_request_window_summary
import top.phj233.magplay.generated.resources.engine_request_window_title
import top.phj233.magplay.generated.resources.engine_threads_section
import top.phj233.magplay.generated.resources.engine_threads_value
import top.phj233.magplay.generated.resources.engine_upload_limit_summary
import top.phj233.magplay.generated.resources.engine_upload_limit_title

/**
 * 全局传输限速分组（运行时热生效，不中断下载与播放）。
 */
@Composable
internal fun EngineLimitsSection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
) {
    val successColor = MagPlayPalette.success(isDark)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.engine_limits_section),
            trailing = { GlassBadge(text = stringResource(Res.string.engine_badge_instant), tint = successColor) },
        )
        GlassGroup(isDark = isDark) {
            GlassIntSliderRow(
                title = stringResource(Res.string.engine_download_limit_title),
                summary = stringResource(Res.string.engine_download_limit_summary),
                valueText = formatLimitKBps(config.downloadLimitKBps),
                value = config.downloadLimitKBps,
                valueRange = 0..51200,
                step = 512,
                accent = successColor,
                onValueChange = { next ->
                    onUpdate(true) { it.copy(downloadLimitKBps = next) }
                },
            )
            GlassInsetDivider(isDark)
            GlassIntSliderRow(
                title = stringResource(Res.string.engine_upload_limit_title),
                summary = stringResource(Res.string.engine_upload_limit_summary),
                valueText = formatLimitKBps(config.uploadLimitKBps),
                value = config.uploadLimitKBps,
                valueRange = 0..20480,
                step = 256,
                accent = successColor,
                onValueChange = { next ->
                    onUpdate(true) { it.copy(uploadLimitKBps = next) }
                },
            )
        }
    }
}

/**
 * 并发连接数、流水线窗口与磁盘读写线程分组。
 */
@Composable
internal fun EngineConcurrencyAndThreadsSection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    accent: Color,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSectionHeader(
                title = stringResource(Res.string.engine_concurrency_section),
                trailing = { GlassBadge(text = stringResource(Res.string.engine_badge_hot_reload), tint = accent) },
            )
            GlassGroup(isDark = isDark) {
                GlassIntSliderRow(
                    title = stringResource(Res.string.engine_peer_limit_title),
                    summary = stringResource(Res.string.engine_peer_limit_summary),
                    valueText = stringResource(Res.string.engine_peer_count_value, config.peerLimit),
                    value = config.peerLimit,
                    valueRange = 16..256,
                    step = 8,
                    accent = accent,
                    onValueChange = { next ->
                        onUpdate(false) { it.copy(presetIndex = 4, peerLimit = next) }
                    },
                )
                GlassInsetDivider(isDark)
                GlassIntSliderRow(
                    title = stringResource(Res.string.engine_request_window_title),
                    summary = stringResource(Res.string.engine_request_window_summary),
                    valueText = "${config.maxRequestWindow}",
                    value = config.maxRequestWindow,
                    valueRange = 16..512,
                    step = 16,
                    accent = accent,
                    onValueChange = { next ->
                        onUpdate(false) { it.copy(presetIndex = 4, maxRequestWindow = next) }
                    },
                )
                GlassInsetDivider(isDark)
                GlassIntSliderRow(
                    title = stringResource(Res.string.engine_concurrent_init_title),
                    summary = stringResource(Res.string.engine_concurrent_init_summary),
                    valueText = stringResource(Res.string.engine_peer_count_value, config.concurrentInitLimit),
                    value = config.concurrentInitLimit,
                    valueRange = 1..16,
                    step = 1,
                    accent = accent,
                    onValueChange = { next ->
                        onUpdate(false) { it.copy(presetIndex = 4, concurrentInitLimit = next) }
                    },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSectionHeader(
                title = stringResource(Res.string.engine_threads_section),
                trailing = { GlassBadge(text = stringResource(Res.string.engine_badge_hot_reload), tint = accent) },
            )
            GlassGroup(isDark = isDark) {
                GlassIntSliderRow(
                    title = stringResource(Res.string.engine_io_threads_title),
                    summary = stringResource(Res.string.engine_io_threads_summary),
                    valueText = if (config.blockingWorkerThreads == 0) {
                        stringResource(Res.string.common_default)
                    } else {
                        stringResource(Res.string.engine_threads_value, config.blockingWorkerThreads)
                    },
                    value = config.blockingWorkerThreads,
                    valueRange = 0..32,
                    step = 2,
                    accent = accent,
                    onValueChange = { next ->
                        onUpdate(false) { it.copy(presetIndex = 4, blockingWorkerThreads = next) }
                    },
                )
            }
        }
    }
}

@Composable
private fun formatLimitKBps(kbps: Int): String = when {
    kbps <= 0 -> stringResource(Res.string.common_unlimited)
    kbps >= 1024 -> {
        val mb = ((kbps / 1024.0) * 10.0).roundToInt() / 10.0
        "$mb MB/s"
    }
    else -> "$kbps KB/s"
}
