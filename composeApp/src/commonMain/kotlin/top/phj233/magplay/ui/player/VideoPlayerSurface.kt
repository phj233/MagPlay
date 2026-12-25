package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 跨平台播放器实时状态快照，供现代悬浮控制层展示进度与缓冲状态。
 */
data class PlayerUiSnapshot(
    val isPlaying: Boolean = true,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val errorMessage: String? = null,
)

/**
 * 跨平台播放器控制句柄，由各平台底层播放器绑定。
 */
interface PlayerController {
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)
    fun setSpeed(speed: Float)
    fun retry() {}
}

/**
 * 跨平台 HTTP Range 流媒体播放容器：
 * - Android: Media3 ExoPlayer (TextureView + 自定义现代控制层)
 * - iOS: AVPlayer (UIKitView)
 * - Desktop: 展示流地址并支持调用系统播放器 / VLC / MPV 播放
 */
@Composable
expect fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long = 0L,
    onSnapshot: (PlayerUiSnapshot) -> Unit = {},
    onControllerReady: (PlayerController?) -> Unit = {},
    modifier: Modifier = Modifier,
)
