package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.ui.components.GlassStatusRow
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.ui.player.VideoPlayerSurface
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VideoPlayerScreen(
    stream: ActiveStreamState,
    contentPadding: PaddingValues,
    onRefreshStats: () -> Unit,
    onReannounce: (String) -> Unit,
) {
    LaunchedEffect(stream.infoHash) {
        while (isActive) {
            onRefreshStats()
            delay(1_500)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        VideoPlayerSurface(
            streamUrl = stream.streamUrl,
            title = stream.fileName,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        )

        LiquidGlassSectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stream.fileName,
                    style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onBackground,
                )
                val task = stream.task
                if (task != null) {
                    LinearProgressIndicator(
                        progress = task.progress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlassStatusRow("缓冲进度", FormatUtils.formatPercent(task.progress))
                    GlassStatusRow(
                        "实时速度",
                        "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)} · ${task.connectedPeers} Peers",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(onClick = { onReannounce(stream.infoHash) }) {
                        Text("重新汇报 Tracker")
                    }
                }
            }
        }
    }
}
