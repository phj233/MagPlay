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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.AddTrackersSheet
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.TrackerRow
import top.phj233.magplay.ui.components.formatTrackerSummarySubtitle
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.platform.rememberTextFilePicker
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
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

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

    val glassConfig = LocalGlassConfig.current
    val glassStyle = GlassConfigPresets.resolveStyle(isDark)
    val glassMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
    val glassStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val writeClipboard = rememberClipboardWriter()
    val openFilePicker = rememberTextFilePicker { result ->
        result
            .onSuccess { content -> onAddTrackers(content) }
            .onFailure { err -> onNotify("读取文件失败: ${err.message}") }
    }
    val enabledCount = trackers.count { it.enabled }
    val summarySubtitle = formatTrackerSummarySubtitle(trackers, defaultText = "持久化存储 · 自动去重")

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
                        text = "已启用 $enabledCount / ${trackers.size}",
                        style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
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
                        showAddSheet = true
                    },
                    backdrop = backdrop,
                    style = glassStyle,
                    material = glassMaterial,
                    stroke = glassStroke,
                    surfaceAlpha = glassConfig.surfaceAlpha,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = "粘贴添加 Tracker",
                        tint = accent,
                    )
                }
                GlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        showActionsSheet = true
                    },
                    backdrop = backdrop,
                    style = glassStyle,
                    material = glassMaterial,
                    stroke = glassStroke,
                    surfaceAlpha = glassConfig.surfaceAlpha,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.toImageVector(),
                        contentDescription = "导入与管理操作",
                        tint = MiuixTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (trackers.isEmpty()) {
            GlassEmptyState(
                icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                title = "暂无 Tracker",
                description = "可点击右上角 + 粘贴添加，或在「更多」中从文件/URL 导入。",
                isDark = isDark,
                actionText = "同步推荐列表",
                onAction = onFetchBestTrackers,
            )
        } else {
            GlassSectionHeader(title = "Tracker 列表 (${trackers.size})")
            Spacer(modifier = Modifier.height(8.dp))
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
            onNotify("已复制 ${trackers.size} 条 TrackerList")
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
            title = "粘贴添加 Tracker",
            confirmText = "添加并去重",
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
