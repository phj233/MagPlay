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
            text = "画面比例",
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
                    text = mode.label,
                    highlighted = resizeMode == mode,
                    onClick = { onSelectResizeMode(mode) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Text(
            text = "手势与预览",
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )
        PlayerOverlayToggleRow(
            title = "水平滑动调整进度",
            checked = playerConfig.enableHorizontalSeekGesture,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableHorizontalSeekGesture = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = "垂直滑调亮度与音量",
            checked = playerConfig.enableVerticalGestures,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableVerticalGestures = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = "进度条缩略图预览",
            checked = playerConfig.enableSeekPreviewThumbnail,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(enableSeekPreviewThumbnail = enabled) }
            },
        )
        PlayerOverlaySliderRow(
            title = "控制栏自动隐藏",
            valueText = "${playerConfig.autoHideDelaySec} 秒",
            value = playerConfig.autoHideDelaySec,
            valueRange = 2..10,
            onValueChange = { sec -> onUpdateConfig { it.copy(autoHideDelaySec = sec) } },
        )
        PlayerOverlaySliderRow(
            title = "横滑灵敏度",
            valueText = "${playerConfig.horizontalSeekSecondsPerScreen} 秒/屏",
            value = playerConfig.horizontalSeekSecondsPerScreen,
            valueRange = 30..300,
            step = 15,
            onValueChange = { sec -> onUpdateConfig { it.copy(horizontalSeekSecondsPerScreen = sec) } },
        )
        PlayerOverlaySliderRow(
            title = "双击快进 / 快退",
            valueText = "${playerConfig.doubleTapSeekSec} 秒",
            value = playerConfig.doubleTapSeekSec,
            valueRange = 5..30,
            step = 5,
            onValueChange = { sec -> onUpdateConfig { it.copy(doubleTapSeekSec = sec) } },
        )
        PlayerOverlayOptionRow(
            title = "字幕轨与中文样式",
            subtitle = if (isTextTrackDisabled) "字幕已关闭" else "已检测到 $subtitleCount 条内嵌字幕",
            selected = false,
            onClick = onOpenSubtitles,
        )
    }
}
