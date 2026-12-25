package top.phj233.magplay

import androidx.compose.ui.window.ComposeUIViewController
import org.koin.core.context.startKoin
import top.phj233.magplay.di.appModules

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
