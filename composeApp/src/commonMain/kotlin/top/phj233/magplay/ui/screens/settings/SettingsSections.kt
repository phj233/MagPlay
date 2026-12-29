package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.settings_about_summary_running
import top.phj233.magplay.generated.resources.settings_about_summary_standby
import top.phj233.magplay.generated.resources.settings_engine_summary_base
import top.phj233.magplay.generated.resources.settings_engine_summary_mcp
import top.phj233.magplay.generated.resources.settings_tracker_summary_auto
import top.phj233.magplay.generated.resources.settings_tracker_summary_manual
import top.phj233.magplay.i18n.AppLanguage
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.platform.StoragePermissionState
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Glasses
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Video
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.phj233.magplay.generated.resources.settings_about_title
import top.phj233.magplay.generated.resources.settings_auto_clipboard_summary
import top.phj233.magplay.generated.resources.settings_auto_clipboard_title
import top.phj233.magplay.generated.resources.settings_engine_title
import top.phj233.magplay.generated.resources.settings_glass_summary
import top.phj233.magplay.generated.resources.settings_glass_title
import top.phj233.magplay.generated.resources.settings_language_en
import top.phj233.magplay.generated.resources.settings_language_system
import top.phj233.magplay.generated.resources.settings_language_title
import top.phj233.magplay.generated.resources.settings_language_zh_cn
import top.phj233.magplay.generated.resources.settings_player_summary
import top.phj233.magplay.generated.resources.settings_player_title
import top.phj233.magplay.generated.resources.settings_section_about
import top.phj233.magplay.generated.resources.settings_section_appearance
import top.phj233.magplay.generated.resources.settings_section_general
import top.phj233.magplay.generated.resources.settings_section_network_engine
import top.phj233.magplay.generated.resources.settings_section_playback_storage
import top.phj233.magplay.generated.resources.settings_storage_title
import top.phj233.magplay.generated.resources.settings_theme_dark
import top.phj233.magplay.generated.resources.settings_theme_light
import top.phj233.magplay.generated.resources.settings_theme_system
import top.phj233.magplay.generated.resources.settings_tracker_title

@Composable
internal fun SettingsAppearanceSection(
    isDark: Boolean,
    accent: Color,
    themeMode: ThemeMode,
    backdrop: Backdrop,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenGlassAppearance: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    val themeIndex = when (themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }
    val presetNames = GlassConfigPresets.presetNames()
    val currentPresetName = presetNames[GlassConfigPresets.normalizePresetIndex(glassConfig.presetIndex)]

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.settings_section_appearance))
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            MagPlayGlassSegmentedTabRow(
                tabs = listOf(stringResource(Res.string.settings_theme_system), stringResource(Res.string.settings_theme_light), stringResource(Res.string.settings_theme_dark)),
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
                title = stringResource(Res.string.settings_glass_title),
                summary = stringResource(Res.string.settings_glass_summary, currentPresetName, glassConfig.blurRadiusDp.toInt()),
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
        }
    }
}

@Composable
internal fun SettingsGeneralSection(
    isDark: Boolean,
    accent: Color,
    settings: AppSettings,
    pageBackdrop: Backdrop,
    onLanguageChange: (AppLanguage) -> Unit,
    onAutoDetectClipboardChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val languageItems = listOf(stringResource(Res.string.settings_language_system), stringResource(Res.string.settings_language_zh_cn), stringResource(Res.string.settings_language_en))
    val languageIndex = when (settings.language) {
        AppLanguage.SYSTEM -> 0
        AppLanguage.ZH_CN -> 1
        AppLanguage.EN -> 2
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.settings_section_general))
        GlassGroup(isDark = isDark) {
            GlassDropdownPreference(
                title = stringResource(Res.string.settings_language_title),
                items = languageItems,
                selectedIndex = languageIndex,
                backdrop = pageBackdrop,
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Translate.toImageVector(),
                        tint = accent,
                    )
                },
                onSelectedIndexChange = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onLanguageChange(
                        when (idx) {
                            1 -> AppLanguage.ZH_CN
                            2 -> AppLanguage.EN
                            else -> AppLanguage.SYSTEM
                        },
                    )
                },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.settings_auto_clipboard_title),
                summary = stringResource(Res.string.settings_auto_clipboard_summary),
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

@Composable
internal fun SettingsPlaybackStorageSection(
    isDark: Boolean,
    accent: Color,
    settings: AppSettings,
    storagePermission: StoragePermissionState,
    onOpenPlayerSettings: () -> Unit,
    onOpenStorageSheet: () -> Unit,
    onRequestStoragePermission: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.settings_section_playback_storage))
        GlassGroup(isDark = isDark) {
            ArrowPreference(
                title = stringResource(Res.string.settings_player_title),
                summary = stringResource(Res.string.settings_player_summary, settings.playerConfig.autoHideDelaySec),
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
                title = stringResource(Res.string.settings_storage_title),
                summary = settings.downloadDirectory,
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.FolderFill.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onOpenStorageSheet()
                },
            )
            if (storagePermission.needsRequest) {
                GlassInsetDivider(isDark)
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
                        onRequestStoragePermission()
                    },
                )
            }
        }
    }
}

@Composable
internal fun SettingsNetworkEngineSection(
    isDark: Boolean,
    accent: Color,
    settings: AppSettings,
    enabledTrackerCount: Int,
    totalTrackerCount: Int,
    onOpenTrackerManager: () -> Unit,
    onOpenEnginePerformance: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.settings_section_network_engine))
        GlassGroup(isDark = isDark) {
            ArrowPreference(
                title = stringResource(Res.string.settings_tracker_title),
                summary = if (settings.autoUpdateTrackers) {
                    stringResource(Res.string.settings_tracker_summary_auto, enabledTrackerCount, totalTrackerCount)
                } else {
                    stringResource(Res.string.settings_tracker_summary_manual, enabledTrackerCount, totalTrackerCount)
                },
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
                title = stringResource(Res.string.settings_engine_title),
                summary = if (settings.engineConfig.enableMcpServer) {
                    stringResource(
                        Res.string.settings_engine_summary_mcp,
                        settings.engineConfig.peerLimit,
                        settings.engineConfig.maxRequestWindow,
                    )
                } else {
                    stringResource(
                        Res.string.settings_engine_summary_base,
                        settings.engineConfig.peerLimit,
                        settings.engineConfig.maxRequestWindow,
                    )
                },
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
        }
    }
}

@Composable
internal fun SettingsAboutSection(
    isDark: Boolean,
    accent: Color,
    version: String,
    engineRunning: Boolean,
    onOpenAbout: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.settings_section_about))
        GlassGroup(isDark = isDark) {
            ArrowPreference(
                title = stringResource(Res.string.settings_about_title),
                summary = if (engineRunning) {
                    stringResource(Res.string.settings_about_summary_running, version)
                } else {
                    stringResource(Res.string.settings_about_summary_standby, version)
                },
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
