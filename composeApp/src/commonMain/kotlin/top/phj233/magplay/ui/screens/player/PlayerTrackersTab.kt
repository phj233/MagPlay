package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.TrackerRow
import top.phj233.magplay.ui.components.formatTrackerSummarySubtitle
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PlayerTrackersTab(
    isDark: Boolean,
    trackers: List<TrackerEntry>,
    isProbing: Boolean,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onAddClick: () -> Unit,
    onReannounce: () -> Unit,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    val glassStyle = GlassConfigPresets.resolveStyle(isDark)
    val glassMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
    val glassStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
    val accent = MagPlayPalette.accent(isDark)
    val enabledCount = trackers.count { it.enabled }
    val baseSummary = formatTrackerSummarySubtitle(trackers, defaultText = "修改后自动探测并更新节点")
    val summarySubtitle = if (isProbing) "$baseSummary · 探测中…" else baseSummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        // 固定顶部汇总卡片，不随下方列表滚动
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PreferenceIcon(
                    icon = MiuixIcons.Symbol.Link.toImageVector(),
                    tint = accent,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "已启用 $enabledCount / ${trackers.size}",
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = summarySubtitle,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                GlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onAddClick()
                    },
                    backdrop = backdrop,
                    style = glassStyle,
                    material = glassMaterial,
                    stroke = glassStroke,
                    surfaceAlpha = glassConfig.surfaceAlpha,
                    size = 38.dp,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = "添加 Tracker",
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                GlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onReannounce()
                    },
                    backdrop = backdrop,
                    style = glassStyle,
                    material = glassMaterial,
                    stroke = glassStroke,
                    surfaceAlpha = glassConfig.surfaceAlpha,
                    size = 38.dp,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                        contentDescription = "重新汇报 Tracker",
                        tint = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (trackers.isEmpty()) {
            GlassEmptyState(
                icon = MiuixIcons.Symbol.Link.toImageVector(),
                title = "暂无用户 Tracker",
                description = "点击右上角 + 添加自定义 Tracker 以加速节点发现。",
                isDark = isDark,
                actionText = "添加 Tracker",
                onAction = onAddClick,
            )
        } else {
            GlassGroup(
                isDark = isDark,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    // 底部留白放进列表内边距，避免外层裁切导致卡片下方出现大片空白
                    contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                ) {
                    itemsIndexed(trackers, key = { _, item -> item.url }) { idx, entry ->
                        TrackerRow(
                            entry = entry,
                            backdrop = backdrop,
                            isDark = isDark,
                            onToggle = { onToggleTracker(entry.url) },
                            onRemove = { onRemoveTracker(entry.url) },
                        )
                        if (idx < trackers.lastIndex) GlassInsetDivider(isDark)
                    }
                }
            }
        }
    }
}
