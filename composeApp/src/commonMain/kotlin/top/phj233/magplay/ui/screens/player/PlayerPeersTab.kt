package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.phj233.magplay.util.IpGeoUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class PeerSortMode(val label: String) {
    DOWN_SPEED("下载↓"),
    UP_SPEED("上传↓"),
    COMPLETION("完成率↓"),
    TOTAL_DOWN("总下↓"),
    TOTAL_UP("总上↓"),
    PIECES("贡献↓"),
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
    val glassConfig = LocalGlassConfig.current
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
        modifier = Modifier.fillMaxWidth(),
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
                        Text(
                            text = "活跃 ${task?.connectedPeers ?: sortedPeers.size} · 做种 ${task?.seeders ?: 0}",
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "连接中 ${task?.connectingPeers ?: 0} · 排队 ${task?.queuedPeers ?: 0} · 已发现 ${task?.totalPeers ?: 0}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    // 轻点切换排序维度（下载/上传速度、累计流量、已提供分片）
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f))
                            .clickable {
                                val entries = PeerSortMode.entries
                                sortMode = entries[(sortMode.ordinal + 1) % entries.size]
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = sortMode.label,
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = accent,
                        )
                    }
                    GlassIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onRefresh()
                        },
                        backdrop = backdrop,
                        style = GlassConfigPresets.resolveStyle(isDark),
                        material = GlassConfigPresets.resolveMaterial(glassConfig, isDark),
                        stroke = GlassConfigPresets.resolveStroke(glassConfig, isDark),
                        surfaceAlpha = glassConfig.surfaceAlpha,
                        size = 38.dp,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                            contentDescription = "刷新节点",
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
                    title = "正在发现连接节点",
                    description = "节点建立连接后将在此展示客户端、协议与上下行流量。",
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

@Composable
private fun PeerRow(
    peer: PeerInfo,
    totalPieces: Int,
    isDark: Boolean,
) {
    val accent = MagPlayPalette.accent(isDark)
    val badgeBg = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = peer.clientName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                    color = MiuixTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = peer.connKind,
                        style = MiuixTheme.textStyles.footnote2,
                        color = accent,
                    )
                }
                if (peer.totalPieces > 0 || peer.isSeeder) {
                    val pct = (peer.completionProgress * 100f).toInt().coerceIn(0, 100)
                    val completionLabel = if (peer.isSeeder) "做种 100%" else "$pct%"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                if (peer.isSeeder) {
                                    MagPlayPalette.success(isDark).copy(alpha = 0.16f)
                                } else {
                                    badgeBg
                                },
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = completionLabel,
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                            color = if (peer.isSeeder) {
                                MagPlayPalette.success(isDark)
                            } else {
                                MiuixTheme.colorScheme.onBackground
                            },
                        )
                    }
                }
                if (peer.checkedPieces > 0) {
                    val pieceLabel = if (totalPieces > 0) {
                        val pct = ((peer.checkedPieces.toFloat() / totalPieces.toFloat()) * 100f)
                            .coerceIn(0f, 100f)
                            .toInt()
                        "已供 ${peer.checkedPieces}块($pct%)"
                    } else {
                        "已供 ${peer.checkedPieces} 块"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(badgeBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = pieceLabel,
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
            val locationLabel = when {
                peer.countryCode == "LAN" -> "${IpGeoUtils.countryCodeToFlag("LAN")} 局域网 · ${peer.address}"
                peer.countryCode.length == 2 -> "${IpGeoUtils.countryCodeToFlag(peer.countryCode)} ${peer.countryCode} · ${peer.address}"
                else -> peer.address
            }
            Text(
                text = "$locationLabel · 累计 ↓${FormatUtils.formatBytes(peer.downloadedBytes)} ↑${FormatUtils.formatBytes(peer.uploadedBytes)}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "↓ ${FormatUtils.formatSpeed(peer.downloadSpeedBps)}",
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                color = if (peer.downloadSpeedBps > 0L) {
                    MagPlayPalette.success(isDark)
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
            )
            Text(
                text = "↑ ${FormatUtils.formatSpeed(peer.uploadSpeedBps)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
