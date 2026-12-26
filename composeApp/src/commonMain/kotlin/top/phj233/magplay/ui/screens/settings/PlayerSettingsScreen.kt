package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassIntSliderRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 二级页面：播放器控制栏自动隐藏、手势灵敏度、进度条缩略图与字幕中文显示参数设置。
 */
@Composable
fun PlayerSettingsScreen(
    isDark: Boolean,
    config: PlayerConfig,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onUpdate: ((PlayerConfig) -> PlayerConfig) -> Unit,
    onReset: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val longPressIndex = PlayerConfig.longPressSpeedOptions
        .indexOfFirst { abs(it - config.longPressSpeed) < 0.05f }
        .takeIf { it >= 0 } ?: 1

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "界面与控制层")
                GlassGroup(isDark = isDark) {
                    GlassIntSliderRow(
                        title = "控制栏自动隐藏延迟",
                        summary = "播放中无操作后自动淡出全部覆盖控件，避免遮挡画面",
                        valueText = "${config.autoHideDelaySec} 秒",
                        value = config.autoHideDelaySec,
                        valueRange = 2..10,
                        accent = accent,
                        onValueChange = { sec -> onUpdate { it.copy(autoHideDelaySec = sec) } },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "进度条缩略图预览",
                        summary = "拖动进度条或横滑时在上方提取关键帧预览（未缓存区间自动降级为时间提示）",
                        checked = config.enableSeekPreviewThumbnail,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableSeekPreviewThumbnail = enabled) }
                        },
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "手势交互")
                GlassGroup(isDark = isDark) {
                    SwitchPreference(
                        title = "水平滑动屏幕更改时间",
                        summary = "在画面空白处左右拖动实时预览目标时间与偏移量",
                        checked = config.enableHorizontalSeekGesture,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableHorizontalSeekGesture = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "横滑灵敏度（滑满屏宽跨度）",
                        summary = "数值越小拖动越灵敏，越大越适合长影片微调",
                        valueText = "${config.horizontalSeekSecondsPerScreen} 秒",
                        value = config.horizontalSeekSecondsPerScreen,
                        valueRange = 30..300,
                        step = 15,
                        accent = accent,
                        onValueChange = { sec ->
                            onUpdate { it.copy(horizontalSeekSecondsPerScreen = sec) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "垂直滑动调节亮度与音量",
                        summary = "左侧上下滑动调亮度，右侧调节媒体音量（Android 端生效）",
                        checked = config.enableVerticalGestures,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableVerticalGestures = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "双击左右快进 / 快退",
                        valueText = "${config.doubleTapSeekSec} 秒",
                        value = config.doubleTapSeekSec,
                        valueRange = 5..30,
                        step = 5,
                        accent = accent,
                        onValueChange = { sec -> onUpdate { it.copy(doubleTapSeekSec = sec) } },
                    )
                    GlassInsetDivider(isDark)
                    GlassDropdownPreference(
                        title = "长按画面临时倍速",
                        items = PlayerConfig.longPressSpeedLabels,
                        selectedIndex = longPressIndex,
                        backdrop = pageBackdrop,
                        onSelectedIndexChange = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            val speed = PlayerConfig.longPressSpeedOptions[idx]
                            onUpdate { it.copy(longPressSpeed = speed) }
                        },
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "字幕与中文显示")
                GlassGroup(isDark = isDark) {
                    SwitchPreference(
                        title = "忽略内嵌 ASS/SSA 异常样式",
                        summary = "使用系统 CJK 字体回退与统一描边，避免缺失 Windows 字体名导致的中文方块或字号异常",
                        checked = config.subtitleIgnoreEmbeddedStyles,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(subtitleIgnoreEmbeddedStyles = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "字幕半透明暗色底衬",
                        summary = "在明亮画面下增强中文字幕识别度",
                        checked = config.subtitleShowBackground,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(subtitleShowBackground = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "字幕字号缩放",
                        valueText = "${config.subtitleScalePercent}%",
                        value = config.subtitleScalePercent,
                        valueRange = 70..160,
                        step = 5,
                        accent = accent,
                        onValueChange = { pct -> onUpdate { it.copy(subtitleScalePercent = pct) } },
                    )
                }
            }
        }

        item {
            SecondaryGlassButton(
                text = "恢复默认播放与手势参数",
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
