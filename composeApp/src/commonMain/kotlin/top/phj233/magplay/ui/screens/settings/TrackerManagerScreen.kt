package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.AddTrackersSheet
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.TrackerRow
import top.phj233.magplay.ui.components.formatTrackerSummarySubtitle
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.platform.rememberTextFilePicker
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_tracker_enabled_count
import top.phj233.magplay.generated.resources.tracker_actions_desc
import top.phj233.magplay.generated.resources.tracker_copied_list
import top.phj233.magplay.generated.resources.tracker_default_subtitle
import top.phj233.magplay.generated.resources.tracker_empty_desc
import top.phj233.magplay.generated.resources.tracker_empty_title
import top.phj233.magplay.generated.resources.tracker_list_section
import top.phj233.magplay.generated.resources.tracker_paste_add_confirm
import top.phj233.magplay.generated.resources.tracker_paste_add_desc
import top.phj233.magplay.generated.resources.tracker_paste_add_title
import top.phj233.magplay.generated.resources.tracker_read_file_failed
import top.phj233.magplay.generated.resources.tracker_sync_best_btn

/**
 * 二级页面：Tracker 管理。顶部「已启用」汇总卡片固定不动，
 * 下方列表在剩余高度内独立滚动，避免外层嵌套滚动冲突。
 */
@Composable
fun TrackerManagerScreen(
    isDark: Boolean,
    trackers: List<TrackerEntry>,
    autoUpdateTrackers: Boolean,
    trackerSubscriptionUrl: String,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onAddTrackers: (String) -> Unit,
    onImportFromUrl: (String) -> Unit,
    onSaveSubscription: (enabled: Boolean, url: String, syncNow: Boolean) -> Unit,
    onExportText: () -> String,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onFetchBestTrackers: () -> Unit,
    onResetTrackers: () -> Unit,
    onNotify: (String) -> Unit,
) {
    var showActionsSheet by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showUrlSheet by remember { mutableStateOf(false) }
    var showSubscriptionSheet by remember { mutableStateOf(false) }

    val accent = MagPlayPalette.accent(isDark)
    val writeClipboard = rememberClipboardWriter()
    val readFileFailedTpl = stringResource(Res.string.tracker_read_file_failed, "%1\$s")
    val copiedListMsg = stringResource(Res.string.tracker_copied_list, trackers.size)
    val openFilePicker = rememberTextFilePicker { result ->
        result
            .onSuccess { content -> onAddTrackers(content) }
            .onFailure { err -> onNotify(readFileFailedTpl.replace("%1\$s", err.message.orEmpty())) }
    }
    val enabledCount = trackers.count { it.enabled }
    val summarySubtitle = formatTrackerSummarySubtitle(trackers, defaultText = stringResource(Res.string.tracker_default_subtitle))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
            ),
    ) {
        // 固定顶部汇总卡片，不随下方列表滚动
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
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
                        style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = summarySubtitle,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                MagPlayGlassIconButton(
                    isDark = isDark,
                    backdrop = backdrop,
                    onClick = { showAddSheet = true },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = stringResource(Res.string.tracker_paste_add_desc),
                        tint = accent,
                    )
                }
                MagPlayGlassIconButton(
                    isDark = isDark,
                    backdrop = backdrop,
                    onClick = { showActionsSheet = true },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.toImageVector(),
                        contentDescription = stringResource(Res.string.tracker_actions_desc),
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (trackers.isEmpty()) {
            GlassEmptyState(
                icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                title = stringResource(Res.string.tracker_empty_title),
                description = stringResource(Res.string.tracker_empty_desc),
                isDark = isDark,
                actionText = stringResource(Res.string.tracker_sync_best_btn),
                onAction = onFetchBestTrackers,
            )
        } else {
            GlassSectionHeader(title = stringResource(Res.string.tracker_list_section, trackers.size))
            Spacer(modifier = Modifier.height(8.dp))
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

    TrackerActionsSheet(
        show = showActionsSheet,
        isDark = isDark,
        trackerCount = trackers.size,
        autoUpdateEnabled = autoUpdateTrackers,
        backdrop = pageBackdrop,
        onDismiss = { showActionsSheet = false },
        onFetchBest = onFetchBestTrackers,
        onPickFile = openFilePicker,
        onOpenUrlImport = { showUrlSheet = true },
        onOpenSubscription = { showSubscriptionSheet = true },
        onExportCopy = {
            writeClipboard(onExportText())
            onNotify(copiedListMsg)
        },
        onResetDefaults = onResetTrackers,
    )

    if (showSubscriptionSheet) {
        TrackerSubscriptionSheet(
            show = true,
            isDark = isDark,
            initialEnabled = autoUpdateTrackers,
            initialUrl = trackerSubscriptionUrl,
            backdrop = pageBackdrop,
            onDismiss = { showSubscriptionSheet = false },
            onSave = onSaveSubscription,
        )
    }

    if (showAddSheet) {
        AddTrackersSheet(
            show = true,
            isDark = isDark,
            backdrop = pageBackdrop,
            title = stringResource(Res.string.tracker_paste_add_title),
            confirmText = stringResource(Res.string.tracker_paste_add_confirm),
            onDismiss = { showAddSheet = false },
            onConfirm = onAddTrackers,
        )
    }

    if (showUrlSheet) {
        ImportTrackerUrlSheet(
            show = true,
            isDark = isDark,
            backdrop = pageBackdrop,
            onDismiss = { showUrlSheet = false },
            onImport = onImportFromUrl,
        )
    }
}
