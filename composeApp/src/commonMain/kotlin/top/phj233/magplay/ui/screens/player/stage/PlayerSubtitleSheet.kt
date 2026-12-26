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
            title = "关闭字幕",
            subtitle = if (isTextTrackDisabled) "当前已关闭" else "隐藏所有内嵌字幕",
            selected = isTextTrackDisabled,
            onClick = {
                onSelectSubtitle(null)
                onDone()
            },
        )
        if (textTracks.isEmpty()) {
            Text(
                text = "未检测到内嵌字幕轨（MKV 软字幕需等待索引加载完成）。",
                style = MiuixTheme.textStyles.footnote2,
                color = Color.White.copy(alpha = 0.62f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        } else {
            textTracks.forEach { track ->
                PlayerOverlayOptionRow(
                    title = track.label,
                    subtitle = if (track.isSupported) "点击切换" else "当前内核可能不完全支持此格式",
                    selected = track.isSelected && !isTextTrackDisabled,
                    onClick = {
                        onSelectSubtitle(track)
                        onDone()
                    },
                )
            }
        }

        Text(
            text = "字幕样式优化",
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )
        PlayerOverlayToggleRow(
            title = "忽略内嵌 ASS 异常样式",
            subtitle = "强制系统 CJK 字体回退，避免中文方块或字号异常",
            checked = playerConfig.subtitleIgnoreEmbeddedStyles,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(subtitleIgnoreEmbeddedStyles = enabled) }
            },
        )
        PlayerOverlayToggleRow(
            title = "字幕半透明底衬",
            subtitle = "在亮画面上增强中文字幕识别度",
            checked = playerConfig.subtitleShowBackground,
            onCheckedChange = { enabled ->
                onUpdateConfig { it.copy(subtitleShowBackground = enabled) }
            },
        )
        PlayerOverlaySliderRow(
            title = "字幕字号缩放",
            valueText = "${playerConfig.subtitleScalePercent}%",
            value = playerConfig.subtitleScalePercent,
            valueRange = 70..160,
            step = 5,
            onValueChange = { pct -> onUpdateConfig { it.copy(subtitleScalePercent = pct) } },
        )
    }
}
