package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_info_contiguous_approx
import top.phj233.magplay.generated.resources.player_info_contiguous_only
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.phj233.magplay.generated.resources.player_info_buffered
import top.phj233.magplay.generated.resources.player_info_contiguous_label
import top.phj233.magplay.generated.resources.player_info_copy_stream_url
import top.phj233.magplay.generated.resources.player_info_eta
import top.phj233.magplay.generated.resources.player_info_live_down
import top.phj233.magplay.generated.resources.player_info_live_up
import top.phj233.magplay.generated.resources.player_info_peer_pool_label
import top.phj233.magplay.generated.resources.player_info_peer_pool_value
import top.phj233.magplay.generated.resources.player_info_peer_state_label
import top.phj233.magplay.generated.resources.player_info_peer_state_value
import top.phj233.magplay.generated.resources.player_info_reannounce
import top.phj233.magplay.generated.resources.player_info_session_fetched_label
import top.phj233.magplay.generated.resources.player_info_session_fetched_value
import top.phj233.magplay.generated.resources.player_info_size_label
import top.phj233.magplay.generated.resources.player_info_upload_ratio_label

@Composable
internal fun PlayerInfoTab(
    isDark: Boolean,
    stream: ActiveStreamState,
    contentPadding: PaddingValues,
    onReannounce: () -> Unit,
    onCopyUrl: () -> Unit,
    positionMs: Long = 0L,
    durationMs: Long = 0L,
) {
    val accent = MagPlayPalette.accent(isDark)
    val task = stream.task
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 2×2 实时网络与缓冲仪表盘
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlayerMetricTile(
                    label = stringResource(Res.string.player_info_live_down),
                    value = "↓ ${FormatUtils.formatSpeed(task?.downloadSpeedBytesPerSec ?: 0L)}",
                    valueColor = MagPlayPalette.success(isDark),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
                PlayerMetricTile(
                    label = stringResource(Res.string.player_info_live_up),
                    value = "↑ ${FormatUtils.formatSpeed(task?.uploadSpeedBytesPerSec ?: 0L)}",
                    valueColor = MiuixTheme.colorScheme.onBackground,
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PlayerMetricTile(
                    label = stringResource(Res.string.player_info_buffered),
                    value = FormatUtils.formatPercent(task?.progress ?: 0f),
                    valueColor = accent,
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
                PlayerMetricTile(
                    label = stringResource(Res.string.player_info_eta),
                    value = task?.etaText?.ifBlank { "—" } ?: "—",
                    valueColor = MiuixTheme.colorScheme.onBackground,
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 分片（Piece）下载占比与分布热力条（对齐 qBittorrent 分片分布图）
        val pieceMap = stream.pieceMap
        if (pieceMap != null && pieceMap.totalPieces > 0) {
            item {
                PieceDistributionCard(
                    pieceMap = pieceMap,
                    isDark = isDark,
                )
            }
        }

        // qBittorrent 风格传输与节点统计
        item {
            val ratio = if (task != null && task.progressBytes > 0L) {
                ((task.uploadedBytes.toDouble() / task.progressBytes.toDouble()) * 100.0).roundToInt() / 100.0
            } else {
                0.0
            }
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stream.fileName,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    if (task != null) {
                        LinearProgressIndicator(
                            progress = task.progress,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GlassKeyValueRow(
                            label = stringResource(Res.string.player_info_size_label),
                            value = "${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                            valueColor = MiuixTheme.colorScheme.onBackground,
                        )
                        GlassKeyValueRow(
                            label = stringResource(Res.string.player_info_upload_ratio_label),
                            value = "${FormatUtils.formatBytes(task.uploadedBytes)} ($ratio)",
                            valueColor = MiuixTheme.colorScheme.onBackground,
                        )
                        GlassKeyValueRow(
                            label = stringResource(Res.string.player_info_peer_state_label),
                            value = stringResource(Res.string.player_info_peer_state_value, task.connectedPeers, task.seeders, task.connectingPeers),
                            valueColor = accent,
                        )
                        GlassKeyValueRow(
                            label = stringResource(Res.string.player_info_peer_pool_label),
                            value = stringResource(Res.string.player_info_peer_pool_value, task.queuedPeers, task.totalPeers, task.deadPeers),
                            valueColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        if (pieceMap != null && pieceMap.totalPieces > 0) {
                            val currentPiece = if (durationMs > 0L && positionMs > 0L) {
                                ((positionMs.toDouble() / durationMs.toDouble()) * pieceMap.totalPieces)
                                    .toInt()
                                    .coerceIn(0, pieceMap.totalPieces - 1)
                            } else {
                                0
                            }
                            val contiguous = pieceMap.contiguousPiecesFrom(currentPiece)
                            val approxBytes = if (task.totalBytes > 0L) {
                                (task.totalBytes.toDouble() * contiguous / pieceMap.totalPieces).toLong()
                            } else {
                                0L
                            }
                            val approxText = approxBytes.takeIf { it > 0L }?.let(FormatUtils::formatBytes)
                            GlassKeyValueRow(
                                label = stringResource(Res.string.player_info_contiguous_label),
                                value = if (approxText != null) {
                                    stringResource(Res.string.player_info_contiguous_approx, contiguous, approxText)
                                } else {
                                    stringResource(Res.string.player_info_contiguous_only, contiguous)
                                },
                                valueColor = if (contiguous > 0) MagPlayPalette.success(isDark) else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (task.fetchedBytes > 0L) {
                            GlassKeyValueRow(
                                label = stringResource(Res.string.player_info_session_fetched_label),
                                value = stringResource(Res.string.player_info_session_fetched_value, FormatUtils.formatBytes(task.fetchedBytes), task.checkedPieces),
                                valueColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    GlassKeyValueRow(
                        label = "InfoHash",
                        value = stream.infoHash.take(16) + "…",
                        valueColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryGlassButton(
                    text = stringResource(Res.string.player_info_copy_stream_url),
                    icon = MiuixIcons.Symbol.Copy.toImageVector(),
                    isDark = isDark,
                    onClick = onCopyUrl,
                    modifier = Modifier.weight(1f),
                )
                PrimaryGlassButton(
                    text = stringResource(Res.string.player_info_reannounce),
                    icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                    isDark = isDark,
                    onClick = onReannounce,
                    modifier = Modifier.weight(1.2f),
                )
            }
        }
    }
}

@Composable
private fun PlayerMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    GlassGroup(
        isDark = isDark,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
