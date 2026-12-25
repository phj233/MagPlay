package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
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
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * Tracker 管理操作抽屉（同步、本地导入、URL 导入、导出复制、恢复默认）。
 */
@Composable
internal fun TrackerActionsSheet(
    show: Boolean,
    isDark: Boolean,
    trackerCount: Int,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onFetchBest: () -> Unit,
    onPickFile: () -> Unit,
    onOpenUrlImport: () -> Unit,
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
