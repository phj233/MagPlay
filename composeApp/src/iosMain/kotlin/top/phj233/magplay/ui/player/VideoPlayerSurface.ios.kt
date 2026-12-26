@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.seekToTime
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL
import top.phj233.magplay.model.PlayerConfig

@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long,
    playerConfig: PlayerConfig,
    controlsVisible: Boolean,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    modifier: Modifier,
) {
    val controller = remember(streamUrl) {
        val url = NSURL.URLWithString(streamUrl)
        val player = url?.let { AVPlayer(uRL = it) }
        if (initialPositionMs > 0L) {
            player?.seekToTime(CMTimeMake(value = initialPositionMs, timescale = 1000))
        }
        AVPlayerViewController().apply {
            this.player = player
            showsPlaybackControls = true
            player?.play()
        }
    }

    DisposableEffect(controller) {
        onControllerReady(null)
        onDispose {
            controller.player?.pause()
            controller.player = null
        }
    }

    UIKitView(
        factory = { controller.view },
        modifier = modifier,
    )
}
