package top.phj233.magplay

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.startKoin
import top.phj233.magplay.di.appModules
import top.phj233.magplay.ui.platform.DeepLinkBridge
import top.phj233.magplay.ui.state.EngineSessionController
import java.awt.Desktop
import java.awt.Dimension
import java.awt.Taskbar
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import javax.swing.UIManager
import kotlin.time.Duration.Companion.seconds

fun main(args: Array<String>) {
    // macOS 菜单栏显示应用名 MagPlay 而非主类名 MainKt
    System.setProperty("apple.awt.application.name", "MagPlay")
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (_: Exception) {
        // 忽略系统外观设置失败，继续使用默认 LookAndFeel
    }

    // 支持操作系统关联 magnet: 协议通过命令行参数启动并解析
    for (arg in args) {
        if (DeepLinkBridge.submit(arg)) break
    }
    registerOpenUriHandler()

    val iconImage: BufferedImage? = Thread.currentThread().contextClassLoader
        .getResourceAsStream("magplay_icon.png")
        ?.use(ImageIO::read)
    applyTaskbarIcon(iconImage)

    val koinApp = startKoin {
        modules(appModules)
    }
    application {
        val windowIcon = iconImage?.let { BitmapPainter(it.toComposeImageBitmap()) }
        Window(
            onCloseRequest = {
                try {
                    runBlocking {
                        withTimeoutOrNull(3.seconds) {
                            koinApp.koin.get<EngineSessionController>().shutdown()
                        }
                    }
                } catch (_: Throwable) {
                    // 原生库加载失败或关闭异常时，确保窗口仍可正常退出
                } finally {
                    exitApplication()
                }
            },
            title = "MagPlay",
            icon = windowIcon,
            state = rememberWindowState(width = 1080.dp, height = 760.dp),
        ) {
            window.minimumSize = Dimension(420, 560)
            MagPlayApp()
        }
    }
}

private fun applyTaskbarIcon(icon: BufferedImage?) {
    if (icon == null || !Taskbar.isTaskbarSupported()) return
    val taskbar = Taskbar.getTaskbar()
    if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) {
        try {
            taskbar.iconImage = icon
        } catch (_: Exception) {
            // 部分 Linux 桌面环境不支持动态设置任务栏图标，忽略即可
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
