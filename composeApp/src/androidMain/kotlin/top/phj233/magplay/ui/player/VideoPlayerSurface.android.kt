package top.phj233.magplay.ui.player

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.composeapp.R

private const val MAX_RETRY_ATTEMPTS = 4

@OptIn(UnstableApi::class)
@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val currentOnControllerReady by rememberUpdatedState(onControllerReady)
    var retryCount by remember(streamUrl) { mutableIntStateOf(0) }
    var pendingRetry by remember(streamUrl) { mutableIntStateOf(0) }

    val player = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            if (initialPositionMs > 0L) {
                seekTo(initialPositionMs)
            }
            playWhenReady = true
            prepare()
        }
    }

    val controller = remember(player) {
        object : PlayerController {
            override fun togglePlayPause() {
                if (player.isPlaying) player.pause() else player.play()
            }

            override fun seekTo(positionMs: Long) {
                val max = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                player.seekTo(positionMs.coerceIn(0L, max))
            }

            override fun seekBy(deltaMs: Long) {
                seekTo(player.currentPosition + deltaMs)
            }

            override fun setSpeed(speed: Float) {
                player.playbackParameters = PlaybackParameters(speed)
            }
        }
    }

    fun emitSnapshot() {
        currentOnSnapshot(
            PlayerUiSnapshot(
                isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
                isBuffering = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                playbackSpeed = player.playbackParameters.speed,
            ),
        )
    }

    // 首片尚未拉取完成时若触发瞬时错误，自动短暂退避重试，避免播放器停留在黑屏 IDLE 态
    LaunchedEffect(pendingRetry) {
        if (pendingRetry <= 0) return@LaunchedEffect
        delay(1_500.milliseconds)
        val targetPos = player.currentPosition.takeIf { it > 0L } ?: initialPositionMs
        player.setMediaItem(MediaItem.fromUri(streamUrl))
        if (targetPos > 0L) player.seekTo(targetPos)
        player.playWhenReady = true
        player.prepare()
    }

    DisposableEffect(player) {
        currentOnControllerReady(controller)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                }
                emitSnapshot()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = emitSnapshot()

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = emitSnapshot()

            override fun onPlayerError(error: PlaybackException) {
                if (retryCount < MAX_RETRY_ATTEMPTS) {
                    retryCount++
                    pendingRetry++
                }
                emitSnapshot()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            currentOnControllerReady(null)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            emitSnapshot()
            delay(250.milliseconds)
        }
    }

    AndroidView(
        factory = { ctx ->
            // 使用 TextureView 确保视频帧在 Compose layerBackdrop 与圆角裁剪下正常合成
            val view = LayoutInflater.from(ctx)
                .inflate(R.layout.magplay_player_view, null, false) as PlayerView
            view.player = player
            view
        },
        update = { view ->
            if (view.player != player) {
                view.player = player
            }
        },
        modifier = modifier,
    )
}
