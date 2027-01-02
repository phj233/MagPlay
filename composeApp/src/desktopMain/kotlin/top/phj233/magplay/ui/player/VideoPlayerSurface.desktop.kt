package top.phj233.magplay.ui.player

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import top.phj233.magplay.model.PlayerConfig

/**
 * 桌面端双模播放表面：
 * - 默认内嵌 libmpv（MediaMP 零拷贝 GPU 渲染直入 Compose Skia Canvas）
 * - 支持切换外置播放器（Windows 优先检测 PotPlayer）；成功唤起外置或初始化失败时卸载内嵌实例以释放全部原生资源
 */
@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long,
    playerConfig: PlayerConfig,
    controlsVisible: Boolean,
    preferExternal: Boolean,
    onSwitchToEmbedded: () -> Unit,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    modifier: Modifier,
) {
    var fallbackReason by remember(streamUrl) { mutableStateOf<String?>(null) }
    var forceEmbedded by remember(streamUrl) { mutableStateOf(false) }
    val useExternal = preferExternal ||
        (playerConfig.desktopPreferExternalPlayer && !forceEmbedded) ||
        fallbackReason != null

    if (useExternal) {
        LaunchedEffect(streamUrl, useExternal) {
            onControllerReady(null)
            onSnapshot(PlayerUiSnapshot(isPlaying = false, isBuffering = false))
        }
        ExternalPlayerCard(
            streamUrl = streamUrl,
            title = title,
            initialPositionMs = initialPositionMs,
            fallbackReason = fallbackReason,
            onSwitchToEmbedded = {
                fallbackReason = null
                forceEmbedded = true
                onSwitchToEmbedded()
            },
            modifier = modifier,
        )
    } else {
        EmbeddedMpvPlayerSurface(
            streamUrl = streamUrl,
            initialPositionMs = initialPositionMs,
            playerConfig = playerConfig,
            onSnapshot = onSnapshot,
            onControllerReady = onControllerReady,
            onFallbackToExternal = { reason -> fallbackReason = reason },
            modifier = modifier,
        )
    }
}
