package top.phj233.magplay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.screens.downloads.DownloadDetailScreen
import top.phj233.magplay.ui.screens.downloads.DownloadsScreen
import top.phj233.magplay.ui.screens.history.HistoryScreen
import top.phj233.magplay.ui.screens.home.HomeScreen
import top.phj233.magplay.ui.screens.parse.ParseScreen
import top.phj233.magplay.ui.screens.player.VideoPlayerScreen
import top.phj233.magplay.ui.screens.settings.AboutEngineScreen
import top.phj233.magplay.ui.screens.settings.SettingsScreen
import top.phj233.magplay.ui.screens.settings.TrackerManagerScreen
import top.phj233.magplay.ui.state.DownloadsViewModel
import top.phj233.magplay.ui.state.HistoryViewModel
import top.phj233.magplay.ui.state.MagnetViewModel
import top.phj233.magplay.ui.state.SettingsViewModel
import top.phj233.magplay.ui.platform.SystemBarsAppearance
import top.phj233.magplay.ui.theme.LiquidBackdropScene
import top.phj233.magplay.ui.theme.LiquidGlassTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 一/二/三级页面导航路由栈。
 */
private sealed interface AppRoute {
    data object Root : AppRoute
    data class ParseDetail(val magnetLink: String) : AppRoute
    data class DownloadDetail(val infoHash: String) : AppRoute
    data object TrackerManager : AppRoute
    data object AboutEngine : AppRoute
    data class VideoPlayer(val infoHash: String, val fileIndex: Int) : AppRoute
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
    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Root) }
    var localToast by remember { mutableStateOf<String?>(null) }

    val currentRoute = backStack.last()
    val isRoot = currentRoute == AppRoute.Root
    val isPlayer = currentRoute is AppRoute.VideoPlayer

    val push: (AppRoute) -> Unit = { route -> backStack.add(route) }
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    val navItems = remember {
        listOf(
            GlassNavigationItem(MiuixIcons.Symbol.Search.toImageVector(), "解析"),
            GlassNavigationItem(MiuixIcons.Symbol.Recent.toImageVector(), "历史"),
            GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), "下载"),
            GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), "设置"),
        )
    }

    val activeToast = localToast ?: magnetState.toastMessage ?: downloadsState.message ?: settingsMessage
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2_400)
            localToast = null
            magnetVm.consumeToast()
            downloadsVm.consumeMessage()
            settingsVm.consumeMessage()
        }
    }

    val pageTitle = when (currentRoute) {
        AppRoute.Root -> when (selectedTab) {
            0 -> "MagPlay"
            1 -> "历史"
            2 -> "下载"
            else -> "设置"
        }
        is AppRoute.ParseDetail -> "解析结果"
        is AppRoute.DownloadDetail -> "任务详情"
        AppRoute.TrackerManager -> "Tracker 管理"
        AppRoute.AboutEngine -> "关于与引擎"
        is AppRoute.VideoPlayer -> "边下边播"
    }

    val openParse: (String) -> Unit = { link ->
        push(AppRoute.ParseDetail(link))
        magnetVm.parse(link)
    }

    LiquidGlassTheme(themeMode = settings.themeMode) { isDark ->
        val effectiveDark = isDark || isPlayer
        SystemBarsAppearance(isDark = effectiveDark)
        val contentBackdrop = rememberLayerBackdrop()
        val pageBackdrop = rememberLayerBackdrop()

        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val innerPadding = PaddingValues(
            top = statusTop + 62.dp,
            bottom = if (isRoot) navBottom + 86.dp else navBottom + 16.dp,
        )

        Box(modifier = Modifier.fillMaxSize()) {
            // 第一层（pageBackdrop）：包含内容与导航栏，供弹窗 / BottomSheet 实时穿透折射
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(pageBackdrop),
            ) {
                // 第二层（contentBackdrop）：同时包裹环境光背景与全部可滚动页面内容，
                // 让顶栏与悬浮底部导航栏真正折射并穿透滚动经过的内容！
                LiquidBackdropScene(
                    backdrop = contentBackdrop,
                    isDark = effectiveDark,
                ) {
                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            if (targetState == AppRoute.Root) {
                                (fadeIn() + slideInHorizontally { -it / 6 }) togetherWith
                                    (fadeOut() + slideOutHorizontally { it / 6 })
                            } else {
                                (fadeIn() + slideInHorizontally { it / 6 }) togetherWith
                                    (fadeOut() + slideOutHorizontally { -it / 6 })
                            }
                        },
                        label = "MagPlayRouteTransition",
                    ) { route ->
                        when (route) {
                            AppRoute.Root -> when (selectedTab) {
                                0 -> HomeScreen(
                                    isDark = isDark,
                                    autoDetectClipboard = settings.autoDetectClipboard,
                                    recentHistory = historyItems,
                                    activeTasks = downloadsState.tasks,
                                    contentPadding = innerPadding,
                                    onParseMagnet = openParse,
                                    onOpenHistory = { selectedTab = 1 },
                                    onOpenDownloadDetail = { hash -> push(AppRoute.DownloadDetail(hash)) },
                                )

                                1 -> HistoryScreen(
                                    isDark = isDark,
                                    items = historyItems,
                                    query = historyQuery,
                                    backdrop = contentBackdrop,
                                    pageBackdrop = pageBackdrop,
                                    contentPadding = innerPadding,
                                    onQueryChange = historyVm::updateQuery,
                                    onAddManual = historyVm::addManual,
                                    onUpdateEntry = historyVm::updateEntry,
                                    onDeleteEntry = historyVm::deleteEntry,
                                    onReparse = openParse,
                                )

                                2 -> DownloadsScreen(
                                    isDark = isDark,
                                    tasks = downloadsState.tasks,
                                    backdrop = contentBackdrop,
                                    contentPadding = innerPadding,
                                    onRefresh = downloadsVm::refreshNow,
                                    onOpenDetail = { hash -> push(AppRoute.DownloadDetail(hash)) },
                                    onTogglePause = downloadsVm::togglePause,
                                    onReannounce = downloadsVm::reannounce,
                                )

                                else -> SettingsScreen(
                                    isDark = isDark,
                                    settings = settings,
                                    enabledTrackerCount = trackers.count { it.enabled },
                                    totalTrackerCount = trackers.size,
                                    engineRunning = magnetVm.streamBaseUrl() != null,
                                    backdrop = contentBackdrop,
                                    contentPadding = innerPadding,
                                    onThemeModeChange = settingsVm::setThemeMode,
                                    onDownloadDirChange = settingsVm::setDownloadDir,
                                    onAutoDetectClipboardChange = settingsVm::setAutoDetectClipboard,
                                    onOpenTrackerManager = { push(AppRoute.TrackerManager) },
                                    onOpenAbout = { push(AppRoute.AboutEngine) },
                                )
                            }

                            is AppRoute.ParseDetail -> ParseScreen(
                                isDark = isDark,
                                uiState = magnetState,
                                backdrop = contentBackdrop,
                                contentPadding = innerPadding,
                                onRetry = { magnetVm.parse(route.magnetLink) },
                                onReannounce = magnetVm::reannounce,
                                onStreamFile = { info, index ->
                                    magnetVm.startStream(info, index) {
                                        push(AppRoute.VideoPlayer(info.infoHash, index))
                                    }
                                },
                                onDownloadFile = { info, index -> magnetVm.startDownload(info, index) },
                                onNotify = { localToast = it },
                            )

                            is AppRoute.DownloadDetail -> DownloadDetailScreen(
                                isDark = isDark,
                                infoHash = route.infoHash,
                                initialTask = downloadsState.tasks.firstOrNull {
                                    it.infoHash.equals(route.infoHash, ignoreCase = true)
                                },
                                backdrop = contentBackdrop,
                                pageBackdrop = pageBackdrop,
                                contentPadding = innerPadding,
                                onFetchDetail = downloadsVm::fetchTaskDetail,
                                onTogglePause = downloadsVm::togglePause,
                                onReannounce = downloadsVm::reannounce,
                                onPlayFile = { task, index ->
                                    magnetVm.openStreamFromTask(task, index) {
                                        push(AppRoute.VideoPlayer(task.infoHash, index))
                                    }
                                },
                                onDelete = { task, deleteFiles ->
                                    downloadsVm.delete(task, deleteFiles)
                                    pop()
                                },
                            )

                            AppRoute.TrackerManager -> TrackerManagerScreen(
                                isDark = isDark,
                                trackers = trackers,
                                backdrop = contentBackdrop,
                                pageBackdrop = pageBackdrop,
                                contentPadding = innerPadding,
                                onAddTrackers = settingsVm::addTrackers,
                                onToggleTracker = settingsVm::toggleTracker,
                                onRemoveTracker = settingsVm::removeTracker,
                                onFetchBestTrackers = settingsVm::fetchBestTrackers,
                                onResetTrackers = settingsVm::resetTrackers,
                            )

                            AppRoute.AboutEngine -> AboutEngineScreen(
                                isDark = isDark,
                                streamBaseUrl = magnetVm.streamBaseUrl(),
                                downloadDirectory = settings.downloadDirectory,
                                contentPadding = innerPadding,
                            )

                            is AppRoute.VideoPlayer -> {
                                val stream = magnetState.activeStream
                                if (stream != null) {
                                    VideoPlayerScreen(
                                        stream = stream,
                                        contentPadding = innerPadding,
                                        onRefreshStats = magnetVm::refreshActiveStream,
                                        onReannounce = magnetVm::reannounce,
                                        onSelectVideo = { video ->
                                            val task = stream.task ?: return@VideoPlayerScreen
                                            magnetVm.openStreamFromTask(task, video.index) {}
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // 顶部悬浮 Liquid Glass 顶栏（sampling contentBackdrop，滚动内容产生渐进模糊穿透）
                GlassTopAppBar(
                    title = pageTitle,
                    backdrop = contentBackdrop,
                    expandable = false,
                    progressiveBlur = true,
                    material = GlassMaterials.puredThinGlass(isDark = effectiveDark),
                    navigationIcon = {
                        if (!isRoot) {
                            GlassIconButton(
                                onClick = pop,
                                backdrop = contentBackdrop,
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

                // 底部悬浮 Liquid Glass 导航栏：使用 puredThinGlass 实时折射穿透下方滚动列表与卡片
                if (isRoot) {
                    GlassNavigationBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        backdrop = contentBackdrop,
                        material = GlassMaterials.puredThinGlass(isDark = isDark),
                        stroke = GlassNavigationBarDefaults.stroke(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            }

            // 顶部轻提示浮条
            if (activeToast != null) {
                GlassGroup(
                    isDark = effectiveDark,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = statusTop + 66.dp, start = 28.dp, end = 28.dp),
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
