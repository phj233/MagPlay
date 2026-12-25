package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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

/**
 * qBittorrent 风格已连接节点（Peers）列表，展示客户端名、协议、IP 与上传/下载流量。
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
    val peers = stream.peers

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "活跃 ${task?.connectedPeers ?: peers.size} · 做种 ${task?.seeders ?: 0}",
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "连接中 ${task?.connectingPeers ?: 0} · 排队 ${task?.queuedPeers ?: 0} · 已发现 ${task?.totalPeers ?: 0}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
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

        if (peers.isEmpty()) {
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
                GlassGroup(isDark = isDark) {
                    peers.take(60).forEachIndexed { idx, peer ->
                        PeerRow(peer = peer, isDark = isDark)
                        if (idx < peers.take(60).lastIndex) GlassInsetDivider(isDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeerRow(
    peer: PeerInfo,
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
                if (peer.checkedPieces > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(badgeBg)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "${peer.checkedPieces} 块",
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
                text = locationLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "↓ ${FormatUtils.formatBytes(peer.downloadedBytes)}",
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                color = MagPlayPalette.success(isDark),
            )
            Text(
                text = "↑ ${FormatUtils.formatBytes(peer.uploadedBytes)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
