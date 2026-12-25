package top.phj233.magplay.ui.player

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.composeapp.R

private const val MAX_RETRY_ATTEMPTS = 12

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
    var lastError by remember(streamUrl) { mutableStateOf<String?>(null) }

    val player = remember(streamUrl) {
        // 边下边播本地回环连接极快，缩短连接超时并保留 30s 读取等待以容忍缺失分片；
        // 同时降低起播/恢复缓冲门槛、保留 10s 回退缓冲并对齐最近关键帧以加速跳转
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(5_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_000, 1_500)
            .setBackBuffer(10_000, true)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setLoadControl(loadControl)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(streamUrl))
                if (initialPositionMs > 0L) {
                    seekTo(initialPositionMs)
                }
                playWhenReady = true
                prepare()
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
                errorMessage = lastError,
            ),
        )
    }

    val controller = remember(player) {
        object : PlayerController {
            override fun togglePlayPause() {
                if (player.isPlaying) player.pause() else player.play()
                emitSnapshot()
            }

            override fun seekTo(positionMs: Long) {
                val max = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                // 跳转新时间点时立即清除旧位置的等待/重试状态，避免旧重试任务误重置播放位置
                retryCount = 0
                lastError = null
                player.seekTo(positionMs.coerceIn(0L, max))
                emitSnapshot()
            }

            override fun seekBy(deltaMs: Long) {
                seekTo(player.currentPosition + deltaMs)
            }

            override fun setSpeed(speed: Float) {
                player.playbackParameters = PlaybackParameters(speed)
                emitSnapshot()
            }

            override fun retry() {
                retryCount = 0
                lastError = null
                val targetPos = player.currentPosition.takeIf { it > 0L } ?: initialPositionMs
                player.setMediaItem(MediaItem.fromUri(streamUrl))
                if (targetPos > 0L) player.seekTo(targetPos)
                player.playWhenReady = true
                player.prepare()
                emitSnapshot()
            }
        }
    }

    // 首片或文件尾索引尚未拉取完成时退避重试，避免短暂报错后永久停留在黑屏
    LaunchedEffect(pendingRetry) {
        if (pendingRetry <= 0) return@LaunchedEffect
        val backoffMs = when {
            retryCount <= 2 -> 1_500L
            retryCount <= 5 -> 3_000L
            else -> 5_000L
        }
        delay(backoffMs.milliseconds)
        // 若等待期间用户已手动跳转或重试，则放弃过期的自动重试，避免跳回旧位置
        if (retryCount <= 0) return@LaunchedEffect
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
                    lastError = null
                }
                emitSnapshot()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = emitSnapshot()

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = emitSnapshot()

            override fun onPlayerError(error: PlaybackException) {
                val isCodecError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                if (isCodecError) {
                    lastError = "当前视频编码不受系统播放器支持（${error.errorCodeName}）"
                } else if (retryCount < MAX_RETRY_ATTEMPTS) {
                    retryCount++
                    pendingRetry++
                    lastError = "等待视频关键数据中，自动重试 $retryCount/$MAX_RETRY_ATTEMPTS…"
                } else {
                    lastError = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "播放失败（${error.errorCodeName}）"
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
