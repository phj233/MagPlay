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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.TrackerRow
import top.phj233.magplay.ui.components.formatTrackerSummarySubtitle
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.downloads_reannounce_action
import top.phj233.magplay.generated.resources.player_tracker_add
import top.phj233.magplay.generated.resources.player_tracker_auto_probe_hint
import top.phj233.magplay.generated.resources.player_tracker_empty_desc
import top.phj233.magplay.generated.resources.player_tracker_empty_title
import top.phj233.magplay.generated.resources.player_tracker_enabled_count
import top.phj233.magplay.generated.resources.player_tracker_probing_suffix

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
    val accent = MagPlayPalette.accent(isDark)
    val enabledCount = trackers.count { it.enabled }
    val baseSummary = formatTrackerSummarySubtitle(trackers, defaultText = stringResource(Res.string.player_tracker_auto_probe_hint))
    val summarySubtitle = if (isProbing) "$baseSummary (${stringResource(Res.string.player_tracker_probing_suffix)})" else baseSummary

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
                        text = stringResource(Res.string.player_tracker_enabled_count, enabledCount, trackers.size),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = summarySubtitle,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                MagPlayGlassIconButton(
                    isDark = isDark,
                    backdrop = backdrop,
                    size = 38.dp,
                    onClick = onAddClick,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = stringResource(Res.string.player_tracker_add),
                        tint = accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                MagPlayGlassIconButton(
                    isDark = isDark,
                    backdrop = backdrop,
                    size = 38.dp,
                    onClick = onReannounce,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                        contentDescription = stringResource(Res.string.downloads_reannounce_action),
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
                title = stringResource(Res.string.player_tracker_empty_title),
                description = stringResource(Res.string.player_tracker_empty_desc),
                isDark = isDark,
                actionText = stringResource(Res.string.player_tracker_add),
                onAction = onAddClick,
            )
        } else {
            GlassGroup(
                isDark = isDark,
                modifier = Modifier.weight(1f, fill = false),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .scrollEndHaptic(),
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
