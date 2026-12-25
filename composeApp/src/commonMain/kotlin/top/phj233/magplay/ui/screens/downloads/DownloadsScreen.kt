package top.phj233.magplay.ui.screens.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassStatusRow
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    onTogglePause: (DownloadTask) -> Unit,
    onReannounce: (DownloadTask) -> Unit,
    onDelete: (DownloadTask) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Button(onClick = onRefresh) {
                    Text("刷新队列")
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                GlassEmptyState(
                    title = "当前没有下载任务",
                    description = "从解析页点击下载或边下边播后，任务会出现在这里。",
                )
            }
        } else {
            items(tasks, key = { it.infoHash }) { task ->
                LiquidGlassSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = task.name,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        LinearProgressIndicator(
                            progress = task.progress,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GlassStatusRow(
                            label = "${FormatUtils.formatPercent(task.progress)} · ${task.connectedPeers}/${task.totalPeers} Peers",
                            value = "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)}  ↑ ${FormatUtils.formatSpeed(task.uploadSpeedBytesPerSec)}",
                        )
                        GlassStatusRow(
                            label = "状态",
                            value = when (task.state) {
                                DownloadState.INITIALIZING -> "初始化中"
                                DownloadState.DOWNLOADING -> "下载中"
                                DownloadState.PAUSED -> "已暂停"
                                DownloadState.COMPLETED -> "已完成"
                                DownloadState.ERROR -> task.error ?: "出错"
                            },
                            valueColor = if (task.state == DownloadState.ERROR) {
                                MiuixTheme.colorScheme.error
                            } else {
                                MiuixTheme.colorScheme.primary
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            GlassIconButton(onClick = { onTogglePause(task) }, backdrop = backdrop) {
                                Icon(
                                    imageVector = if (task.state == DownloadState.PAUSED) {
                                        MiuixIcons.Symbol.Play.toImageVector()
                                    } else {
                                        MiuixIcons.Symbol.Pause.toImageVector()
                                    },
                                    contentDescription = if (task.state == DownloadState.PAUSED) "继续" else "暂停",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                )
                            }
                            GlassIconButton(onClick = { onReannounce(task) }, backdrop = backdrop) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                    contentDescription = "重新汇报 Tracker",
                                    tint = MiuixTheme.colorScheme.primary,
                                )
                            }
                            GlassIconButton(onClick = { onDelete(task) }, backdrop = backdrop) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除任务",
                                    tint = MiuixTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
