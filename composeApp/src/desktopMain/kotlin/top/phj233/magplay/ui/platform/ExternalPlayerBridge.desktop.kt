package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.desktop_player_launch_error
import top.phj233.magplay.generated.resources.desktop_player_system_name
import top.phj233.magplay.ui.player.ExternalPlayerLauncher
import top.phj233.magplay.ui.player.ExternalPlayerSpec

@Composable
actual fun rememberExternalPlayerAction(): ExternalPlayerAction? {
    val systemName = stringResource(Res.string.desktop_player_system_name)
    val errorTpl = stringResource(Res.string.desktop_player_launch_error, "%1\$s")
    val detected by produceState<ExternalPlayerSpec?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { ExternalPlayerLauncher.detectOrCached() }
    }
    return remember(detected, systemName, errorTpl) {
        object : ExternalPlayerAction {
            override val playerName: String = detected?.name ?: systemName
            override fun open(url: String, title: String, startPositionMs: Long): String? =
                ExternalPlayerLauncher.launch(url, title, startPositionMs, errorTpl)
        }
    }
}
