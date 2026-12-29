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
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_empty_hint
import top.phj233.magplay.generated.resources.player_audio_supported
import top.phj233.magplay.generated.resources.player_audio_unsupported
import top.phj233.magplay.generated.resources.player_playing_prefix
import top.phj233.magplay.generated.resources.player_speed_normal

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
                text = stringResource(Res.string.player_audio_empty_hint),
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.padding(4.dp),
            )
        } else {
            audioTracks.forEach { track ->
                PlayerOverlayOptionRow(
                    title = track.label,
                    subtitle = if (track.isSupported) stringResource(Res.string.player_audio_supported) else stringResource(Res.string.player_audio_unsupported),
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
            val label = if (speed == 1.0f) stringResource(Res.string.player_speed_normal) else "${speed}x"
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
                subtitle = if (active) stringResource(Res.string.player_playing_prefix, FormatUtils.formatBytes(video.size)) else FormatUtils.formatBytes(video.size),
                selected = active,
                onClick = {
                    if (!active) onSelectEpisode(video)
                    onDone()
                },
            )
        }
    }
}
