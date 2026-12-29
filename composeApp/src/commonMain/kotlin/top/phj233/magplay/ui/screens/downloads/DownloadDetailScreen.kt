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
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_cancel
import top.phj233.magplay.generated.resources.common_delete
import top.phj233.magplay.generated.resources.download_detail_delete_summary
import top.phj233.magplay.generated.resources.download_detail_delete_title
import top.phj233.magplay.generated.resources.download_detail_files_section
import top.phj233.magplay.generated.resources.download_detail_not_found_desc
import top.phj233.magplay.generated.resources.download_detail_not_found_title
import top.phj233.magplay.generated.resources.download_detail_pause_btn
import top.phj233.magplay.generated.resources.download_detail_peers_label
import top.phj233.magplay.generated.resources.download_detail_remove_only
import top.phj233.magplay.generated.resources.download_detail_remove_with_files
import top.phj233.magplay.generated.resources.download_detail_resume_btn
import top.phj233.magplay.generated.resources.download_detail_size_label
import top.phj233.magplay.generated.resources.download_detail_speed_label
import top.phj233.magplay.generated.resources.downloads_reannounce_action
import top.phj233.magplay.generated.resources.parse_stream_action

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
                    title = stringResource(Res.string.download_detail_not_found_title),
                    description = stringResource(Res.string.download_detail_not_found_desc),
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
                        stringResource(Res.string.download_detail_size_label),
                        "${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                    )
                    GlassKeyValueRow(
                        stringResource(Res.string.download_detail_speed_label),
                        "↓ ${FormatUtils.formatSpeed(task.downloadSpeedBytesPerSec)}  ↑ ${FormatUtils.formatSpeed(task.uploadSpeedBytesPerSec)}",
                    )
                    GlassKeyValueRow(stringResource(Res.string.download_detail_peers_label), "${task.connectedPeers} / ${task.totalPeers} Peers")
                    GlassKeyValueRow("InfoHash", task.infoHash.take(16) + "…")

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryGlassButton(
                            text = if (task.state == DownloadState.PAUSED) stringResource(Res.string.download_detail_resume_btn) else stringResource(Res.string.download_detail_pause_btn),
                            isDark = isDark,
                            onClick = { onTogglePause(task) },
                            modifier = Modifier.weight(1.2f),
                        )
                        SecondaryGlassButton(
                            text = stringResource(Res.string.common_delete),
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
                                contentDescription = stringResource(Res.string.downloads_reannounce_action),
                                tint = accent,
                            )
                        }
                    }
                }
            }
        }

        if (task.files.isNotEmpty()) {
            item { GlassSectionHeader(title = stringResource(Res.string.download_detail_files_section)) }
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
                                    contentDescription = stringResource(Res.string.parse_stream_action),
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
            title = stringResource(Res.string.download_detail_delete_title),
            summary = stringResource(Res.string.download_detail_delete_summary),
            onDismissRequest = { showDeleteDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryGlassButton(
                    text = stringResource(Res.string.download_detail_remove_only),
                    isDark = isDark,
                    onClick = {
                        showDeleteDialog = false
                        onDelete(target, false)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryGlassButton(
                    text = stringResource(Res.string.download_detail_remove_with_files),
                    isDark = isDark,
                    onClick = {
                        showDeleteDialog = false
                        onDelete(target, true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                SecondaryGlassButton(
                    text = stringResource(Res.string.common_cancel),
                    isDark = isDark,
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
