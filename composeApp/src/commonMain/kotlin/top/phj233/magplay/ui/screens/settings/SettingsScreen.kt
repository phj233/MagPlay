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
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassNavRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    onOpenTrackerManager: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val downloadDirState = rememberTextFieldState(initialText = settings.downloadDirectory)
    val accent = MagPlayPalette.accent(isDark)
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
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassSegmentedTabRow(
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
                            backdrop = backdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "自动检测剪贴板磁链",
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "切回解析页时自动识别 magnet 链接",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Switch(
                                checked = settings.autoDetectClipboard,
                                onCheckedChange = onAutoDetectClipboardChange,
                            )
                        }
                    }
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
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TranslucentGlassInput(
                            state = downloadDirState,
                            label = "保存路径",
                            isDark = isDark,
                        )
                        PrimaryGlassButton(
                            text = "保存目录",
                            isDark = isDark,
                            onClick = { onDownloadDirChange(downloadDirState.text.toString()) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(title = "高级与引擎")
                GlassGroup(isDark = isDark) {
                    GlassNavRow(
                        icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                        iconTint = accent,
                        title = "Tracker 管理",
                        subtitle = "批量添加、启停与同步公共推荐列表",
                        trailingValue = "$enabledTrackerCount / $totalTrackerCount",
                        onClick = onOpenTrackerManager,
                    )
                    GlassInsetDivider(isDark, startIndent = 62.dp)
                    GlassNavRow(
                        icon = MiuixIcons.Symbol.Info.toImageVector(),
                        iconTint = MagPlayPalette.success(isDark),
                        title = "关于与引擎状态",
                        subtitle = "librqbit 9.1.0 · 本地 HTTP Range 流媒体",
                        trailingValue = if (engineRunning) "运行中" else "待机",
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}
