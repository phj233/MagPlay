package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.phj233.magplay.util.IpGeoUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_peer_contributed_only
import top.phj233.magplay.generated.resources.player_peer_contributed_pct
import top.phj233.magplay.generated.resources.player_peer_sort_completion
import top.phj233.magplay.generated.resources.player_peer_sort_down
import top.phj233.magplay.generated.resources.player_peer_sort_pieces
import top.phj233.magplay.generated.resources.player_peer_sort_total_down
import top.phj233.magplay.generated.resources.player_peer_sort_total_up
import top.phj233.magplay.generated.resources.player_peer_sort_up
import top.phj233.magplay.generated.resources.player_peer_summary_choked
import top.phj233.magplay.generated.resources.player_peer_summary_primary
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.phj233.magplay.generated.resources.player_peer_cumulative
import top.phj233.magplay.generated.resources.player_peer_empty_desc
import top.phj233.magplay.generated.resources.player_peer_empty_title
import top.phj233.magplay.generated.resources.player_peer_refresh
import top.phj233.magplay.generated.resources.player_peer_seeder_badge
import top.phj233.magplay.generated.resources.player_peer_status_choked
import top.phj233.magplay.generated.resources.player_peer_status_downloading
import top.phj233.magplay.generated.resources.player_peer_status_idle
import top.phj233.magplay.generated.resources.player_peer_status_inflight
import top.phj233.magplay.generated.resources.player_peer_summary_secondary

private enum class PeerSortMode(val labelRes: StringResource) {
    DOWN_SPEED(Res.string.player_peer_sort_down),
    UP_SPEED(Res.string.player_peer_sort_up),
    COMPLETION(Res.string.player_peer_sort_completion),
    TOTAL_DOWN(Res.string.player_peer_sort_total_down),
    TOTAL_UP(Res.string.player_peer_sort_total_up),
    PIECES(Res.string.player_peer_sort_pieces),
}

/**
 * qBittorrent 风格已连接节点（Peers）列表，展示实时上下行速率、提供分片占比、客户端与协议。
 */
@Composable
internal fun PlayerPeersTab(
    isDark: Boolean,
    stream: ActiveStreamState,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onRefresh: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val task = stream.task
    val totalPieces = stream.pieceMap?.totalPieces ?: 0
    var sortMode by remember { mutableStateOf(PeerSortMode.DOWN_SPEED) }
    val sortedPeers = remember(stream.peers, sortMode) {
        when (sortMode) {
            PeerSortMode.DOWN_SPEED -> stream.peers.sortedWith(
                compareByDescending<PeerInfo> { it.downloadSpeedBps }.thenByDescending { it.downloadedBytes },
            )
            PeerSortMode.UP_SPEED -> stream.peers.sortedWith(
                compareByDescending<PeerInfo> { it.uploadSpeedBps }.thenByDescending { it.uploadedBytes },
            )
            PeerSortMode.COMPLETION -> stream.peers.sortedWith(
                compareByDescending<PeerInfo> { it.completionProgress }.thenByDescending { it.downloadSpeedBps },
            )
            PeerSortMode.TOTAL_DOWN -> stream.peers.sortedByDescending { it.downloadedBytes }
            PeerSortMode.TOTAL_UP -> stream.peers.sortedByDescending { it.uploadedBytes }
            PeerSortMode.PIECES -> stream.peers.sortedWith(
                compareByDescending<PeerInfo> { it.checkedPieces }.thenByDescending { it.downloadedBytes },
            )
        }
    }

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
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val chokedCount = sortedPeers.count { it.isChoked }
                        val liveCount = task?.connectedPeers ?: sortedPeers.size
                        val seedersCount = task?.seeders ?: 0
                        Text(
                            text = if (chokedCount > 0) {
                                stringResource(Res.string.player_peer_summary_choked, liveCount, seedersCount, chokedCount)
                            } else {
                                stringResource(Res.string.player_peer_summary_primary, liveCount, seedersCount)
                            },
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(Res.string.player_peer_summary_secondary, task?.connectingPeers ?: 0,
                                task?.queuedPeers ?: 0,
                                task?.totalPeers ?: 0,),
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    // 轻点切换排序维度（下载/上传速度、完成率、累计流量、已提供分片）
                    GlassBadge(
                        text = stringResource(sortMode.labelRes),
                        tint = accent,
                        onClick = {
                            val entries = PeerSortMode.entries
                            sortMode = entries[(sortMode.ordinal + 1) % entries.size]
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        },
                    )
                    MagPlayGlassIconButton(
                        isDark = isDark,
                        backdrop = backdrop,
                        size = 38.dp,
                        onClick = onRefresh,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = stringResource(Res.string.player_peer_refresh),
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        if (sortedPeers.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Link.toImageVector(),
                    title = stringResource(Res.string.player_peer_empty_title),
                    description = stringResource(Res.string.player_peer_empty_desc),
                    isDark = isDark,
                )
            }
        } else {
            item {
                val visible = sortedPeers.take(60)
                GlassGroup(isDark = isDark) {
                    visible.forEachIndexed { idx, peer ->
                        PeerRow(peer = peer, totalPieces = totalPieces, isDark = isDark)
                        if (idx < visible.lastIndex) GlassInsetDivider(isDark)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeerRow(
    peer: PeerInfo,
    totalPieces: Int,
    isDark: Boolean,
) {
    val accent = MagPlayPalette.accent(isDark)
    val badgeBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // 第 1 行：客户端名称 + 实时上下行速率
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = peer.clientName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "↓${FormatUtils.formatSpeed(peer.downloadSpeedBps)}",
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                color = if (peer.downloadSpeedBps > 0L) {
                    MagPlayPalette.success(isDark)
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
                maxLines = 1,
            )
            Text(
                text = "↑${FormatUtils.formatSpeed(peer.uploadSpeedBps)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
        // 第 2 行：协议 / 完成率 / 贡献 / 状态徽标
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            GlassBadge(
                text = peer.connKind,
                tint = accent,
            )
            if (peer.totalPieces > 0 || peer.isSeeder) {
                val pct = (peer.completionProgress * 100f).toInt().coerceIn(0, 100)
                val completionLabel = if (peer.isSeeder) stringResource(Res.string.player_peer_seeder_badge) else "$pct%"
                GlassBadge(
                    text = completionLabel,
                    tint = if (peer.isSeeder) MagPlayPalette.success(isDark) else MiuixTheme.colorScheme.onBackground,
                    backgroundColor = if (peer.isSeeder) {
                        MagPlayPalette.success(isDark).copy(alpha = 0.16f)
                    } else {
                        badgeBg
                    },
                )
            }
            if (peer.checkedPieces > 0) {
                val pct = if (totalPieces > 0) {
                    ((peer.checkedPieces.toFloat() / totalPieces.toFloat()) * 100f)
                        .coerceIn(0f, 100f)
                        .toInt()
                } else {
                    null
                }
                val pieceLabel = if (pct != null) {
                    stringResource(Res.string.player_peer_contributed_pct, peer.checkedPieces, pct)
                } else {
                    stringResource(Res.string.player_peer_contributed_only, peer.checkedPieces)
                }
                GlassBadge(
                    text = pieceLabel,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    backgroundColor = badgeBg,
                )
            }
            val (statusLabel, statusTint, statusBg) = when {
                peer.isChoked -> Triple(
                    stringResource(Res.string.player_peer_status_choked),
                    MagPlayPalette.warning(isDark),
                    MagPlayPalette.warning(isDark).copy(alpha = 0.16f),
                )
                peer.inflightRequests > 0 -> Triple(
                    stringResource(Res.string.player_peer_status_inflight, peer.inflightRequests),
                    accent,
                    accent.copy(alpha = 0.14f),
                )
                peer.downloadSpeedBps > 0L -> Triple(
                    stringResource(Res.string.player_peer_status_downloading),
                    MagPlayPalette.success(isDark),
                    MagPlayPalette.success(isDark).copy(alpha = 0.16f),
                )
                else -> Triple(
                    stringResource(Res.string.player_peer_status_idle),
                    MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    badgeBg,
                )
            }
            GlassBadge(
                text = statusLabel,
                tint = statusTint,
                backgroundColor = statusBg,
            )
        }
        // 第 3 行：地区/IP 地址 + 累计流量
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val locationLabel = when {
                peer.countryCode == "LAN" -> "${IpGeoUtils.countryCodeToFlag("LAN")} LAN ${peer.address}"
                peer.countryCode.length == 2 -> "${IpGeoUtils.countryCodeToFlag(peer.countryCode)} ${peer.countryCode} ${peer.address}"
                else -> peer.address
            }
            Text(
                text = locationLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(Res.string.player_peer_cumulative, FormatUtils.formatBytes(peer.downloadedBytes),
                    FormatUtils.formatBytes(peer.uploadedBytes),),
                maxLines = 1,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
