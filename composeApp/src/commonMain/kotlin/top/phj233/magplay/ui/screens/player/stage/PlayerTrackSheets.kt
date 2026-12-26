package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.ui.player.MediaTrackInfo
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 音轨切换内容。
 */
@Composable
internal fun PlayerAudioContent(
    audioTracks: List<MediaTrackInfo>,
    onSelectAudio: (MediaTrackInfo) -> Unit,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (audioTracks.isEmpty()) {
            Text(
                text = "暂未检测到可切换音轨。",
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.padding(4.dp),
            )
        } else {
            audioTracks.forEach { track ->
                PlayerOverlayOptionRow(
                    title = track.label,
                    subtitle = if (track.isSupported) "系统解码器支持" else "可能缺少对应音频解码器（如 DTS/EAC3）",
                    selected = track.isSelected,
                    onClick = {
                        onSelectAudio(track)
                        onDone()
                    },
                )
            }
        }
    }
}

/**
 * 播放倍速选择内容。
 */
@Composable
internal fun PlayerSpeedContent(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayerConfig.playbackSpeedOptions.forEach { speed ->
            val selected = abs(currentSpeed - speed) < 0.05f
            val label = if (speed == 1.0f) "1.0x（正常）" else "${speed}x"
            PlayerOverlayOptionRow(
                title = label,
                selected = selected,
                onClick = {
                    onSelectSpeed(speed)
                    onDone()
                },
            )
        }
    }
}

/**
 * 选集切换内容。
 */
@Composable
internal fun PlayerEpisodesContent(
    episodes: List<TorrentFileInfo>,
    currentFileIndex: Int,
    onSelectEpisode: (TorrentFileInfo) -> Unit,
    onDone: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        episodes.forEach { video ->
            val active = video.index == currentFileIndex
            PlayerOverlayOptionRow(
                title = video.name,
                subtitle = if (active) "正在播放 · ${FormatUtils.formatBytes(video.size)}" else FormatUtils.formatBytes(video.size),
                selected = active,
                onClick = {
                    if (!active) onSelectEpisode(video)
                    onDone()
                },
            )
        }
    }
}
