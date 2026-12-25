package top.phj233.magplay

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.runBlocking
import org.koin.core.context.startKoin
import top.phj233.magplay.di.appModules
import top.phj233.magplay.ui.state.EngineSessionController

fun main() {
    val koinApp = startKoin {
        modules(appModules)
    }
    application {
        Window(
            onCloseRequest = {
                runBlocking {
                    koinApp.koin.get<EngineSessionController>().shutdown()
                }
                exitApplication()
            },
            title = "MagPlay",
            state = rememberWindowState(width = 1080.dp, height = 760.dp),
        ) {
            MagPlayApp()
        }
    }
}
