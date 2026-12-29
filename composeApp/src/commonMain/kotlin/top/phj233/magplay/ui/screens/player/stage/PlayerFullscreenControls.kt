package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_label
import top.phj233.magplay.generated.resources.player_buffering
import top.phj233.magplay.generated.resources.player_episodes_label
import top.phj233.magplay.generated.resources.player_exit_fullscreen
import top.phj233.magplay.generated.resources.player_lock_screen
import top.phj233.magplay.generated.resources.player_next_episode
import top.phj233.magplay.generated.resources.player_pause
import top.phj233.magplay.generated.resources.player_play
import top.phj233.magplay.generated.resources.player_resize_content_desc
import top.phj233.magplay.generated.resources.player_settings_content_desc
import top.phj233.magplay.generated.resources.player_subtitle_off
import top.phj233.magplay.generated.resources.player_subtitle_on
import top.phj233.magplay.generated.resources.player_unlock_screen

/**
 * 参考 Bilibili / Animeko 主流排列的全屏暗色通透玻璃控制层：
 * 统一使用深烟玻璃材质，避免在浅色外观或无 Backdrop 时出现突兀的灰白色按钮。
 */
@Composable
internal fun PlayerFullscreenControls(
    title: String,
    downSpeedText: String,
    peerCount: Int,
    hasNextEpisode: Boolean,
    isLocked: Boolean,
    snapshot: PlayerUiSnapshot,
    controller: PlayerController?,
    isDraggingSeek: Boolean,
    displayFraction: Float,
    displayPosMs: Long,
    bufferedFraction: Float,
    previewFrame: ImageBitmap?,
    previewEnabled: Boolean,
    onBack: () -> Unit,
    onToggleLock: () -> Unit,
    onCycleResizeMode: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenAudioTracks: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenEpisodes: () -> Unit,
    onOpenMore: () -> Unit,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    onInteract: () -> Unit,
) {
    val speedLabel = remember(snapshot.playbackSpeed) {
        if (abs(snapshot.playbackSpeed - snapshot.playbackSpeed.toInt()) < 0.01f) {
            "${snapshot.playbackSpeed.toInt()}.0x"
        } else {
            "${snapshot.playbackSpeed}x"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (!isLocked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent)),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))),
                    ),
            )

            // 顶部栏
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlayerOverlayIconButton(
                    size = 38.dp,
                    onClick = {
                        onInteract()
                        onBack()
                    },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                        contentDescription = stringResource(Res.string.player_exit_fullscreen),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (snapshot.isBuffering) append("${stringResource(Res.string.player_buffering, downSpeedText)}  ")
                            else append("↓ $downSpeedText  ")
                            append("$peerCount Peers")
                            if (snapshot.videoWidth > 0 && snapshot.videoHeight > 0) {
                                append("  ${snapshot.videoWidth}×${snapshot.videoHeight}")
                            }
                        },
                        style = MiuixTheme.textStyles.footnote2,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                    )
                }

                if (controller != null) {
                    PlayerOverlayIconButton(
                        size = 38.dp,
                        onClick = {
                            onInteract()
                            onCycleResizeMode()
                        },
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.FitToScreen.toImageVector(),
                            contentDescription = stringResource(Res.string.player_resize_content_desc, snapshot.resizeMode.label()),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    PlayerOverlayIconButton(
                        size = 38.dp,
                        onClick = {
                            onInteract()
                            onOpenMore()
                        },
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.More.toImageVector(),
                            contentDescription = stringResource(Res.string.player_settings_content_desc),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // 左侧居中锁屏 / 解锁按钮
        PlayerOverlayIconButton(
            size = 42.dp,
            highlighted = isLocked,
            onClick = {
                onToggleLock()
                onInteract()
            },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .safeDrawingPadding()
                .padding(start = 18.dp),
        ) {
            Icon(
                imageVector = if (isLocked) {
                    MiuixIcons.Symbol.Lock.toImageVector()
                } else {
                    MiuixIcons.Symbol.Unlock.toImageVector()
                },
                contentDescription = if (isLocked) stringResource(Res.string.player_unlock_screen) else stringResource(Res.string.player_lock_screen),
                tint = Color.White,
                modifier = Modifier.size(19.dp),
            )
        }

        // 底部栏（进度条 + 主流操作行）
        if (!isLocked) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (controller != null && snapshot.durationMs > 0L) {
                    PlayerSeekBar(
                        progress = displayFraction,
                        buffered = bufferedFraction,
                        durationMs = snapshot.durationMs,
                        accentColor = MagPlayPalette.accent(isDark = true),
                        isDragging = isDraggingSeek,
                        previewFrame = previewFrame,
                        previewEnabled = previewEnabled,
                        compact = false,
                        onSeekPreview = onSeekPreview,
                        onSeekCommit = onSeekCommit,
                        onSeekCancel = onSeekCancel,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (controller != null) {
                        PlayerOverlayIconButton(
                            size = 38.dp,
                            onClick = {
                                controller.togglePlayPause()
                                onInteract()
                            },
                        ) {
                            Icon(
                                imageVector = if (snapshot.isPlaying) {
                                    MiuixIcons.Symbol.Pause.toImageVector()
                                } else {
                                    MiuixIcons.Symbol.Play.toImageVector()
                                },
                                contentDescription = if (snapshot.isPlaying) stringResource(Res.string.player_pause) else stringResource(Res.string.player_play),
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    if (hasNextEpisode) {
                        PlayerOverlayIconButton(
                            size = 36.dp,
                            onClick = {
                                onInteract()
                                onNextEpisode()
                            },
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.JumpPrevious.toImageVector(),
                                contentDescription = stringResource(Res.string.player_next_episode),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (snapshot.durationMs > 0L) {
                        Text(
                            text = "${FormatUtils.formatDuration(displayPosMs)} / ${FormatUtils.formatDuration(snapshot.durationMs)}",
                            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (controller != null) {
                        PlayerOverlayPill(
                            text = if (snapshot.isTextTrackDisabled) stringResource(Res.string.player_subtitle_off) else stringResource(Res.string.player_subtitle_on),
                            highlighted = snapshot.textTracks.isNotEmpty() && !snapshot.isTextTrackDisabled,
                            onClick = {
                                onInteract()
                                onOpenSubtitles()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        )
                        if (snapshot.audioTracks.size > 1) {
                            PlayerOverlayPill(
                                text = stringResource(Res.string.player_audio_label),
                                highlighted = false,
                                onClick = {
                                    onInteract()
                                    onOpenAudioTracks()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Audio.toImageVector(),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp),
                                    )
                                },
                            )
                        }
                        PlayerOverlayPill(
                            text = speedLabel,
                            highlighted = abs(snapshot.playbackSpeed - 1f) > 0.05f,
                            onClick = {
                                onInteract()
                                onOpenSpeed()
                            },
                        )
                    }

                    if (hasNextEpisode) {
                        PlayerOverlayPill(
                            text = stringResource(Res.string.player_episodes_label),
                            highlighted = false,
                            onClick = {
                                onInteract()
                                onOpenEpisodes()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Playlist.toImageVector(),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                        )
                    }

                    PlayerOverlayIconButton(
                        size = 36.dp,
                        onClick = {
                            onInteract()
                            onBack()
                        },
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                            contentDescription = stringResource(Res.string.player_exit_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
