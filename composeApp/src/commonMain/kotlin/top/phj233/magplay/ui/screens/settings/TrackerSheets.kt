package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.DefaultTrackers
import top.phj233.magplay.ui.components.GlassDialogActionRow
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * Tracker 管理操作抽屉（同步、本地导入、URL 导入、导出复制、恢复默认）。
 */
@Composable
internal fun TrackerActionsSheet(
    show: Boolean,
    isDark: Boolean,
    trackerCount: Int,
    autoUpdateEnabled: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onFetchBest: () -> Unit,
    onPickFile: () -> Unit,
    onOpenUrlImport: () -> Unit,
    onOpenSubscription: () -> Unit,
    onExportCopy: () -> Unit,
    onResetDefaults: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = "TrackerList 操作",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            ArrowPreference(
                title = "同步公共推荐列表",
                summary = "拉取 XIU2 TrackersList best.txt",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onDismiss()
                    onFetchBest()
                },
            )
            ArrowPreference(
                title = "从本地文件导入",
                summary = "选择 .txt 或 .list 文本文件",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Import.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onDismiss()
                    onPickFile()
                },
            )
            ArrowPreference(
                title = "从 URL 导入",
                summary = "支持任意纯文本 TrackerList 订阅链接",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Link.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onDismiss()
                    onOpenUrlImport()
                },
            )
            ArrowPreference(
                title = "自动订阅更新",
                summary = if (autoUpdateEnabled) "已开启 · 每 24 小时后台静默同步" else "未开启 · 点击配置订阅 URL",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Settings.toImageVector(),
                        tint = if (autoUpdateEnabled) MagPlayPalette.success(isDark) else accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onDismiss()
                    onOpenSubscription()
                },
            )
            ArrowPreference(
                title = "导出并复制全部",
                summary = "复制 $trackerCount 条到系统剪贴板",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Copy.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onDismiss()
                    onExportCopy()
                },
            )
            ArrowPreference(
                title = "恢复默认列表",
                summary = "重置为内置公共 Tracker",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Reset.toImageVector(),
                        tint = MagPlayPalette.warning(isDark),
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Reject)
                    onDismiss()
                    onResetDefaults()
                },
            )
        }
    }
}

/**
 * 从订阅 URL 拉取 TrackerList 的底部弹层。
 */
@Composable
internal fun ImportTrackerUrlSheet(
    show: Boolean,
    isDark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    val urlState = rememberTextFieldState(
        initialText = "https://cdn.jsdmirror.com/gh/XIU2/TrackersListCollection/all.txt",
    )
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = "从 URL 导入 TrackerList",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslucentGlassInput(
                state = urlState,
                label = "https://.../trackers.txt",
                isDark = isDark,
            )
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = "下载并持久化",
                onDismiss = onDismiss,
                onConfirm = {
                    onImport(urlState.text.toString())
                    onDismiss()
                },
            )
        }
    }
}

/**
 * 配置公共 TrackerList 订阅 URL 与启动 24h 自动同步开关。
 */
@Composable
internal fun TrackerSubscriptionSheet(
    show: Boolean,
    isDark: Boolean,
    initialEnabled: Boolean,
    initialUrl: String,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, url: String, syncNow: Boolean) -> Unit,
) {
    var enabled by remember(initialEnabled) { mutableStateOf(initialEnabled) }
    val urlState = rememberTextFieldState(
        initialText = initialUrl.ifBlank { DefaultTrackers.BEST_TRACKERS_URL },
    )
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = "自动订阅更新",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SwitchPreference(
                title = "启动时自动更新",
                summary = "每 24 小时后台拉取并合并去重公共 Tracker",
                checked = enabled,
                onCheckedChange = { enabled = it },
            )
            TranslucentGlassInput(
                state = urlState,
                label = "https://.../best.txt",
                isDark = isDark,
            )
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = "保存并同步",
                onDismiss = onDismiss,
                onConfirm = {
                    onSave(enabled, urlState.text.toString(), true)
                    onDismiss()
                },
            )
        }
    }
}
