package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.player.MediaTrackInfo
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_subtitle_bg_summary
import top.phj233.magplay.generated.resources.player_subtitle_bg_title
import top.phj233.magplay.generated.resources.player_subtitle_disable_current
import top.phj233.magplay.generated.resources.player_subtitle_disable_hide
import top.phj233.magplay.generated.resources.player_subtitle_disable_title
import top.phj233.magplay.generated.resources.player_subtitle_empty_hint
import top.phj233.magplay.generated.resources.player_subtitle_ignore_ass_summary
import top.phj233.magplay.generated.resources.player_subtitle_ignore_ass_title
import top.phj233.magplay.generated.resources.player_subtitle_scale_title
import top.phj233.magplay.generated.resources.player_subtitle_style_section
import top.phj233.magplay.generated.resources.player_subtitle_tap_to_switch
import top.phj233.magplay.generated.resources.player_subtitle_unsupported_hint

/**
 * 字幕轨选择与中文字幕渲染样式调节内容（复用于全屏右侧面板与小窗暗色弹层）。
 */
@Composable
internal fun PlayerSubtitleContent(
    textTracks: List<MediaTrackInfo>,
    isTextTrackDisabled: Boolean,
    playerConfig: PlayerConfig,
    onSelectSubtitle: (MediaTrackInfo?) -> Unit,
    onUpdateConfig: ((PlayerConfig) -> PlayerConfig) -> Unit,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayerOverlayOptionRow(
            title = stringResource(Res.string.player_subtitle_disable_title),
            subtitle = if (isTextTrackDisabled) stringResource(Res.string.player_subtitle_disable_current) else stringResource(Res.string.player_subtitle_disable_hide),
            selected = isTextTrackDisabled,
            onClick = {
                onSelectSubtitle(null)
                onDone()
            },
        )
        if (textTracks.isEmpty()) {
            Text(
                text = stringResource(Res.string.player_subtitle_empty_hint),
                style = MiuixTheme.textStyles.footnote2,
                color = Color.White.copy(alpha = 0.62f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        } else {
            textTracks.forEach { track ->
                PlayerOverlayOptionRow(
                    title = track.label,
                    subtitle = if (track.isSupported) stringResource(Res.string.player_subtitle_tap_to_switch) else stringResource(Res.string.player_subtitle_unsupported_hint),
                    selected = track.isSelected && !isTextTrackDisabled,
                    onClick = {
                        onSelectSubtitle(track)
                        onDone()
                    },
                )
            }
        }

        Text(
            text = stringResource(Res.string.player_subtitle_style_section),
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )
        PlayerOverlayToggleRow(
            title = stringResource(Res.string.player_subtitle_ignore_ass_title),
            subtitle = stringResource(Res.string.player_subtitle_ignore_ass_summary),
            checked = playerConfig.subtitleIgnoreEmbeddedStyles,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(subtitleIgnoreEmbeddedStyles = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = stringResource(Res.string.player_subtitle_bg_title),
            subtitle = stringResource(Res.string.player_subtitle_bg_summary),
            checked = playerConfig.subtitleShowBackground,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(subtitleShowBackground = enabled) }
            },
        )
        PlayerOverlaySliderRow(
            title = stringResource(Res.string.player_subtitle_scale_title),
            valueText = "${playerConfig.subtitleScalePercent}%",
            value = playerConfig.subtitleScalePercent,
            valueRange = 70..160,
            step = 5,
            onValueChange = { pct -> onUpdateConfig { it.copy(subtitleScalePercent = pct) } },
        )
    }
}
