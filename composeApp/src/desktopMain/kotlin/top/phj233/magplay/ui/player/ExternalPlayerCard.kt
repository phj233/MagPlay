package top.phj233.magplay.ui.player

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.desktop_player_copied
import top.phj233.magplay.generated.resources.desktop_player_copy_url
import top.phj233.magplay.generated.resources.desktop_player_embedded_fallback
import top.phj233.magplay.generated.resources.desktop_player_external_hint
import top.phj233.magplay.generated.resources.desktop_player_last_position
import top.phj233.magplay.generated.resources.desktop_player_launch_error
import top.phj233.magplay.generated.resources.desktop_player_open_system
import top.phj233.magplay.generated.resources.desktop_player_open_with
import top.phj233.magplay.generated.resources.desktop_player_switch_embedded
import top.phj233.magplay.generated.resources.desktop_player_system_hint
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.time.Duration.Companion.seconds

/**
 * 桌面端外部播放器卡片（优先调用 PotPlayer，支持复制流地址及切回内嵌 MPV 播放）。
 */
@Composable
internal fun ExternalPlayerCard(
    streamUrl: String,
    title: String,
    initialPositionMs: Long,
    fallbackReason: String? = null,
    onSwitchToEmbedded: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val externalPlayer by produceState<ExternalPlayerSpec?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { ExternalPlayerLauncher.detectOrCached() }
    }
    val launchErrorTpl = stringResource(Res.string.desktop_player_launch_error, "%1\$s")
    var launchError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var copied by remember(streamUrl) { mutableStateOf(false) }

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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            val statusHint = buildString {
                if (!fallbackReason.isNullOrBlank()) {
                    append(stringResource(Res.string.desktop_player_embedded_fallback, fallbackReason))
                } else {
                    val detected = externalPlayer
                    if (detected != null) {
                        append(stringResource(Res.string.desktop_player_external_hint, detected.name))
                    } else {
                        append(stringResource(Res.string.desktop_player_system_hint))
                    }
                }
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
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                text = streamUrl,
                style = MiuixTheme.textStyles.footnote2,
                color = Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
            ) {
                Button(
                    onClick = {
                        launchError = ExternalPlayerLauncher.launch(
                            url = streamUrl,
                            title = title,
                            startPositionMs = initialPositionMs,
                            fallbackErrorPrefix = launchErrorTpl,
                        )
                    },
                    modifier = Modifier.weight(1.2f),
                ) {
                    Text(
                        text = externalPlayer?.let {
                            stringResource(Res.string.desktop_player_open_with, it.name)
                        } ?: stringResource(Res.string.desktop_player_open_system),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                    modifier = Modifier.weight(0.9f),
                ) {
                    Text(
                        text = if (copied) {
                            stringResource(Res.string.desktop_player_copied)
                        } else {
                            stringResource(Res.string.desktop_player_copy_url)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onSwitchToEmbedded != null) {
                    Button(
                        onClick = onSwitchToEmbedded,
                        modifier = Modifier.weight(0.9f),
                    ) {
                        Text(
                            text = stringResource(Res.string.desktop_player_switch_embedded),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (!launchError.isNullOrBlank()) {
                Text(
                    text = launchError.orEmpty(),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
