package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.platform.rememberFolderPicker
import top.phj233.magplay.ui.platform.rememberStoragePermissionController
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Glasses
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Video
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SettingsScreen(
    isDark: Boolean,
    settings: AppSettings,
    enabledTrackerCount: Int,
    totalTrackerCount: Int,
    engineRunning: Boolean,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDownloadDirChange: (String) -> Unit,
    onAutoDetectClipboardChange: (Boolean) -> Unit,
    onOpenGlassAppearance: () -> Unit,
    onOpenPlayerSettings: () -> Unit,
    onOpenEnginePerformance: () -> Unit,
    onOpenTrackerManager: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val downloadDirState = rememberTextFieldState(initialText = settings.downloadDirectory)
    val glassConfig = LocalGlassConfig.current
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val openFolderPicker = rememberFolderPicker { selected ->
        downloadDirState.setTextAndPlaceCursorAtEnd(selected)
        onDownloadDirChange(selected)
    }
    val (storagePermission, requestStoragePermission) = rememberStoragePermissionController()
    LaunchedEffect(settings.downloadDirectory) {
        if (downloadDirState.text.toString() != settings.downloadDirectory) {
            downloadDirState.setTextAndPlaceCursorAtEnd(settings.downloadDirectory)
        }
    }

    val themeIndex = when (settings.themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "外观")
                GlassGroup(
                    isDark = isDark,
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    MagPlayGlassSegmentedTabRow(
                        tabs = listOf("跟随系统", "浅色", "深色"),
                        selectedIndex = themeIndex,
                        onSelect = { idx ->
                            onThemeModeChange(
                                when (idx) {
                                    1 -> ThemeMode.LIGHT
                                    2 -> ThemeMode.DARK
                                    else -> ThemeMode.SYSTEM
                                },
                            )
                        },
                        isDark = isDark,
                        backdrop = backdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    GlassInsetDivider(isDark)
                    ArrowPreference(
                        title = "Glass 外观与实时预览",
                        summary = "${GlassConfigPresets.presetNames[GlassConfigPresets.normalizePresetIndex(glassConfig.presetIndex)]} · 模糊 ${glassConfig.blurRadiusDp.toInt()}dp",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Glasses.toImageVector(),
                                tint = accent,
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpenGlassAppearance()
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "自动检测剪贴板磁链",
                        summary = "切回解析页时自动识别 magnet 链接",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Paste.toImageVector(),
                                tint = accent,
                            )
                        },
                        checked = settings.autoDetectClipboard,
                        onCheckedChange = onAutoDetectClipboardChange,
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "下载存储")
                GlassGroup(
                    isDark = isDark,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TranslucentGlassInput(
                            state = downloadDirState,
                            label = "保存路径",
                            isDark = isDark,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
                        )
                        Text(
                            text = "变更目录时会自动迁移旧文件，并确保创建 MagPlay 子目录。",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SecondaryGlassButton(
                                text = "选择文件夹",
                                icon = MiuixIcons.Symbol.Folder.toImageVector(),
                                isDark = isDark,
                                onClick = openFolderPicker,
                                modifier = Modifier.weight(1f),
                            )
                            PrimaryGlassButton(
                                text = "保存并迁移",
                                icon = MiuixIcons.Symbol.Save.toImageVector(),
                                isDark = isDark,
                                onClick = { onDownloadDirChange(downloadDirState.text.toString()) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (storagePermission.needsRequest) {
                    GlassGroup(isDark = isDark) {
                        ArrowPreference(
                            title = storagePermission.title,
                            summary = storagePermission.summary,
                            startAction = {
                                PreferenceIcon(
                                    icon = MiuixIcons.Symbol.Folder.toImageVector(),
                                    tint = MagPlayPalette.warning(isDark),
                                )
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                requestStoragePermission()
                            },
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "高级与引擎")
                GlassGroup(isDark = isDark) {
                    ArrowPreference(
                        title = "播放与手势",
                        summary = "自动隐藏 ${settings.playerConfig.autoHideDelaySec}s · 横滑/亮度/音量 · 中文字幕优化",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Video.toImageVector(),
                                tint = accent,
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpenPlayerSettings()
                        },
                    )
                    GlassInsetDivider(isDark)
                    ArrowPreference(
                        title = "并发与性能参数",
                        summary = "${settings.engineConfig.peerLimit} 节点 · 窗口 ${settings.engineConfig.maxRequestWindow} · 多线程与限速",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Tune.toImageVector(),
                                tint = accent,
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpenEnginePerformance()
                        },
                    )
                    GlassInsetDivider(isDark)
                    ArrowPreference(
                        title = "Tracker 管理",
                        summary = "已启用 $enabledTrackerCount / $totalTrackerCount · 支持文件与 URL 导入",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Link.toImageVector(),
                                tint = accent,
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpenTrackerManager()
                        },
                    )
                    GlassInsetDivider(isDark)
                    ArrowPreference(
                        title = "关于与引擎状态",
                        summary = if (engineRunning) "libtorrent 2.1.3 · 运行中" else "libtorrent 2.1.3 · 待机",
                        startAction = {
                            PreferenceIcon(
                                icon = MiuixIcons.Symbol.Info.toImageVector(),
                                tint = if (engineRunning) MagPlayPalette.success(isDark) else accent,
                            )
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onOpenAbout()
                        },
                    )
                }
            }
        }
    }
}
