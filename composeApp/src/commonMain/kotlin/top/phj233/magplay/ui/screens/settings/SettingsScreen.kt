package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.phj233.magplay.i18n.AppLanguage
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.ui.platform.rememberStoragePermissionController
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val APP_VERSION = "0.7.0"

/**
 * 设置主页编排壳，各独立分区拆分为同包 SettingsSections.kt，目录迁移弹层为 DownloadStorageSheet.kt。
 */
@Composable
fun SettingsScreen(
    isDark: Boolean,
    settings: AppSettings,
    enabledTrackerCount: Int,
    totalTrackerCount: Int,
    engineRunning: Boolean,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onDownloadDirChange: (String) -> Unit,
    onAutoDetectClipboardChange: (Boolean) -> Unit,
    onOpenGlassAppearance: () -> Unit,
    onOpenPlayerSettings: () -> Unit,
    onOpenEnginePerformance: () -> Unit,
    onOpenTrackerManager: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val accent = MagPlayPalette.accent(isDark)
    val (storagePermission, requestStoragePermission) = rememberStoragePermissionController()
    var showStorageSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            SettingsAppearanceSection(
                isDark = isDark,
                accent = accent,
                themeMode = settings.themeMode,
                backdrop = backdrop,
                onThemeModeChange = onThemeModeChange,
                onOpenGlassAppearance = onOpenGlassAppearance,
            )
        }
        item {
            SettingsGeneralSection(
                isDark = isDark,
                accent = accent,
                settings = settings,
                pageBackdrop = pageBackdrop,
                onLanguageChange = onLanguageChange,
                onAutoDetectClipboardChange = onAutoDetectClipboardChange,
            )
        }
        item {
            SettingsPlaybackStorageSection(
                isDark = isDark,
                accent = accent,
                settings = settings,
                storagePermission = storagePermission,
                onOpenPlayerSettings = onOpenPlayerSettings,
                onOpenStorageSheet = { showStorageSheet = true },
                onRequestStoragePermission = requestStoragePermission,
            )
        }
        item {
            SettingsNetworkEngineSection(
                isDark = isDark,
                accent = accent,
                settings = settings,
                enabledTrackerCount = enabledTrackerCount,
                totalTrackerCount = totalTrackerCount,
                onOpenTrackerManager = onOpenTrackerManager,
                onOpenEnginePerformance = onOpenEnginePerformance,
            )
        }
        item {
            SettingsAboutSection(
                isDark = isDark,
                accent = accent,
                version = APP_VERSION,
                engineRunning = engineRunning,
                onOpenAbout = onOpenAbout,
            )
        }
    }

    if (showStorageSheet) {
        DownloadStorageSheet(
            show = true,
            isDark = isDark,
            currentDirectory = settings.downloadDirectory,
            backdrop = pageBackdrop,
            onDismiss = { showStorageSheet = false },
            onSaveDirectory = onDownloadDirChange,
        )
    }
}
