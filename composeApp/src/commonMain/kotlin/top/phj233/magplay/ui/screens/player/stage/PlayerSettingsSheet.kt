package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.player.PlayerResizeMode
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_aspect_ratio
import top.phj233.magplay.generated.resources.player_gestures_and_preview
import top.phj233.magplay.generated.resources.player_opt_auto_hide
import top.phj233.magplay.generated.resources.player_opt_double_tap_seek
import top.phj233.magplay.generated.resources.player_opt_horizontal_seek
import top.phj233.magplay.generated.resources.player_opt_seek_preview
import top.phj233.magplay.generated.resources.player_opt_seek_sensitivity
import top.phj233.magplay.generated.resources.player_opt_subtitle_row_count
import top.phj233.magplay.generated.resources.player_opt_subtitle_row_off
import top.phj233.magplay.generated.resources.player_opt_subtitle_row_title
import top.phj233.magplay.generated.resources.player_opt_vertical_gestures
import top.phj233.magplay.generated.resources.player_sec_per_screen
import top.phj233.magplay.generated.resources.player_seconds

/**
 * 播放器快捷设置内容（画面比例、手势、缩略图预览与字幕跳转）。
 */
@Composable
internal fun PlayerSettingsContent(
    resizeMode: PlayerResizeMode,
    subtitleCount: Int,
    isTextTrackDisabled: Boolean,
    playerConfig: PlayerConfig,
    onSelectResizeMode: (PlayerResizeMode) -> Unit,
    onOpenSubtitles: () -> Unit,
    onUpdateConfig: ((PlayerConfig) -> PlayerConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.player_aspect_ratio),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(start = 2.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerResizeMode.entries.forEach { mode ->
                PlayerOverlayPill(
                    text = mode.label(),
                    highlighted = resizeMode == mode,
                    onClick = { onSelectResizeMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Text(
            text = stringResource(Res.string.player_gestures_and_preview),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )
        PlayerOverlayToggleRow(
            title = stringResource(Res.string.player_opt_horizontal_seek),
            checked = playerConfig.enableHorizontalSeekGesture,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableHorizontalSeekGesture = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = stringResource(Res.string.player_opt_vertical_gestures),
            checked = playerConfig.enableVerticalGestures,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableVerticalGestures = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = stringResource(Res.string.player_opt_seek_preview),
            checked = playerConfig.enableSeekPreviewThumbnail,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableSeekPreviewThumbnail = enabled) }
            },
        )
        PlayerOverlaySliderRow(
            title = stringResource(Res.string.player_opt_auto_hide),
            valueText = stringResource(Res.string.player_seconds, playerConfig.autoHideDelaySec),
            value = playerConfig.autoHideDelaySec,
            valueRange = 2..10,
            onValueChange = { sec -> onUpdateConfig { it.copy(autoHideDelaySec = sec) } },
        )
        PlayerOverlaySliderRow(
            title = stringResource(Res.string.player_opt_seek_sensitivity),
            valueText = stringResource(Res.string.player_sec_per_screen, playerConfig.horizontalSeekSecondsPerScreen),
            value = playerConfig.horizontalSeekSecondsPerScreen,
            valueRange = 30..300,
            step = 15,
            onValueChange = { sec -> onUpdateConfig { it.copy(horizontalSeekSecondsPerScreen = sec) } },
        )
        PlayerOverlaySliderRow(
            title = stringResource(Res.string.player_opt_double_tap_seek),
            valueText = stringResource(Res.string.player_seconds, playerConfig.doubleTapSeekSec),
            value = playerConfig.doubleTapSeekSec,
            valueRange = 5..30,
            step = 5,
            onValueChange = { sec -> onUpdateConfig { it.copy(doubleTapSeekSec = sec) } },
        )
        PlayerOverlayOptionRow(
            title = stringResource(Res.string.player_opt_subtitle_row_title),
            subtitle = if (isTextTrackDisabled) stringResource(Res.string.player_opt_subtitle_row_off) else stringResource(Res.string.player_opt_subtitle_row_count, subtitleCount),
            selected = false,
            onClick = onOpenSubtitles,
        )
    }
}
