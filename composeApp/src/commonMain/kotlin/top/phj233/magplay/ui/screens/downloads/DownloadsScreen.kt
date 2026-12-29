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
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.downloads_empty_desc
import top.phj233.magplay.generated.resources.downloads_empty_title
import top.phj233.magplay.generated.resources.downloads_filter_active
import top.phj233.magplay.generated.resources.downloads_filter_all
import top.phj233.magplay.generated.resources.downloads_filter_completed
import top.phj233.magplay.generated.resources.downloads_filter_empty_desc
import top.phj233.magplay.generated.resources.downloads_filter_empty_title
import top.phj233.magplay.generated.resources.downloads_filter_paused
import top.phj233.magplay.generated.resources.downloads_header_hint
import top.phj233.magplay.generated.resources.downloads_pause_action
import top.phj233.magplay.generated.resources.downloads_reannounce_action
import top.phj233.magplay.generated.resources.downloads_refresh_queue
import top.phj233.magplay.generated.resources.downloads_resume_action
import top.phj233.magplay.generated.resources.downloads_state_completed
import top.phj233.magplay.generated.resources.downloads_state_downloading
import top.phj233.magplay.generated.resources.downloads_state_error_fallback
import top.phj233.magplay.generated.resources.downloads_state_initializing
import top.phj233.magplay.generated.resources.downloads_state_paused
import top.phj233.magplay.generated.resources.downloads_total_down_speed
import top.phj233.magplay.generated.resources.downloads_upload_tasks_count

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
                                text = stringResource(Res.string.downloads_total_down_speed),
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
                                text = stringResource(Res.string.downloads_upload_tasks_count, tasks.size),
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
                    tabs = listOf(stringResource(Res.string.downloads_filter_all), stringResource(Res.string.downloads_filter_active), stringResource(Res.string.downloads_filter_paused), stringResource(Res.string.downloads_filter_completed)),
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
                    title = if (tasks.isEmpty()) stringResource(Res.string.downloads_empty_title) else stringResource(Res.string.downloads_filter_empty_title),
                    description = if (tasks.isEmpty()) stringResource(Res.string.downloads_empty_desc) else stringResource(Res.string.downloads_filter_empty_desc),
                    isDark = isDark,
                    actionText = stringResource(Res.string.downloads_refresh_queue),
                    onAction = onRefresh,
                )
            }
        } else {
            item {
                GlassSectionHeader(title = stringResource(Res.string.downloads_header_hint))
            }
            item {
                GlassGroup(isDark = isDark) {
                    filtered.forEachIndexed { index, task ->
                        val statusText = when (task.state) {
                            DownloadState.INITIALIZING -> stringResource(Res.string.downloads_state_initializing)
                            DownloadState.DOWNLOADING -> stringResource(Res.string.downloads_state_downloading)
                            DownloadState.PAUSED -> stringResource(Res.string.downloads_state_paused)
                            DownloadState.COMPLETED -> stringResource(Res.string.downloads_state_completed)
                            DownloadState.ERROR -> task.error ?: stringResource(Res.string.downloads_state_error_fallback)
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
                                        text = "$statusText  ${FormatUtils.formatPercent(task.progress)}  ${task.connectedPeers}/${task.totalPeers} Peers",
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
                                        contentDescription = if (task.state == DownloadState.PAUSED) stringResource(Res.string.downloads_resume_action) else stringResource(Res.string.downloads_pause_action),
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
                                        contentDescription = stringResource(Res.string.downloads_reannounce_action),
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
