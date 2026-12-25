package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.GlassSectionTitle
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    settings: AppSettings,
    trackers: List<TrackerEntry>,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDownloadDirChange: (String) -> Unit,
    onAutoDetectClipboardChange: (Boolean) -> Unit,
    onAddTrackers: (String) -> Unit,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onFetchBestTrackers: () -> Unit,
    onResetTrackers: () -> Unit,
) {
    val downloadDirState = rememberTextFieldState(initialText = settings.downloadDirectory)
    val trackerState = rememberTextFieldState()
    LaunchedEffect(settings.downloadDirectory) {
        if (downloadDirState.text.toString() != settings.downloadDirectory) {
            downloadDirState.setTextAndPlaceCursorAtEnd(settings.downloadDirectory)
        }
    }
    val themeLabels = listOf("跟随系统", "浅色", "深色")
    val themeIndex = when (settings.themeMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        ThemeMode.DARK -> 2
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { GlassSectionTitle("外观与行为", "全量 Miuix Glass · 对齐 iOS Liquid Glass") }

        item {
            LiquidGlassSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSegmentedTabRow(
                        tabs = themeLabels,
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
                        Text(
                            text = "启动时自动检测剪贴板磁链",
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Switch(
                            checked = settings.autoDetectClipboard,
                            onCheckedChange = onAutoDetectClipboardChange,
                        )
                    }
                    GlassTextField(
                        state = downloadDirState,
                        label = "下载目录",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { onDownloadDirChange(downloadDirState.text.toString()) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("保存下载目录")
                    }
                }
            }
        }

        item { GlassSectionTitle("Tracker 管理", "支持批量添加、启停与同步公共 best.txt") }

        item {
            LiquidGlassSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(
                        state = trackerState,
                        label = "每行一个 udp:// 或 http(s):// Tracker",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                onAddTrackers(trackerState.text.toString())
                                trackerState.clearText()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("添加")
                        }
                        Button(onClick = onFetchBestTrackers, modifier = Modifier.weight(1f)) {
                            Text("同步推荐")
                        }
                        Button(onClick = onResetTrackers, modifier = Modifier.weight(1f)) {
                            Text("重置")
                        }
                    }
                }
            }
        }

        items(trackers, key = { it.url }) { entry ->
            LiquidGlassSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = entry.url,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = entry.enabled,
                        onCheckedChange = { onToggleTracker(entry.url) },
                    )
                    GlassIconButton(onClick = { onRemoveTracker(entry.url) }, backdrop = backdrop) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                            contentDescription = "删除 Tracker",
                            tint = MiuixTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
