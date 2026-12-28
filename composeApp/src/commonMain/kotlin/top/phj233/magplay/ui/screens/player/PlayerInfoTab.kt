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
                    label = "实时下载",
                    value = "↓ ${FormatUtils.formatSpeed(task?.downloadSpeedBytesPerSec ?: 0L)}",
                    valueColor = MagPlayPalette.success(isDark),
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
                PlayerMetricTile(
                    label = "实时上传",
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
                    label = "已缓冲",
                    value = FormatUtils.formatPercent(task?.progress ?: 0f),
                    valueColor = accent,
                    isDark = isDark,
                    modifier = Modifier.weight(1f),
                )
                PlayerMetricTile(
                    label = "剩余时间",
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
                            label = "已下载 / 总大小",
                            value = "${FormatUtils.formatBytes(task.progressBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                            valueColor = MiuixTheme.colorScheme.onBackground,
                        )
                        GlassKeyValueRow(
                            label = "已上传 / 分享率",
                            value = "${FormatUtils.formatBytes(task.uploadedBytes)} · $ratio",
                            valueColor = MiuixTheme.colorScheme.onBackground,
                        )
                        GlassKeyValueRow(
                            label = "节点状态",
                            value = "活跃 ${task.connectedPeers} · 做种 ${task.seeders} · 连接中 ${task.connectingPeers}",
                            valueColor = accent,
                        )
                        GlassKeyValueRow(
                            label = "节点池",
                            value = "排队 ${task.queuedPeers} · 已发现 ${task.totalPeers} · 断开 ${task.deadPeers}",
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
                            GlassKeyValueRow(
                                label = "连续可播缓冲",
                                value = if (approxBytes > 0L) {
                                    "$contiguous 块（约 ${FormatUtils.formatBytes(approxBytes)}）"
                                } else {
                                    "$contiguous 块"
                                },
                                valueColor = if (contiguous > 0) MagPlayPalette.success(isDark) else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (task.fetchedBytes > 0L) {
                            GlassKeyValueRow(
                                label = "本次会话已拉取",
                                value = "${FormatUtils.formatBytes(task.fetchedBytes)}（校验 ${task.checkedPieces} 块）",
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
                    text = "复制流地址",
                    icon = MiuixIcons.Symbol.Copy.toImageVector(),
                    isDark = isDark,
                    onClick = onCopyUrl,
                    modifier = Modifier.weight(1f),
                )
                PrimaryGlassButton(
                    text = "重新汇报",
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
