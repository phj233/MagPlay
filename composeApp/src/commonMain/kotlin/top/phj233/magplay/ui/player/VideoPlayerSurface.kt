package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_resize_fill
import top.phj233.magplay.generated.resources.player_resize_fit
import top.phj233.magplay.generated.resources.player_resize_zoom
import top.phj233.magplay.model.PlayerConfig

/**
 * 播放器画面缩放模式。
 */
enum class PlayerResizeMode {
    FIT,
    ZOOM,
    FILL,
    ;

    @Composable
    fun label(): String = when (this) {
        FIT -> stringResource(Res.string.player_resize_fit)
        ZOOM -> stringResource(Res.string.player_resize_zoom)
        FILL -> stringResource(Res.string.player_resize_fill)
    }
}

/**
 * 内嵌音轨或字幕轨元数据（用于 UI 展示与轨道切换）。
 */
data class MediaTrackInfo(
    val groupIndex: Int,
    val trackIndex: Int,
    val id: String,
    val label: String,
    val language: String,
    val formatLabel: String,
    val isSelected: Boolean,
    val isSupported: Boolean,
)

/**
 * 跨平台播放器实时状态快照，供小窗与全屏控制层展示进度、缓冲与轨道信息。
 */
data class PlayerUiSnapshot(
    val isPlaying: Boolean = true,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val resizeMode: PlayerResizeMode = PlayerResizeMode.FIT,
    val audioTracks: List<MediaTrackInfo> = emptyList(),
    val textTracks: List<MediaTrackInfo> = emptyList(),
    val isTextTrackDisabled: Boolean = false,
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
    fun selectAudioTrack(track: MediaTrackInfo) {}
    fun selectTextTrack(track: MediaTrackInfo) {}
    fun disableTextTracks() {}
    fun setResizeMode(mode: PlayerResizeMode) {}
    fun retry() {}

    /**
     * 按需提取指定时间点的缩略图预览帧；不支持或该分片未缓冲时返回 null。
     */
    suspend fun loadPreviewFrame(positionMs: Long): ImageBitmap? = null
}

/**
 * 跨平台 HTTP Range 流媒体播放容器：
 * - Android: Media3 ExoPlayer (TextureView + 轨道切换 + 中文 SubtitleView 回退 + 缩略图预览)
 * - iOS: AVPlayer (UIKitView)
 * - Desktop: 展示流地址并支持调用系统播放器打开
 */
@Composable
expect fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long = 0L,
    playerConfig: PlayerConfig = PlayerConfig(),
    controlsVisible: Boolean = false,
    preferExternal: Boolean = false,
    onSwitchToEmbedded: () -> Unit = {},
    onSnapshot: (PlayerUiSnapshot) -> Unit = {},
    onControllerReady: (PlayerController?) -> Unit = {},
    modifier: Modifier = Modifier,
)
