package top.phj233.magplay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.rememberResourceEnvironment
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_back
import top.phj233.magplay.generated.resources.nav_downloads
import top.phj233.magplay.generated.resources.nav_history
import top.phj233.magplay.generated.resources.nav_parse
import top.phj233.magplay.generated.resources.nav_settings
import top.phj233.magplay.generated.resources.title_about_engine
import top.phj233.magplay.generated.resources.title_download_detail
import top.phj233.magplay.generated.resources.title_downloads
import top.phj233.magplay.generated.resources.title_engine_performance
import top.phj233.magplay.generated.resources.title_glass_appearance
import top.phj233.magplay.generated.resources.title_history
import top.phj233.magplay.generated.resources.title_home
import top.phj233.magplay.generated.resources.title_parse_detail
import top.phj233.magplay.generated.resources.title_player_settings
import top.phj233.magplay.generated.resources.title_settings
import top.phj233.magplay.generated.resources.title_tracker_manager
import top.phj233.magplay.generated.resources.title_video_player
import top.phj233.magplay.ui.state.EngineSessionController
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.platform.DeepLinkBridge
import top.phj233.magplay.ui.platform.SystemBarsAppearance
import top.phj233.magplay.ui.screens.downloads.DownloadDetailScreen
import top.phj233.magplay.ui.screens.downloads.DownloadsScreen
import top.phj233.magplay.ui.screens.history.HistoryScreen
import top.phj233.magplay.ui.screens.home.HomeScreen
import top.phj233.magplay.ui.screens.parse.ParseScreen
import top.phj233.magplay.ui.screens.player.VideoPlayerScreen
import top.phj233.magplay.ui.screens.settings.AboutEngineScreen
import top.phj233.magplay.ui.screens.settings.EnginePerformanceScreen
import top.phj233.magplay.ui.screens.settings.GlassAppearanceScreen
import top.phj233.magplay.ui.screens.settings.PlayerSettingsScreen
import top.phj233.magplay.ui.screens.settings.SettingsScreen
import top.phj233.magplay.ui.screens.settings.TrackerManagerScreen
import top.phj233.magplay.ui.state.DownloadsViewModel
import top.phj233.magplay.ui.state.HistoryViewModel
import top.phj233.magplay.ui.state.MagnetViewModel
import top.phj233.magplay.ui.state.SettingsViewModel
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LiquidBackdropScene
import top.phj233.magplay.ui.theme.LiquidGlassTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.phj233.magplay.ui.components.nav.LiquidLensNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    val appliedEngineConfig by settingsVm.appliedEngineConfig.collectAsState()
    val isRestartingEngine by settingsVm.isRestartingEngine.collectAsState()
    val trackers by settingsVm.trackers.collectAsState()
    val settingsMessage by settingsVm.statusMessage.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val backStack = remember { mutableStateListOf<AppRoute>(AppRoute.Root) }
    var localToast by remember { mutableStateOf<String?>(null) }
    var isPlayerFullscreen by remember { mutableStateOf(false) }

    val currentRoute = backStack.last()
    val isRoot = currentRoute == AppRoute.Root
    val isPlayer = currentRoute is AppRoute.VideoPlayer
    LaunchedEffect(isPlayer) {
        if (!isPlayer && isPlayerFullscreen) isPlayerFullscreen = false
    }

    val push: (AppRoute) -> Unit = { route -> backStack.add(route) }
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }

    // 拦截全面屏侧滑/系统返回手势：全屏 -> 小窗 -> 三级 -> 二级 -> 一级 -> 首页 -> 退出
    val backEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = backEventState,
        isBackEnabled = isPlayerFullscreen || !isRoot || selectedTab != 0,
        onBackCompleted = {
            when {
                isPlayerFullscreen -> isPlayerFullscreen = false
                !isRoot -> pop()
                else -> selectedTab = 0
            }
        },
    )

    // 引擎运行时双向同步应用设置快照，并应用来自 MCP update_app_settings 的补丁
    val engineBaseUrl = magnetVm.streamBaseUrl()
    LaunchedEffect(engineBaseUrl, settings, trackers) {
        if (engineBaseUrl == null) return@LaunchedEffect
        settingsVm.syncWithMcp()
    }
    LaunchedEffect(engineBaseUrl) {
        if (engineBaseUrl == null) return@LaunchedEffect
        while (isActive) {
            delay(1.5.seconds)
            settingsVm.syncWithMcp()
        }
    }

    val activeToast = localToast ?: magnetState.toastMessage ?: downloadsState.message ?: settingsMessage
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2.4.seconds)
            localToast = null
            magnetVm.consumeToast()
            downloadsVm.consumeMessage()
            settingsVm.consumeMessage()
        }
    }

    val openParse: (String) -> Unit = { link ->
        push(AppRoute.ParseDetail(link))
        magnetVm.parse(link)
    }

    // 接收来自系统/其他应用通过 magnet: 协议或纯文本分享传入的磁链，直接进入解析页
    val pendingMagnet by DeepLinkBridge.pendingMagnet.collectAsState()
    LaunchedEffect(pendingMagnet) {
        val link = DeepLinkBridge.consume() ?: return@LaunchedEffect
        if (isPlayerFullscreen) isPlayerFullscreen = false
        if (backStack.lastOrNull() is AppRoute.ParseDetail) {
            backStack[backStack.lastIndex] = AppRoute.ParseDetail(link)
        } else {
            push(AppRoute.ParseDetail(link))
        }
        magnetVm.parse(link)
    }

    LiquidGlassTheme(
        themeMode = settings.themeMode,
        glassConfig = settings.glassConfig,
        language = settings.language,
    ) { isDark ->
        val resourceEnv = rememberResourceEnvironment()
        val pendingNoticeRes by DeepLinkBridge.pendingNoticeRes.collectAsState()
        LaunchedEffect(pendingNoticeRes, resourceEnv) {
            val res = DeepLinkBridge.consumeNotice() ?: return@LaunchedEffect
            localToast = getString(resourceEnv, res)
        }

        val navItems = listOf(
            GlassNavigationItem(MiuixIcons.Symbol.Search.toImageVector(), stringResource(Res.string.nav_parse)),
            GlassNavigationItem(MiuixIcons.Symbol.Recent.toImageVector(), stringResource(Res.string.nav_history)),
            GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), stringResource(Res.string.nav_downloads)),
            GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), stringResource(Res.string.nav_settings)),
        )

        val pageTitle = when (currentRoute) {
            AppRoute.Root -> when (selectedTab) {
                0 -> stringResource(Res.string.title_home)
                1 -> stringResource(Res.string.title_history)
                2 -> stringResource(Res.string.title_downloads)
                else -> stringResource(Res.string.title_settings)
            }
            is AppRoute.ParseDetail -> stringResource(Res.string.title_parse_detail)
            is AppRoute.DownloadDetail -> stringResource(Res.string.title_download_detail)
            AppRoute.TrackerManager -> stringResource(Res.string.title_tracker_manager)
            AppRoute.EnginePerformance -> stringResource(Res.string.title_engine_performance)
            AppRoute.GlassAppearance -> stringResource(Res.string.title_glass_appearance)
            AppRoute.PlayerSettings -> stringResource(Res.string.title_player_settings)
            AppRoute.AboutEngine -> stringResource(Res.string.title_about_engine)
            is AppRoute.VideoPlayer -> stringResource(Res.string.title_video_player)
        }
        val backContentDesc = stringResource(Res.string.common_back)
        val glassConfig = settings.glassConfig
        val barMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
        val barStyle = GlassConfigPresets.resolveStyle(isDark)
        val barStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
        val haptic = LocalHapticFeedback.current

        SystemBarsAppearance(isDark = isDark)
        val contentBackdrop = rememberLayerBackdrop()
        val pageBackdrop = rememberLayerBackdrop()

        // 外层 Scaffold 仅负责托管 GlassDialog / GlassBottomSheet / GlassDropdownPreference 浮层，
        // 确保 pageBackdrop 排除浮层宿主，避免采样循环导致弹窗透明无模糊
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { _ ->
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(pageBackdrop),
                popupHost = {},
                containerColor = Color.Transparent,
                topBar = {
                    if (!isPlayerFullscreen) {
                        GlassTopAppBar(
                            title = pageTitle,
                            backdrop = contentBackdrop,
                            expandable = false,
                            progressiveBlur = true,
                            style = barStyle,
                            material = barMaterial,
                            stroke = barStroke,
                            alpha = glassConfig.surfaceAlpha,
                            navigationIcon = {
                                if (!isRoot) {
                                    GlassIconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                            pop()
                                        },
                                        backdrop = contentBackdrop,
                                        style = barStyle,
                                        material = barMaterial,
                                        stroke = barStroke,
                                        surfaceAlpha = glassConfig.surfaceAlpha,
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                                            contentDescription = backContentDesc,
                                            tint = MiuixTheme.colorScheme.onBackground,
                                        )
                                    }
                                }
                            },
                        )
                    }
                },
                bottomBar = {
                    LiquidLensNavigationBar(
                        items = navItems,
                        selectedIndex = selectedTab,
                        onSelect = { idx ->
                            if (idx != selectedTab) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            selectedTab = idx
                        },
                        backdrop = contentBackdrop,
                        isDark = isDark,
                        visible = isRoot,
                        style = barStyle,
                        material = if (glassConfig.tintAlpha <= 0.01f && glassConfig.blurRadiusDp <= 0.5f) {
                            null
                        } else {
                            barMaterial
                        },
                        stroke = barStroke,
                        alpha = glassConfig.surfaceAlpha,
                        height = glassConfig.navHeightDp.coerceIn(48f, 72f).dp,
                        lensScale = glassConfig.navLensScale,
                        lensIor = glassConfig.navLensIor,
                        indicatorColor = GlassConfigPresets.resolveIndicatorColor(isDark),
                        indicatorPressedColor = GlassConfigPresets.resolveIndicatorPressedColor(isDark),
                        modifier = Modifier.padding(
                            start = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp,
                            end = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp,
                            top = 10.dp,
                            bottom = glassConfig.navBottomMarginDp.coerceIn(0f, 28f).dp,
                        ),
                    )
                },
            ) { scaffoldPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    LiquidBackdropScene(
                        backdrop = contentBackdrop,
                        isDark = isDark,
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
                                        contentPadding = scaffoldPadding,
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
                                        contentPadding = scaffoldPadding,
                                        onQueryChange = historyVm::updateQuery,
                                        onAddManual = historyVm::addManual,
                                        onUpdateEntry = historyVm::updateEntry,
                                        onDeleteEntry = { entry, deleteFiles ->
                                            historyVm.deleteEntry(entry.id)
                                            downloadsVm.deleteByHash(entry.infoHash, deleteFiles) { msg ->
                                                localToast = msg
                                            }
                                        },
                                        onReparse = openParse,
                                    )

                                    2 -> DownloadsScreen(
                                        isDark = isDark,
                                        tasks = downloadsState.tasks,
                                        backdrop = contentBackdrop,
                                        contentPadding = scaffoldPadding,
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
                                        pageBackdrop = pageBackdrop,
                                        contentPadding = scaffoldPadding,
                                        onThemeModeChange = settingsVm::setThemeMode,
                                        onLanguageChange = settingsVm::setLanguage,
                                        onDownloadDirChange = settingsVm::setDownloadDir,
                                        onAutoDetectClipboardChange = settingsVm::setAutoDetectClipboard,
                                        onOpenGlassAppearance = { push(AppRoute.GlassAppearance) },
                                        onOpenPlayerSettings = { push(AppRoute.PlayerSettings) },
                                        onOpenEnginePerformance = { push(AppRoute.EnginePerformance) },
                                        onOpenTrackerManager = { push(AppRoute.TrackerManager) },
                                        onOpenAbout = { push(AppRoute.AboutEngine) },
                                    )
                                }

                                is AppRoute.ParseDetail -> ParseScreen(
                                    isDark = isDark,
                                    uiState = magnetState,
                                    backdrop = contentBackdrop,
                                    contentPadding = scaffoldPadding,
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
                                    contentPadding = scaffoldPadding,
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
                                    autoUpdateTrackers = settings.autoUpdateTrackers,
                                    trackerSubscriptionUrl = settings.trackerSubscriptionUrl,
                                    backdrop = contentBackdrop,
                                    pageBackdrop = pageBackdrop,
                                    contentPadding = scaffoldPadding,
                                    onAddTrackers = settingsVm::addTrackers,
                                    onImportFromUrl = settingsVm::importTrackersFromUrl,
                                    onSaveSubscription = settingsVm::updateTrackerSubscription,
                                    onExportText = settingsVm::exportTrackersText,
                                    onToggleTracker = settingsVm::toggleTracker,
                                    onRemoveTracker = settingsVm::removeTracker,
                                    onFetchBestTrackers = settingsVm::fetchBestTrackers,
                                    onResetTrackers = settingsVm::resetTrackers,
                                    onNotify = { localToast = it },
                                )

                                AppRoute.EnginePerformance -> EnginePerformanceScreen(
                                    isDark = isDark,
                                    config = settings.engineConfig,
                                    appliedConfig = appliedEngineConfig,
                                    engineRunning = magnetVm.streamBaseUrl() != null,
                                    streamBaseUrl = magnetVm.streamBaseUrl(),
                                    isRestarting = isRestartingEngine,
                                    pageBackdrop = pageBackdrop,
                                    contentPadding = scaffoldPadding,
                                    onUpdate = settingsVm::updateEngineConfig,
                                    onRestartEngine = settingsVm::restartEngine,
                                    onReset = settingsVm::resetEngineConfig,
                                    onNotify = { localToast = it },
                                )

                                AppRoute.GlassAppearance -> GlassAppearanceScreen(
                                    isDark = isDark,
                                    glassConfig = glassConfig,
                                    backdrop = contentBackdrop,
                                    pageBackdrop = pageBackdrop,
                                    contentPadding = scaffoldPadding,
                                    onUpdate = settingsVm::updateGlassConfig,
                                    onReset = settingsVm::resetGlassConfig,
                                )

                                AppRoute.PlayerSettings -> PlayerSettingsScreen(
                                    isDark = isDark,
                                    config = settings.playerConfig,
                                    pageBackdrop = pageBackdrop,
                                    contentPadding = scaffoldPadding,
                                    onUpdate = settingsVm::updatePlayerConfig,
                                    onReset = settingsVm::resetPlayerConfig,
                                )

                                AppRoute.AboutEngine -> AboutEngineScreen(
                                    isDark = isDark,
                                    streamBaseUrl = magnetVm.streamBaseUrl(),
                                    downloadDirectory = settings.downloadDirectory,
                                    contentPadding = scaffoldPadding,
                                    onNotify = { localToast = it },
                                )

                                is AppRoute.VideoPlayer -> {
                                    val stream = magnetState.activeStream
                                    val engineController = koinInject<EngineSessionController>()
                                    if (stream != null) {
                                        VideoPlayerScreen(
                                            isDark = isDark,
                                            stream = stream,
                                            trackers = trackers,
                                            isProbingTrackers = magnetState.isProbingTrackers,
                                            isFullscreen = isPlayerFullscreen,
                                            playerConfig = settings.playerConfig,
                                            backdrop = contentBackdrop,
                                            pageBackdrop = pageBackdrop,
                                            contentPadding = scaffoldPadding,
                                            onToggleFullscreen = { isPlayerFullscreen = !isPlayerFullscreen },
                                            onUpdatePlayerConfig = settingsVm::updatePlayerConfig,
                                            onRefreshStats = magnetVm::refreshActiveStream,
                                            onProbeTrackers = magnetVm::probeTrackers,
                                            onSaveProgress = magnetVm::savePlaybackProgress,
                                            onReannounce = magnetVm::reannounce,
                                            onSelectVideo = { video ->
                                                val task = stream.task ?: return@VideoPlayerScreen
                                                magnetVm.openStreamFromTask(task, video.index) {}
                                            },
                                            onAddTrackers = settingsVm::addTrackers,
                                            onToggleTracker = settingsVm::toggleTracker,
                                            onRemoveTracker = settingsVm::removeTracker,
                                            onReportPlayerState = engineController::reportPlayerState,
                                            onNotify = { localToast = it },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (activeToast != null) {
                        GlassGroup(
                            isDark = isDark,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(
                                    bottom = scaffoldPadding.calculateBottomPadding() + 18.dp,
                                    start = 24.dp,
                                    end = 24.dp,
                                ),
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
}
