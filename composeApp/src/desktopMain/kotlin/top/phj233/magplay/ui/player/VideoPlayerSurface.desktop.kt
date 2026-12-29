package top.phj233.magplay.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.desktop_player_copied
import top.phj233.magplay.generated.resources.desktop_player_copy_url
import top.phj233.magplay.generated.resources.desktop_player_external_hint
import top.phj233.magplay.generated.resources.desktop_player_last_position
import top.phj233.magplay.generated.resources.desktop_player_launch_error
import top.phj233.magplay.generated.resources.desktop_player_open_system
import top.phj233.magplay.generated.resources.desktop_player_open_with
import top.phj233.magplay.generated.resources.desktop_player_system_hint
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class ExternalPlayer(
    val name: String,
    val buildArgs: (url: String, startSeconds: Long) -> List<String>,
)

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
    val externalPlayer = remember { detectExternalPlayer() }
    val launchErrorTpl = stringResource(Res.string.desktop_player_launch_error, "%1\$s")
    var launchError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var copied by remember(streamUrl) { mutableStateOf(false) }

    LaunchedEffect(streamUrl) {
        onControllerReady(null)
        onSnapshot(PlayerUiSnapshot(isPlaying = false, isBuffering = false))
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2.seconds)
            copied = false
        }
    }

    GlassGroup(isDark = true, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val statusHint = buildString {
                append(
                    if (externalPlayer != null) {
                        stringResource(Res.string.desktop_player_external_hint, externalPlayer.name)
                    } else {
                        stringResource(Res.string.desktop_player_system_hint)
                    },
                )
                if (initialPositionMs > 0L) {
                    append(
                        " | ${
                            stringResource(
                                Res.string.desktop_player_last_position,
                                FormatUtils.formatDuration(initialPositionMs),
                            )
                        }",
                    )
                }
            }
            Text(
                text = statusHint,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = streamUrl,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = {
                        launchError = try {
                            if (externalPlayer != null) {
                                val startSec = (initialPositionMs / 1_000L).coerceAtLeast(0L)
                                ProcessBuilder(externalPlayer.buildArgs(streamUrl, startSec))
                                    .redirectErrorStream(true)
                                    .start()
                            } else {
                                Desktop.getDesktop().browse(URI(streamUrl))
                            }
                            null
                        } catch (err: Exception) {
                            launchErrorTpl.replace("%1\$s", err.message ?: err.javaClass.simpleName)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (externalPlayer != null) {
                            stringResource(Res.string.desktop_player_open_with, externalPlayer.name)
                        } else {
                            stringResource(Res.string.desktop_player_open_system)
                        },
                    )
                }
                Button(
                    onClick = {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(
                            StringSelection(streamUrl),
                            null,
                        )
                        copied = true
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        if (copied) {
                            stringResource(Res.string.desktop_player_copied)
                        } else {
                            stringResource(Res.string.desktop_player_copy_url)
                        },
                    )
                }
            }
            if (launchError != null) {
                Text(
                    text = launchError.orEmpty(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

private fun findExecutableInPath(bin: String, isWindows: Boolean): String? {
    val pathEnv = System.getenv("PATH").orEmpty()
    val ext = if (isWindows) ".exe" else ""
    for (dir in pathEnv.split(File.pathSeparatorChar)) {
        if (dir.isBlank()) continue
        val candidate = File(dir, "$bin$ext")
        if (candidate.isFile && candidate.canExecute()) return candidate.absolutePath
    }
    return null
}

private fun detectExternalPlayer(): ExternalPlayer? {
    val osName = System.getProperty("os.name").orEmpty()
    val isWindows = osName.contains("win", ignoreCase = true)
    val isMac = osName.contains("mac", ignoreCase = true)

    val mpvPath = findExecutableInPath("mpv", isWindows)
        ?: listOf(
            "C:\\Program Files\\mpv\\mpv.exe",
            "F:\\codingEnv\\mpv\\mpv.exe",
            "/opt/homebrew/bin/mpv",
            "/usr/local/bin/mpv",
        ).firstOrNull { File(it).isFile }
    if (mpvPath != null) {
        return ExternalPlayer("mpv") { url, startSec ->
            buildList {
                add(mpvPath)
                if (startSec > 0L) add("--start=$startSec")
                add(url)
            }
        }
    }

    val vlcPath = findExecutableInPath("vlc", isWindows)
        ?: listOf(
            "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe",
            "C:\\Program Files (x86)\\VideoLAN\\VLC\\vlc.exe",
            "/Applications/VLC.app/Contents/MacOS/VLC",
        ).firstOrNull { File(it).isFile }
    if (vlcPath != null) {
        return ExternalPlayer("VLC") { url, startSec ->
            buildList {
                add(vlcPath)
                if (startSec > 0L) add("--start-time=$startSec")
                add(url)
            }
        }
    }

    if (isMac && File("/Applications/IINA.app").isDirectory) {
        return ExternalPlayer("IINA") { url, _ ->
            listOf("open", "-a", "IINA", url)
        }
    }

    val ffplayPath = findExecutableInPath("ffplay", isWindows)
    if (ffplayPath != null) {
        return ExternalPlayer("ffplay") { url, startSec ->
            buildList {
                add(ffplayPath)
                if (startSec > 0L) {
                    add("-ss")
                    add(startSec.toString())
                }
                add(url)
            }
        }
    }
    return null
}
