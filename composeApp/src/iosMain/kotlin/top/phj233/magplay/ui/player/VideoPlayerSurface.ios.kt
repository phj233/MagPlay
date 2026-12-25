package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVKit.AVPlayerViewController
import platform.Foundation.NSURL

@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    modifier: Modifier,
) {
    val controller = remember(streamUrl) {
        val url = NSURL.URLWithString(streamUrl)
        val player = url?.let { AVPlayer(uRL = it) }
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
