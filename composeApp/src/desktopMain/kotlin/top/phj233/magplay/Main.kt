package top.phj233.magplay

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Desktop
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import top.phj233.magplay.di.appModules
import top.phj233.magplay.ui.platform.DeepLinkBridge
import top.phj233.magplay.ui.state.EngineSessionController

fun main(args: Array<String>) {
    // 支持操作系统关联 magnet: 协议通过命令行参数启动并解析
    for (arg in args) {
        if (DeepLinkBridge.submit(arg)) break
    }
    registerOpenUriHandler()

    val koinApp = startKoin {
        modules(appModules)
    }
    application {
        val windowIcon = Thread.currentThread().contextClassLoader
            .getResourceAsStream("magplay_icon.png")
            ?.use { BitmapPainter(ImageIO.read(it).toComposeImageBitmap()) }
        Window(
            onCloseRequest = {
                runBlocking {
                    koinApp.koin.get<EngineSessionController>().shutdown()
                }
                exitApplication()
            },
            title = "MagPlay",
            icon = windowIcon,
            state = rememberWindowState(width = 1080.dp, height = 760.dp),
        ) {
            MagPlayApp()
        }
    }
}

private fun registerOpenUriHandler() {
    if (!Desktop.isDesktopSupported()) return
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.APP_OPEN_URI)) return
    desktop.setOpenURIHandler { event ->
        DeepLinkBridge.submit(event.uri.toString())
    }
}
