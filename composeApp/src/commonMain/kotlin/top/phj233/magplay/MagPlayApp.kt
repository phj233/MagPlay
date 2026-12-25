package top.phj233.magplay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.ui.screens.downloads.DownloadsScreen
import top.phj233.magplay.ui.screens.history.HistoryScreen
import top.phj233.magplay.ui.screens.home.HomeScreen
import top.phj233.magplay.ui.screens.parse.ParseScreen
import top.phj233.magplay.ui.screens.player.VideoPlayerScreen
import top.phj233.magplay.ui.screens.settings.SettingsScreen
import top.phj233.magplay.ui.state.DownloadsViewModel
import top.phj233.magplay.ui.state.HistoryViewModel
import top.phj233.magplay.ui.state.MagnetViewModel
import top.phj233.magplay.ui.state.SettingsViewModel
import top.phj233.magplay.ui.theme.LiquidAmbientBackdrop
import top.phj233.magplay.ui.theme.LiquidGlassTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class SubRoute {
    NONE,
    PARSE,
    PLAYER,
}

@Composable
fun MagPlayApp() {
    val magnetVm: MagnetViewModel = koinViewModel()
    val historyVm: HistoryViewModel = koinViewModel()
    val downloadsVm: DownloadsViewModel = koinViewModel()
    val settingsVm: SettingsViewModel = koinViewModel()

    val magnetState by magnetVm.uiState.collectAsState()
    val historyItems by historyVm.filteredHistory.collectAsState()
    val historyQuery by historyVm.query.collectAsState()
    val downloadsState by downloadsVm.uiState.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val trackers by settingsVm.trackers.collectAsState()
    val settingsMessage by settingsVm.statusMessage.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var subRoute by remember { mutableStateOf(SubRoute.NONE) }
    var lastMagnetLink by remember { mutableStateOf("") }

    val navItems = remember {
        listOf(
            GlassNavigationItem(MiuixIcons.Symbol.Search.toImageVector(), "解析"),
            GlassNavigationItem(MiuixIcons.Symbol.Recent.toImageVector(), "历史"),
            GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), "下载"),
            GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), "设置"),
        )
    }

    val activeToast = magnetState.toastMessage ?: downloadsState.message ?: settingsMessage
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2_600)
            magnetVm.consumeToast()
            downloadsVm.consumeMessage()
            settingsVm.consumeMessage()
        }
    }

    val pageTitle = when (subRoute) {
        SubRoute.PARSE -> "解析结果"
        SubRoute.PLAYER -> "边下边播"
        SubRoute.NONE -> when (selectedTab) {
            0 -> "MagPlay"
            1 -> "解析历史"
            2 -> "下载管理"
            else -> "设置"
        }
    }

    val openParse: (String) -> Unit = { link ->
        lastMagnetLink = link
        subRoute = SubRoute.PARSE
        magnetVm.parse(link)
    }

    LiquidGlassTheme(themeMode = settings.themeMode) { isDark ->
        LiquidAmbientBackdrop(isDark = isDark) { backdrop ->
            val innerPadding = PaddingValues(
                top = 96.dp,
                bottom = if (subRoute == SubRoute.NONE) 92.dp else 16.dp,
            )

            Box(modifier = Modifier.fillMaxSize()) {
                when (subRoute) {
                    SubRoute.PARSE -> ParseScreen(
                        uiState = magnetState,
                        backdrop = backdrop,
                        contentPadding = innerPadding,
                        onRetry = { if (lastMagnetLink.isNotBlank()) magnetVm.parse(lastMagnetLink) },
                        onReannounce = magnetVm::reannounce,
                        onStreamFile = { info, index ->
                            magnetVm.startStream(info, index) {
                                subRoute = SubRoute.PLAYER
                            }
                        },
                        onDownloadFile = { info, index ->
                            magnetVm.startDownload(info, index)
                        },
                    )

                    SubRoute.PLAYER -> {
                        val stream = magnetState.activeStream
                        if (stream != null) {
                            VideoPlayerScreen(
                                stream = stream,
                                contentPadding = innerPadding,
                                onRefreshStats = magnetVm::refreshActiveStream,
                                onReannounce = magnetVm::reannounce,
                            )
                        }
                    }

                    SubRoute.NONE -> when (selectedTab) {
                        0 -> HomeScreen(
                            autoDetectClipboard = settings.autoDetectClipboard,
                            recentHistory = historyItems,
                            backdrop = backdrop,
                            contentPadding = innerPadding,
                            onParseMagnet = openParse,
                            onOpenHistory = { selectedTab = 1 },
                        )

                        1 -> HistoryScreen(
                            items = historyItems,
                            query = historyQuery,
                            backdrop = backdrop,
                            contentPadding = innerPadding,
                            onQueryChange = historyVm::updateQuery,
                            onAddManual = historyVm::addManual,
                            onUpdateEntry = historyVm::updateEntry,
                            onDeleteEntry = historyVm::deleteEntry,
                            onReparse = openParse,
                        )

                        2 -> DownloadsScreen(
                            tasks = downloadsState.tasks,
                            backdrop = backdrop,
                            contentPadding = innerPadding,
                            onRefresh = downloadsVm::refreshNow,
                            onTogglePause = downloadsVm::togglePause,
                            onReannounce = downloadsVm::reannounce,
                            onDelete = { task -> downloadsVm.delete(task, deleteFiles = false) },
                        )

                        else -> SettingsScreen(
                            settings = settings,
                            trackers = trackers,
                            backdrop = backdrop,
                            contentPadding = innerPadding,
                            onThemeModeChange = settingsVm::setThemeMode,
                            onDownloadDirChange = settingsVm::setDownloadDir,
                            onAutoDetectClipboardChange = settingsVm::setAutoDetectClipboard,
                            onAddTrackers = settingsVm::addTrackers,
                            onToggleTracker = settingsVm::toggleTracker,
                            onRemoveTracker = settingsVm::removeTracker,
                            onFetchBestTrackers = settingsVm::fetchBestTrackers,
                            onResetTrackers = settingsVm::resetTrackers,
                        )
                    }
                }

                GlassTopAppBar(
                    title = pageTitle,
                    backdrop = backdrop,
                    expandable = false,
                    progressiveBlur = true,
                    navigationIcon = {
                        if (subRoute != SubRoute.NONE) {
                            GlassIconButton(
                                onClick = {
                                    subRoute = if (subRoute == SubRoute.PLAYER) SubRoute.PARSE else SubRoute.NONE
                                },
                                backdrop = backdrop,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                    contentDescription = "返回",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )

                if (subRoute == SubRoute.NONE) {
                    GlassNavigationBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        backdrop = backdrop,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }

                if (activeToast != null) {
                    LiquidGlassSectionCard(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 84.dp, start = 24.dp, end = 24.dp),
                    ) {
                        Text(
                            text = activeToast,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }
}
