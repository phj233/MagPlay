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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration.Companion.seconds
import top.phj233.magplay.model.DownloadState
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 二级页面：单个下载任务详情，支持查看文件列表、直达三级播放器、手动重新汇报与删除选项。
 */
@Composable
fun DownloadDetailScreen(
    isDark: Boolean,
    infoHash: String,
    initialTask: DownloadTask?,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onFetchDetail: (String, (DownloadTask) -> Unit) -> Unit,
    onTogglePause: (DownloadTask) -> Unit,
    onReannounce: (DownloadTask) -> Unit,
    onPlayFile: (DownloadTask, Int) -> Unit,
    onDelete: (DownloadTask, Boolean) -> Unit,
) {
    var detail by remember(infoHash) { mutableStateOf(initialTask) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val accent = MagPlayPalette.accent(isDark)

    LaunchedEffect(infoHash) {
        while (isActive) {
            onFetchDetail(infoHash) { detail = it }
            delay(1.5.seconds)
        }
    }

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
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val task = detail
        if (task == null) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Download.toImageVector(),
                    title = "未找到任务详情",
                    description = "该任务可能已被移除或引擎尚未刷新。",
                    isDark = isDark,
                )
            }
            return@LazyColumn
        }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = task.name,
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = FormatUtils.formatPercent(task.progress),
                        style = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    LinearProgressIndicator(
                        progress = task.progress,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlassKeyValueRow(
                        "已下载 / 总大小",
                        "${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                    )
                    GlassKeyValueRow(
                        "实时速率",
                        "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)}  ↑ ${FormatUtils.formatSpeed(task.uploadSpeedBytesPerSec)}",
                    )
                    GlassKeyValueRow("节点连接", "${task.connectedPeers} / ${task.totalPeers} Peers")
                    GlassKeyValueRow("InfoHash", task.infoHash.take(16) + "…")

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryGlassButton(
                            text = if (task.state == DownloadState.PAUSED) "继续下载" else "暂停下载",
                            isDark = isDark,
                            onClick = { onTogglePause(task) },
                            modifier = Modifier.weight(1.2f),
                        )
                        SecondaryGlassButton(
                            text = "删除",
                            isDark = isDark,
                            tint = MiuixTheme.colorScheme.error,
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.weight(0.8f),
                        )
                        MagPlayGlassIconButton(
                            isDark = isDark,
                            backdrop = backdrop,
                            onClick = { onReannounce(task) },
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                contentDescription = "重新汇报 Tracker",
                                tint = accent,
                            )
                        }
                    }
                }
            }
        }

        if (task.files.isNotEmpty()) {
            item { GlassSectionHeader(title = "任务文件（视频点击即播）") }
            item {
                GlassGroup(isDark = isDark) {
                    task.files.forEachIndexed { idx, file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = file.isVideo) { onPlayFile(task, file.index) }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = FormatUtils.formatBytes(file.size),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            if (file.isVideo) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                    contentDescription = "边下边播",
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        if (idx < task.files.lastIndex) {
                            GlassInsetDivider(isDark)
                        }
                    }
                }
            }
        }
    }

    val target = detail
    if (showDeleteDialog && target != null) {
        GlassDialog(
            show = true,
            backdrop = pageBackdrop,
            title = "删除下载任务",
            summary = "选择仅从队列移除，或同时删除磁盘上的已下载文件。",
            onDismissRequest = { showDeleteDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryGlassButton(
                    text = "仅移除任务（保留文件）",
                    isDark = isDark,
                    onClick = {
                        showDeleteDialog = false
                        onDelete(target, false)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryGlassButton(
                    text = "移除并删除本地文件",
                    isDark = isDark,
                    onClick = {
                        showDeleteDialog = false
                        onDelete(target, true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryGlassButton(
                    text = "取消",
                    isDark = isDark,
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
