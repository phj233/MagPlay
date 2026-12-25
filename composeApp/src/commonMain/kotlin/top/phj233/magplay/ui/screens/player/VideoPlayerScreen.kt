package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.player.VideoPlayerSurface
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 三级沉浸式边下边播播放器页面（深色影院底色，支持同种子多视频选集切换）。
 */
@Composable
fun VideoPlayerScreen(
    stream: ActiveStreamState,
    contentPadding: PaddingValues,
    onRefreshStats: () -> Unit,
    onReannounce: (String) -> Unit,
    onSelectVideo: (TorrentFileInfo) -> Unit,
) {
    LaunchedEffect(stream.infoHash) {
        while (isActive) {
            onRefreshStats()
            delay(1_500)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05070D)),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            VideoPlayerSurface(
                streamUrl = stream.streamUrl,
                title = stream.fileName,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(20.dp)),
            )
        }

        item {
            GlassGroup(
                isDark = true,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stream.fileName,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                    val task = stream.task
                    if (task != null) {
                        LinearProgressIndicator(
                            progress = task.progress,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GlassKeyValueRow(
                            label = "缓冲进度",
                            value = "${FormatUtils.formatPercent(task.progress)} (${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)})",
                            valueColor = MagPlayPalette.DarkAccent,
                        )
                        GlassKeyValueRow(
                            label = "实时速率",
                            value = "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)} · ${task.connectedPeers} Peers",
                            valueColor = Color.White,
                        )
                    }
                    PrimaryGlassButton(
                        text = "重新汇报 Tracker",
                        icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                        isDark = true,
                        onClick = { onReannounce(stream.infoHash) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        }

        if (stream.siblingVideos.size > 1) {
            item { GlassSectionHeader(title = "同种子视频 (${stream.siblingVideos.size})") }
            item {
                GlassGroup(isDark = true) {
                    stream.siblingVideos.forEachIndexed { idx, video ->
                        val active = video.index == stream.fileIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !active) { onSelectVideo(video) }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = null,
                                tint = if (active) MagPlayPalette.DarkAccent else Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.body2.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (active) MagPlayPalette.DarkAccent else Color.White,
                                )
                                Text(
                                    text = if (active) "正在播放 · ${FormatUtils.formatBytes(video.size)}" else FormatUtils.formatBytes(video.size),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = Color.White.copy(alpha = 0.6f),
                                )
                            }
                        }
                        if (idx < stream.siblingVideos.lastIndex) {
                            GlassInsetDivider(isDark = true)
                        }
                    }
                }
            }
        }
    }
}
