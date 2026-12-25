package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
                            text = "修改后可点击右侧重新汇报生效",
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
        }

        if (trackers.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Link.toImageVector(),
                    title = "暂无用户 Tracker",
                    description = "点击右上角 + 添加自定义 Tracker 以加速节点发现。",
                    isDark = isDark,
                    actionText = "添加 Tracker",
                    onAction = onAddClick,
                )
            }
        } else {
            item {
                GlassGroup(isDark = isDark) {
                    trackers.forEachIndexed { idx, entry ->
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
