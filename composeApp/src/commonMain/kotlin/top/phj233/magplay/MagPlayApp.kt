package top.phj233.magplay

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.rememberResourceEnvironment
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_back
import top.phj233.magplay.generated.resources.nav_downloads
import top.phj233.magplay.generated.resources.nav_history
import top.phj233.magplay.generated.resources.nav_parse
import top.phj233.magplay.generated.resources.nav_rail_collapse
import top.phj233.magplay.generated.resources.nav_rail_expand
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
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.nav.LiquidLensNavigationBar
import top.phj233.magplay.ui.platform.DeepLinkBridge
import top.phj233.magplay.ui.platform.SystemBarsAppearance
import top.phj233.magplay.ui.state.*
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LiquidAmbientBackground
import top.phj233.magplay.ui.theme.LiquidGlassTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailDefaults
import top.yukonga.miuix.kmp.basic.NavigationRailItem
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.seconds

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
        val railExpandDesc = stringResource(Res.string.nav_rail_expand)
        val railCollapseDesc = stringResource(Res.string.nav_rail_collapse)
        val glassConfig = settings.glassConfig
        val barMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
        val barStyle = GlassConfigPresets.resolveStyle(isDark)
        val barStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
        val railMaterial = if (glassConfig.tintAlpha <= 0.01f && glassConfig.blurRadiusDp <= 0.5f) {
            null
        } else {
            barMaterial
        }
        val haptic = LocalHapticFeedback.current

        SystemBarsAppearance(isDark = isDark)
        // 严格分层、杜绝任何 backdrop 自采样循环（Windows Skiko 下自采样/嵌套图层可引发栈溢出）：
        // 1. ambientBackdrop：仅录制全屏环境光背景 -> 供页面内部按钮/分段栏采样
        // 2. contentBackdrop：录制「背景 + 页面主体」 -> 仅由处于其外的顶栏、底栏与悬浮侧栏采样
        // 3. pageBackdrop：录制完整窗口（不含外层浮层宿主） -> 供弹窗/底部弹层采样
        val ambientBackdrop = rememberLayerBackdrop()
        val contentBackdrop = rememberLayerBackdrop()
        val pageBackdrop = rememberLayerBackdrop()
        val density = LocalDensity.current
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        var measuredTopBarHeight by remember { mutableStateOf(0.dp) }
        var measuredBottomBarHeight by remember { mutableStateOf(0.dp) }

        // 外层 Scaffold 仅负责托管 GlassDialog / GlassBottomSheet / GlassDropdownPreference 浮层，
        // 确保 pageBackdrop 排除浮层宿主，避免采样循环导致弹窗透明无模糊
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
        ) { _ ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(pageBackdrop),
            ) {
                val useRail = maxWidth >= 720.dp
                val showRail = useRail && !isPlayerFullscreen
                val showTopBar = !isPlayerFullscreen
                val showBottomBar = !useRail && isRoot && !isPlayerFullscreen
                val scaffoldPadding = PaddingValues(
                    top = if (showTopBar) {
                        if (measuredTopBarHeight > 0.dp) measuredTopBarHeight else statusBarTop + 56.dp
                    } else {
                        0.dp
                    },
                    bottom = if (showBottomBar) {
                        if (measuredBottomBarHeight > 0.dp) {
                            measuredBottomBarHeight
                        } else {
                            navBarBottom +
                                glassConfig.navHeightDp.coerceIn(48f, 72f).dp +
                                glassConfig.navBottomMarginDp.coerceIn(0f, 28f).dp +
                                10.dp
                        }
                    } else {
                        navBarBottom
                    },
                )
                val railState = rememberNavigationRailState(
                    initialValue = if (maxWidth >= 960.dp) {
                        NavigationRailValue.Expanded
                    } else {
                        NavigationRailValue.Collapsed
                    },
                )
                val railContentInset by animateDpAsState(
                    targetValue = when {
                        !showRail -> 0.dp
                        railState.isExpanded -> NavigationRailDefaults.ExpandedWidth + 10.dp
                        else -> NavigationRailDefaults.MinWidth + 10.dp
                    },
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f),
                    label = "railContentInset",
                )
                val safeRailInset = railContentInset.coerceAtLeast(0.dp)

                // 层 1 & 层 2：全屏环境光背景 + 页面主体（排除顶栏、底栏、悬浮侧栏与 Toast）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(contentBackdrop),
                ) {
                    LiquidAmbientBackground(
                        isDark = isDark,
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(ambientBackdrop),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = safeRailInset),
                    ) {
                        MagPlayRouteHost(
                            currentRoute = currentRoute,
                            selectedTab = selectedTab,
                            isDark = isDark,
                            isPlayerFullscreen = isPlayerFullscreen,
                            settings = settings,
                            appliedEngineConfig = appliedEngineConfig,
                            isRestartingEngine = isRestartingEngine,
                            trackers = trackers,
                            historyItems = historyItems,
                            historyQuery = historyQuery,
                            downloadsState = downloadsState,
                            magnetState = magnetState,
                            ambientBackdrop = ambientBackdrop,
                            pageBackdrop = pageBackdrop,
                            contentPadding = scaffoldPadding,
                            magnetVm = magnetVm,
                            historyVm = historyVm,
                            downloadsVm = downloadsVm,
                            settingsVm = settingsVm,
                            onSelectTab = { selectedTab = it },
                            onPush = push,
                            onPop = pop,
                            onOpenParse = openParse,
                            onToggleFullscreen = { isPlayerFullscreen = !isPlayerFullscreen },
                            onNotify = { localToast = it },
                        )
                    }
                }

                // 层 3：顶栏、底栏与 Toast（严格位于 contentBackdrop 之外，零自采样）
                // 注意：不能在层 2 上方叠放全屏 Miuix Scaffold，否则其 TopAppBarInputTrackerElement
                // （PointerInputModifierNode）会截断同级兄弟 hitTest，导致底层页面全部无法点击。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = safeRailInset),
                ) {
                    if (showTopBar) {
                        GlassTopAppBar(
                            title = pageTitle,
                            backdrop = contentBackdrop,
                            expandable = false,
                            progressiveBlur = true,
                            style = barStyle,
                            material = barMaterial,
                            stroke = barStroke,
                            alpha = glassConfig.surfaceAlpha,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onSizeChanged { size ->
                                    measuredTopBarHeight = with(density) { size.height.toDp() }
                                },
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

                    if (!useRail) {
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
                            visible = isRoot && !isPlayerFullscreen,
                            style = barStyle,
                            material = railMaterial,
                            stroke = barStroke,
                            alpha = glassConfig.surfaceAlpha,
                            height = glassConfig.navHeightDp.coerceIn(48f, 72f).dp,
                            lensScale = glassConfig.navLensScale,
                            lensIor = glassConfig.navLensIor,
                            indicatorColor = GlassConfigPresets.resolveIndicatorColor(isDark),
                            indicatorPressedColor = GlassConfigPresets.resolveIndicatorPressedColor(isDark),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .onSizeChanged { size ->
                                    if (showBottomBar) {
                                        measuredBottomBarHeight = with(density) { size.height.toDp() }
                                    }
                                }
                                .padding(
                                    start = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp,
                                    end = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp,
                                    top = 10.dp,
                                    bottom = glassConfig.navBottomMarginDp.coerceIn(0f, 28f).dp,
                                ),
                        )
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

                // 层 3（悬浮圆角玻璃侧栏）：严格位于 contentBackdrop 之外，零自采样、无接缝
                if (showRail) {
                    NavigationRail(
                        state = railState,
                        color = Color.Transparent,
                        showDivider = false,
                        expandContentDescription = railExpandDesc,
                        collapseContentDescription = railCollapseDesc,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp)
                            .fillMaxHeight()
                            .glassPanel(
                                backdrop = contentBackdrop,
                                shape = GlassShape(22.dp),
                                style = barStyle,
                                material = railMaterial,
                                stroke = barStroke,
                                alpha = glassConfig.surfaceAlpha,
                            ),
                    ) {
                        navItems.forEachIndexed { idx, item ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = {
                                    if (idx != selectedTab || !isRoot) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }
                                    selectedTab = idx
                                    if (!isRoot) {
                                        backStack.clear()
                                        backStack.add(AppRoute.Root)
                                    }
                                },
                                icon = item.icon,
                                label = item.label.orEmpty(),
                            )
                        }
                    }
                }
            }
        }
    }
}
