package top.phj233.magplay.ui.screens.downloads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun DownloadsScreen(
    isDark: Boolean,
    tasks: List<DownloadTask>,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onTogglePause: (DownloadTask) -> Unit,
    onReannounce: (DownloadTask) -> Unit,
) {
    var filterIndex by remember { mutableIntStateOf(0) }
    val accent = MagPlayPalette.accent(isDark)

    val filtered = remember(tasks, filterIndex) {
        when (filterIndex) {
            1 -> tasks.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.INITIALIZING }
            2 -> tasks.filter { it.state == DownloadState.PAUSED }
            3 -> tasks.filter { it.state == DownloadState.COMPLETED }
            else -> tasks
        }
    }

    val totalDown = tasks.sumOf { it.downloadSpeedBytesPerSec }
    val totalUp = tasks.sumOf { it.uploadSpeedBytesPerSec }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (tasks.isNotEmpty()) {
            item {
                GlassGroup(
                    isDark = isDark,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "总下载速率",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = FormatUtils.formatSpeed(totalDown),
                                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "上传 · ${tasks.size} 个任务",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = FormatUtils.formatSpeed(totalUp),
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            item {
                MagPlayGlassSegmentedTabRow(
                    tabs = listOf("全部", "进行中", "已暂停", "已完成"),
                    selectedIndex = filterIndex,
                    onSelect = { filterIndex = it },
                    isDark = isDark,
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Download.toImageVector(),
                    title = if (tasks.isEmpty()) "下载队列为空" else "当前筛选无任务",
                    description = if (tasks.isEmpty()) {
                        "解析磁力链接后点击下载或边下边播，任务会实时出现在这里。"
                    } else {
                        "可切换到其他状态分类查看全部任务。"
                    },
                    isDark = isDark,
                    actionText = "刷新队列",
                    onAction = onRefresh,
                )
            }
        } else {
            item {
                GlassSectionHeader(title = "点击任务查看详情与文件列表")
            }
            item {
                GlassGroup(isDark = isDark) {
                    filtered.forEachIndexed { index, task ->
                        val statusText = when (task.state) {
                            DownloadState.INITIALIZING -> "初始化中"
                            DownloadState.DOWNLOADING -> "下载中"
                            DownloadState.PAUSED -> "已暂停"
                            DownloadState.COMPLETED -> "已完成"
                            DownloadState.ERROR -> task.error ?: "出错"
                        }
                        val statusColor = when (task.state) {
                            DownloadState.COMPLETED -> MagPlayPalette.success(isDark)
                            DownloadState.ERROR -> MiuixTheme.colorScheme.error
                            DownloadState.PAUSED -> MagPlayPalette.warning(isDark)
                            else -> accent
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDetail(task.infoHash) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = "$statusText · ${FormatUtils.formatPercent(task.progress)} · ${task.connectedPeers}/${task.totalPeers} Peers",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = statusColor,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                MagPlayGlassIconButton(
                                    isDark = isDark,
                                    backdrop = backdrop,
                                    size = 38.dp,
                                    onClick = { onTogglePause(task) },
                                ) {
                                    Icon(
                                        imageVector = if (task.state == DownloadState.PAUSED) {
                                            MiuixIcons.Symbol.Play.toImageVector()
                                        } else {
                                            MiuixIcons.Symbol.Pause.toImageVector()
                                        },
                                        contentDescription = if (task.state == DownloadState.PAUSED) "继续" else "暂停",
                                        tint = MiuixTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                MagPlayGlassIconButton(
                                    isDark = isDark,
                                    backdrop = backdrop,
                                    size = 38.dp,
                                    onClick = { onReannounce(task) },
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                        contentDescription = "重新汇报 Tracker",
                                        tint = accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = task.progress,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Text(
                                    text = "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)}  ↑ ${FormatUtils.formatSpeed(task.uploadSpeedBytesPerSec)}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        if (index < filtered.lastIndex) {
                            GlassInsetDivider(isDark)
                        }
                    }
                }
            }
        }
    }
}
