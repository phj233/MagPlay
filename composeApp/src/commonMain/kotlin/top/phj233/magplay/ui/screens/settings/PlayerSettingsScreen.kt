package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_seconds
import top.phj233.magplay.generated.resources.player_settings_auto_hide_summary
import top.phj233.magplay.generated.resources.player_settings_auto_hide_title
import top.phj233.magplay.generated.resources.player_settings_desktop_external_summary
import top.phj233.magplay.generated.resources.player_settings_desktop_external_title
import top.phj233.magplay.generated.resources.player_settings_desktop_section
import top.phj233.magplay.generated.resources.player_settings_double_tap_title
import top.phj233.magplay.generated.resources.player_settings_gestures_section
import top.phj233.magplay.generated.resources.player_settings_h_seek_summary
import top.phj233.magplay.generated.resources.player_settings_h_seek_title
import top.phj233.magplay.generated.resources.player_settings_h_sensitivity_summary
import top.phj233.magplay.generated.resources.player_settings_h_sensitivity_title
import top.phj233.magplay.generated.resources.player_settings_ignore_ass_summary
import top.phj233.magplay.generated.resources.player_settings_ignore_ass_title
import top.phj233.magplay.generated.resources.player_settings_long_press_speed_title
import top.phj233.magplay.generated.resources.player_settings_preview_summary
import top.phj233.magplay.generated.resources.player_settings_preview_title
import top.phj233.magplay.generated.resources.player_settings_reset_button
import top.phj233.magplay.generated.resources.player_settings_subtitle_bg_summary
import top.phj233.magplay.generated.resources.player_settings_subtitle_bg_title
import top.phj233.magplay.generated.resources.player_settings_subtitle_scale_title
import top.phj233.magplay.generated.resources.player_settings_subtitle_section
import top.phj233.magplay.generated.resources.player_settings_ui_section
import top.phj233.magplay.generated.resources.player_settings_v_gesture_summary
import top.phj233.magplay.generated.resources.player_settings_v_gesture_title
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.components.*
import top.phj233.magplay.ui.platform.rememberExternalPlayerAction
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.math.abs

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
    val externalPlayer = rememberExternalPlayerAction()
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
                GlassSectionHeader(title = stringResource(Res.string.player_settings_ui_section))
                GlassGroup(isDark = isDark) {
                    GlassIntSliderRow(
                        title = stringResource(Res.string.player_settings_auto_hide_title),
                        summary = stringResource(Res.string.player_settings_auto_hide_summary),
                        valueText = stringResource(Res.string.player_seconds, config.autoHideDelaySec),
                        value = config.autoHideDelaySec,
                        valueRange = 2..10,
                        accent = accent,
                        onValueChange = { sec -> onUpdate { it.copy(autoHideDelaySec = sec) } },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = stringResource(Res.string.player_settings_preview_title),
                        summary = stringResource(Res.string.player_settings_preview_summary),
                        checked = config.enableSeekPreviewThumbnail,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableSeekPreviewThumbnail = enabled) }
                        },
                    )
                }
            }
        }

        if (externalPlayer != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSectionHeader(title = stringResource(Res.string.player_settings_desktop_section))
                    GlassGroup(isDark = isDark) {
                        SwitchPreference(
                            title = stringResource(Res.string.player_settings_desktop_external_title),
                            summary = stringResource(
                                Res.string.player_settings_desktop_external_summary,
                                externalPlayer.playerName,
                            ),
                            checked = config.desktopPreferExternalPlayer,
                            onCheckedChange = { enabled ->
                                onUpdate { it.copy(desktopPreferExternalPlayer = enabled) }
                            },
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = stringResource(Res.string.player_settings_gestures_section))
                GlassGroup(isDark = isDark) {
                    SwitchPreference(
                        title = stringResource(Res.string.player_settings_h_seek_title),
                        summary = stringResource(Res.string.player_settings_h_seek_summary),
                        checked = config.enableHorizontalSeekGesture,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableHorizontalSeekGesture = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = stringResource(Res.string.player_settings_h_sensitivity_title),
                        summary = stringResource(Res.string.player_settings_h_sensitivity_summary),
                        valueText = stringResource(Res.string.player_seconds, config.horizontalSeekSecondsPerScreen),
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
                        title = stringResource(Res.string.player_settings_v_gesture_title),
                        summary = stringResource(Res.string.player_settings_v_gesture_summary),
                        checked = config.enableVerticalGestures,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(enableVerticalGestures = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = stringResource(Res.string.player_settings_double_tap_title),
                        valueText = stringResource(Res.string.player_seconds, config.doubleTapSeekSec),
                        value = config.doubleTapSeekSec,
                        valueRange = 5..30,
                        step = 5,
                        accent = accent,
                        onValueChange = { sec -> onUpdate { it.copy(doubleTapSeekSec = sec) } },
                    )
                    GlassInsetDivider(isDark)
                    GlassDropdownPreference(
                        title = stringResource(Res.string.player_settings_long_press_speed_title),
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
                GlassSectionHeader(title = stringResource(Res.string.player_settings_subtitle_section))
                GlassGroup(isDark = isDark) {
                    SwitchPreference(
                        title = stringResource(Res.string.player_settings_ignore_ass_title),
                        summary = stringResource(Res.string.player_settings_ignore_ass_summary),
                        checked = config.subtitleIgnoreEmbeddedStyles,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(subtitleIgnoreEmbeddedStyles = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = stringResource(Res.string.player_settings_subtitle_bg_title),
                        summary = stringResource(Res.string.player_settings_subtitle_bg_summary),
                        checked = config.subtitleShowBackground,
                        onCheckedChange = { enabled ->
                            onUpdate { it.copy(subtitleShowBackground = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = stringResource(Res.string.player_settings_subtitle_scale_title),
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
                text = stringResource(Res.string.player_settings_reset_button),
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
