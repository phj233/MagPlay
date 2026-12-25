package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 跨平台 HTTP Range 流媒体播放容器：
 * - Android: Media3 ExoPlayer
 * - iOS: AVPlayer (UIKitView)
 * - Desktop: 展示流地址并支持调用系统播放器 / VLC / MPV 播放
 */
@Composable
expect fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    modifier: Modifier = Modifier,
)
