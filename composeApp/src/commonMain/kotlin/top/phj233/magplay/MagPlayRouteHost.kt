package top.phj233.magplay

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import org.koin.compose.koinInject
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.model.TrackerEntry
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
import top.phj233.magplay.ui.state.DownloadsUiState
import top.phj233.magplay.ui.state.DownloadsViewModel
import top.phj233.magplay.ui.state.EngineSessionController
import top.phj233.magplay.ui.state.HistoryViewModel
import top.phj233.magplay.ui.state.MagnetUiState
import top.phj233.magplay.ui.state.MagnetViewModel
import top.phj233.magplay.ui.state.SettingsViewModel
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * 集中分发一级 Tab 与二级/三级页面路由及转场动画。
 */
@Composable
internal fun MagPlayRouteHost(
    currentRoute: AppRoute,
    selectedTab: Int,
    isDark: Boolean,
    isPlayerFullscreen: Boolean,
    settings: AppSettings,
    appliedEngineConfig: EnginePerformanceConfig?,
    isRestartingEngine: Boolean,
    trackers: List<TrackerEntry>,
    historyItems: List<MagnetHistory>,
    historyQuery: String,
    downloadsState: DownloadsUiState,
    magnetState: MagnetUiState,
    ambientBackdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    magnetVm: MagnetViewModel,
    historyVm: HistoryViewModel,
    downloadsVm: DownloadsViewModel,
    settingsVm: SettingsViewModel,
    onSelectTab: (Int) -> Unit,
    onPush: (AppRoute) -> Unit,
    onPop: () -> Unit,
    onOpenParse: (String) -> Unit,
    onToggleFullscreen: () -> Unit,
    onNotify: (String) -> Unit,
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
                    contentPadding = contentPadding,
                    onParseMagnet = onOpenParse,
                    onOpenHistory = { onSelectTab(1) },
                    onOpenDownloadDetail = { hash -> onPush(AppRoute.DownloadDetail(hash)) },
                )

                1 -> HistoryScreen(
                    isDark = isDark,
                    items = historyItems,
                    query = historyQuery,
                    backdrop = ambientBackdrop,
                    pageBackdrop = pageBackdrop,
                    contentPadding = contentPadding,
                    onQueryChange = historyVm::updateQuery,
                    onAddManual = historyVm::addManual,
                    onUpdateEntry = historyVm::updateEntry,
                    onDeleteEntry = { entry, deleteFiles ->
                        historyVm.deleteEntry(entry.id)
                        downloadsVm.deleteByHash(entry.infoHash, deleteFiles, onNotify)
                    },
                    onReparse = onOpenParse,
                )

                2 -> DownloadsScreen(
                    isDark = isDark,
                    tasks = downloadsState.tasks,
                    backdrop = ambientBackdrop,
                    contentPadding = contentPadding,
                    onRefresh = downloadsVm::refreshNow,
                    onOpenDetail = { hash -> onPush(AppRoute.DownloadDetail(hash)) },
                    onTogglePause = downloadsVm::togglePause,
                    onReannounce = downloadsVm::reannounce,
                )

                else -> SettingsScreen(
                    isDark = isDark,
                    settings = settings,
                    enabledTrackerCount = trackers.count { it.enabled },
                    totalTrackerCount = trackers.size,
                    engineRunning = magnetVm.streamBaseUrl() != null,
                    backdrop = ambientBackdrop,
                    pageBackdrop = pageBackdrop,
                    contentPadding = contentPadding,
                    onThemeModeChange = settingsVm::setThemeMode,
                    onLanguageChange = settingsVm::setLanguage,
                    onDownloadDirChange = settingsVm::setDownloadDir,
                    onAutoDetectClipboardChange = settingsVm::setAutoDetectClipboard,
                    onOpenGlassAppearance = { onPush(AppRoute.GlassAppearance) },
                    onOpenPlayerSettings = { onPush(AppRoute.PlayerSettings) },
                    onOpenEnginePerformance = { onPush(AppRoute.EnginePerformance) },
                    onOpenTrackerManager = { onPush(AppRoute.TrackerManager) },
                    onOpenAbout = { onPush(AppRoute.AboutEngine) },
                )
            }

            is AppRoute.ParseDetail -> ParseScreen(
                isDark = isDark,
                uiState = magnetState,
                backdrop = ambientBackdrop,
                contentPadding = contentPadding,
                onRetry = { magnetVm.parse(route.magnetLink) },
                onReannounce = magnetVm::reannounce,
                onStreamFile = { info, index ->
                    magnetVm.startStream(info, index) {
                        onPush(AppRoute.VideoPlayer(info.infoHash, index))
                    }
                },
                onDownloadFile = { info, index -> magnetVm.startDownload(info, index) },
                onNotify = onNotify,
            )

            is AppRoute.DownloadDetail -> DownloadDetailScreen(
                isDark = isDark,
                infoHash = route.infoHash,
                initialTask = downloadsState.tasks.firstOrNull {
                    it.infoHash.equals(route.infoHash, ignoreCase = true)
                },
                backdrop = ambientBackdrop,
                pageBackdrop = pageBackdrop,
                contentPadding = contentPadding,
                onFetchDetail = downloadsVm::fetchTaskDetail,
                onTogglePause = downloadsVm::togglePause,
                onReannounce = downloadsVm::reannounce,
                onPlayFile = { task, index ->
                    magnetVm.openStreamFromTask(task, index) {
                        onPush(AppRoute.VideoPlayer(task.infoHash, index))
                    }
                },
                onDelete = { task, deleteFiles ->
                    downloadsVm.delete(task, deleteFiles)
                    onPop()
                },
            )

            AppRoute.TrackerManager -> TrackerManagerScreen(
                isDark = isDark,
                trackers = trackers,
                autoUpdateTrackers = settings.autoUpdateTrackers,
                trackerSubscriptionUrl = settings.trackerSubscriptionUrl,
                backdrop = ambientBackdrop,
                pageBackdrop = pageBackdrop,
                contentPadding = contentPadding,
                onAddTrackers = settingsVm::addTrackers,
                onImportFromUrl = settingsVm::importTrackersFromUrl,
                onSaveSubscription = settingsVm::updateTrackerSubscription,
                onExportText = settingsVm::exportTrackersText,
                onToggleTracker = settingsVm::toggleTracker,
                onRemoveTracker = settingsVm::removeTracker,
                onFetchBestTrackers = settingsVm::fetchBestTrackers,
                onResetTrackers = settingsVm::resetTrackers,
                onNotify = onNotify,
            )

            AppRoute.EnginePerformance -> EnginePerformanceScreen(
                isDark = isDark,
                config = settings.engineConfig,
                appliedConfig = appliedEngineConfig,
                engineRunning = magnetVm.streamBaseUrl() != null,
                streamBaseUrl = magnetVm.streamBaseUrl(),
                isRestarting = isRestartingEngine,
                pageBackdrop = pageBackdrop,
                contentPadding = contentPadding,
                onUpdate = settingsVm::updateEngineConfig,
                onRestartEngine = settingsVm::restartEngine,
                onReset = settingsVm::resetEngineConfig,
                onNotify = onNotify,
            )

            AppRoute.GlassAppearance -> GlassAppearanceScreen(
                isDark = isDark,
                glassConfig = settings.glassConfig,
                backdrop = ambientBackdrop,
                pageBackdrop = pageBackdrop,
                contentPadding = contentPadding,
                onUpdate = settingsVm::updateGlassConfig,
                onReset = settingsVm::resetGlassConfig,
            )

            AppRoute.PlayerSettings -> PlayerSettingsScreen(
                isDark = isDark,
                config = settings.playerConfig,
                pageBackdrop = pageBackdrop,
                contentPadding = contentPadding,
                onUpdate = settingsVm::updatePlayerConfig,
                onReset = settingsVm::resetPlayerConfig,
            )

            AppRoute.AboutEngine -> AboutEngineScreen(
                isDark = isDark,
                streamBaseUrl = magnetVm.streamBaseUrl(),
                downloadDirectory = settings.downloadDirectory,
                contentPadding = contentPadding,
                onNotify = onNotify,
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
                        backdrop = ambientBackdrop,
                        pageBackdrop = pageBackdrop,
                        contentPadding = contentPadding,
                        onToggleFullscreen = onToggleFullscreen,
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
                        onNotify = onNotify,
                    )
                }
            }
        }
    }
}
