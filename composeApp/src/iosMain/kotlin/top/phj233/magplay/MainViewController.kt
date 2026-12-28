package top.phj233.magplay

import androidx.compose.ui.window.ComposeUIViewController
import org.koin.core.context.startKoin
import top.phj233.magplay.di.appModules
import top.phj233.magplay.engine.TorrentBridge
import top.phj233.magplay.ui.platform.DeepLinkBridge

/**
 * 供 iOS SwiftUI 宿主调用的 Compose Multiplatform 入口。
 */
fun MainViewController() = ComposeUIViewController(
    configure = {
        startKoin {
            modules(appModules)
        }
    },
) {
    MagPlayApp()
}

/**
 * 接收 iOS `.onOpenURL` 传入的 magnet: 外部链接。
 */
fun handleIncomingUrl(url: String) {
    DeepLinkBridge.submit(url)
}

/**
 * 供 iOS `NWPathMonitor` 在网络接口切换后触发引擎会话重同步。
 */
fun notifyNetworkChanged() {
    TorrentBridge.notifyNetworkChanged()
}
