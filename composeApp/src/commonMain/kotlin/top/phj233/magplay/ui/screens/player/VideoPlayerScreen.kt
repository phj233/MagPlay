package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.engine.PlayerStatePayload
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_switched_toast
import top.phj233.magplay.generated.resources.player_locked_hint
import top.phj233.magplay.generated.resources.player_resumed_from
import top.phj233.magplay.generated.resources.player_speed_switched_toast
import top.phj233.magplay.generated.resources.player_stream_url_copied
import top.phj233.magplay.generated.resources.player_subtitle_disabled_toast
import top.phj233.magplay.generated.resources.player_subtitle_switched_toast
import top.phj233.magplay.generated.resources.player_tab_episodes
import top.phj233.magplay.generated.resources.player_tab_info
import top.phj233.magplay.generated.resources.player_tab_peers
import top.phj233.magplay.generated.resources.player_tab_trackers
import top.phj233.magplay.generated.resources.player_unlocked_hint
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.AddTrackersSheet
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.platform.PlayerFullscreenEffect
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.platform.rememberExternalPlayerAction
import top.phj233.magplay.ui.platform.rememberPlayerSystemAdjuster
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.screens.player.stage.PlayerControlSheetHost
import top.phj233.magplay.ui.screens.player.stage.PlayerSheetType
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.toImageVector
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * 现代 Liquid Glass 边下边播页面：跟随全局外观，顶部为无常驻 UI 的可交互舞台（小窗紧凑 / 全屏 Bilibili+Animeko 布局），
 * 下方以分段 Tab 展示实时指标、已连接节点、Tracker 与同种子选集。
 */
@Composable
fun VideoPlayerScreen(
    isDark: Boolean,
    stream: ActiveStreamState,
    trackers: List<TrackerEntry>,
    isProbingTrackers: Boolean,
    isFullscreen: Boolean,
    playerConfig: PlayerConfig,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onToggleFullscreen: () -> Unit,
    onUpdatePlayerConfig: ((PlayerConfig) -> PlayerConfig) -> Unit,
    onRefreshStats: () -> Unit,
    onProbeTrackers: (infoHash: String, force: Boolean) -> Unit,
    onSaveProgress: (infoHash: String, fileIndex: Int, positionMs: Long, durationMs: Long) -> Unit,
    onReannounce: (String) -> Unit,
    onSelectVideo: (TorrentFileInfo) -> Unit,
    onAddTrackers: (String) -> Unit,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onReportPlayerState: suspend (String) -> Unit = {},
    onNotify: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val writeClipboard = rememberClipboardWriter()
    val systemAdjuster = rememberPlayerSystemAdjuster()
    val externalPlayer = rememberExternalPlayerAction()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddTrackerSheet by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }

    var snapshot by remember { mutableStateOf(PlayerUiSnapshot()) }
    var controller by remember { mutableStateOf<PlayerController?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var seekHint by remember { mutableStateOf<String?>(null) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }
    var lastSavedPosMs by remember(stream.infoHash, stream.fileIndex) { mutableLongStateOf(0L) }
    var externalHandedOff by remember(stream.infoHash, stream.fileIndex) { mutableStateOf(false) }
    var handoffResumePosMs by remember(stream.infoHash, stream.fileIndex) { mutableLongStateOf(0L) }
    val latestSnapshot by rememberUpdatedState(snapshot)
    val currentOnSaveProgress by rememberUpdatedState(onSaveProgress)
    val resumedFromTpl = stringResource(Res.string.player_resumed_from, "%1\$s")
    val lockedHint = stringResource(Res.string.player_locked_hint)
    val unlockedHint = stringResource(Res.string.player_unlocked_hint)
    val streamUrlCopiedMsg = stringResource(Res.string.player_stream_url_copied)
    val subtitleDisabledToast = stringResource(Res.string.player_subtitle_disabled_toast)
    val subtitleSwitchedTpl = stringResource(Res.string.player_subtitle_switched_toast, "%1\$s")
    val audioSwitchedTpl = stringResource(Res.string.player_audio_switched_toast, "%1\$s")
    val speedSwitchedTpl = stringResource(Res.string.player_speed_switched_toast, "%1\$s")

    // 退出全屏时自动解除锁屏状态，避免回到小窗无法操作
    LaunchedEffect(isFullscreen) {
        if (!isFullscreen && isLocked) isLocked = false
    }

    LaunchedEffect(stream.infoHash, stream.fileIndex, stream.resumePositionMs) {
        if (stream.resumePositionMs > 0L) {
            onNotify(resumedFromTpl.replace("%1\$s", FormatUtils.formatDuration(stream.resumePositionMs)))
        }
    }

    // 每前进 ≥2s 自动落盘记忆播放位置，离开页面时兜底保存一次
    LaunchedEffect(snapshot.positionMs, snapshot.durationMs) {
        val pos = snapshot.positionMs
        if (pos >= 5_000L && abs(pos - lastSavedPosMs) >= 2_000L) {
            lastSavedPosMs = pos
            currentOnSaveProgress(stream.infoHash, stream.fileIndex, pos, snapshot.durationMs)
        }
    }
    DisposableEffect(stream.infoHash, stream.fileIndex) {
        onDispose {
            val snap = latestSnapshot
            if (snap.positionMs >= 5_000L) {
                currentOnSaveProgress(stream.infoHash, stream.fileIndex, snap.positionMs, snap.durationMs)
            }
        }
    }

    val hasSiblings = stream.siblingVideos.size > 1
    val nextEpisode = remember(stream.siblingVideos, stream.fileIndex) {
        val curIdx = stream.siblingVideos.indexOfFirst { it.index == stream.fileIndex }
        if (curIdx >= 0 && curIdx < stream.siblingVideos.lastIndex) {
            stream.siblingVideos[curIdx + 1]
        } else {
            null
        }
    }
    val enabledTrackerCount = trackers.count { it.enabled }
    val livePeerCount = stream.task?.connectedPeers ?: stream.peers.size
    val tabs = if (hasSiblings) {
        listOf(
            stringResource(Res.string.player_tab_info),
            stringResource(Res.string.player_tab_peers),
            stringResource(Res.string.player_tab_trackers),
            stringResource(Res.string.player_tab_episodes),
        )
    } else {
        listOf(
            stringResource(Res.string.player_tab_info),
            stringResource(Res.string.player_tab_peers),
            stringResource(Res.string.player_tab_trackers),
        )
    }
    val tabBadges = remember(hasSiblings, enabledTrackerCount, livePeerCount) {
        val peerBadge = livePeerCount.takeIf { it > 0 }
        val trackerBadge = enabledTrackerCount.takeIf { it > 0 }
        if (hasSiblings) {
            listOf(null, peerBadge, trackerBadge, null)
        } else {
            listOf(null, peerBadge, trackerBadge)
        }
    }

    LaunchedEffect(stream.infoHash) {
        while (isActive) {
            onRefreshStats()
            delay(1.seconds)
        }
    }

    LaunchedEffect(stream.infoHash, stream.fileIndex) {
        while (isActive) {
            val snap = latestSnapshot
            val payload = Json.encodeToString(
                PlayerStatePayload(
                    infoHash = stream.infoHash,
                    fileIndex = stream.fileIndex,
                    title = stream.title,
                    isPlaying = snap.isPlaying,
                    isBuffering = snap.isBuffering,
                    positionMs = snap.positionMs,
                    durationMs = snap.durationMs,
                    bufferedPositionMs = snap.bufferedPositionMs,
                    playbackSpeed = snap.playbackSpeed,
                    videoWidth = snap.videoWidth,
                    videoHeight = snap.videoHeight,
                    errorMessage = snap.errorMessage,
                ),
            )
            onReportPlayerState(payload)
            delay(1.seconds)
        }
    }

    LaunchedEffect(stream.infoHash, selectedTab) {
        if (selectedTab != 2) return@LaunchedEffect
        while (isActive) {
            onProbeTrackers(stream.infoHash, false)
            delay(15.seconds)
        }
    }

    // 播放中按用户自定义延迟自动隐藏全部控制层（弹层打开或拖动进度期间不隐藏）
    LaunchedEffect(
        controlsVisible,
        interactionTick,
        snapshot.isPlaying,
        isDraggingSeek,
        activeSheet,
        playerConfig.autoHideDelaySec,
    ) {
        if (controlsVisible && snapshot.isPlaying && !isDraggingSeek && activeSheet == PlayerSheetType.NONE) {
            delay(playerConfig.autoHideDelaySec.coerceIn(2, 10).seconds)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(950.milliseconds)
            seekHint = null
        }
    }

    PlayerFullscreenEffect(fullscreen = isFullscreen)

    val downSpeedText = FormatUtils.formatSpeed(stream.task?.downloadSpeedBytesPerSec ?: 0L)
    val peerCount = stream.task?.connectedPeers ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isFullscreen) {
                    Modifier.background(Color.Black)
                } else {
                    Modifier.padding(top = contentPadding.calculateTopPadding() + 6.dp)
                },
            ),
    ) {
        val handleOpenExternal: (() -> Unit)? = externalPlayer?.let { launcher ->
            {
                val posMs = latestSnapshot.positionMs.coerceAtLeast(handoffResumePosMs)
                if (posMs >= 5_000L) {
                    currentOnSaveProgress(stream.infoHash, stream.fileIndex, posMs, latestSnapshot.durationMs)
                }
                val err = launcher.open(
                    url = stream.streamUrl,
                    title = stream.fileName,
                    startPositionMs = posMs,
                )
                if (err == null) {
                    // 外置播放器成功拉起后立刻卸载内嵌 MPV，释放 GPU 纹理、渲染线程与流连接；全屏下同步退回小窗
                    handoffResumePosMs = posMs
                    externalHandedOff = true
                    controller = null
                    snapshot = PlayerUiSnapshot(isPlaying = false, isBuffering = false)
                    if (isFullscreen) onToggleFullscreen()
                } else {
                    onNotify(err)
                }
            }
        }
        PlayerVideoStage(
            stream = stream,
            isFullscreen = isFullscreen,
            isLocked = isLocked,
            playerConfig = playerConfig,
            preferExternal = externalHandedOff,
            initialPositionMs = if (handoffResumePosMs > 0L) handoffResumePosMs else stream.resumePositionMs,
            externalPlayerName = externalPlayer?.playerName,
            onOpenExternal = handleOpenExternal,
            onSwitchToEmbedded = { externalHandedOff = false },
            systemAdjuster = systemAdjuster,
            snapshot = snapshot,
            controller = controller,
            controlsVisible = controlsVisible,
            seekHint = seekHint,
            isDraggingSeek = isDraggingSeek,
            dragSeekFraction = dragSeekFraction,
            downSpeedText = downSpeedText,
            peerCount = peerCount,
            hasNextEpisode = nextEpisode != null,
            onSnapshot = { snapshot = it },
            onControllerReady = { controller = it },
            onToggleControls = {
                controlsVisible = !controlsVisible
                interactionTick++
            },
            onShowControls = {
                controlsVisible = true
                interactionTick++
            },
            onToggleLock = {
                isLocked = !isLocked
                seekHint = if (isLocked) lockedHint else unlockedHint
            },
            onInteract = { interactionTick++ },
            onSeekHint = { seekHint = it },
            onDragSeekPreview = { fraction ->
                isDraggingSeek = true
                dragSeekFraction = fraction
                interactionTick++
            },
            onDragSeekEnd = {
                isDraggingSeek = false
                interactionTick++
            },
            onToggleFullscreen = onToggleFullscreen,
            onNextEpisode = {
                nextEpisode?.let { target ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelectVideo(target)
                }
            },
            onOpenSheet = { sheet ->
                controlsVisible = true
                activeSheet = sheet
            },
        )

        if (!isFullscreen) {
            Spacer(modifier = Modifier.height(14.dp))

            MagPlayGlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                onSelect = { idx -> selectedTab = idx },
                isDark = isDark,
                backdrop = backdrop,
                badges = tabBadges,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> PlayerInfoTab(
                    isDark = isDark,
                    stream = stream,
                    contentPadding = contentPadding,
                    onReannounce = { onReannounce(stream.infoHash) },
                    onCopyUrl = {
                        writeClipboard(stream.streamUrl)
                        onNotify(streamUrlCopiedMsg)
                    },
                    positionMs = snapshot.positionMs,
                    durationMs = snapshot.durationMs,
                )

                1 -> PlayerPeersTab(
                    isDark = isDark,
                    stream = stream,
                    backdrop = backdrop,
                    contentPadding = contentPadding,
                    onRefresh = onRefreshStats,
                )

                2 -> PlayerTrackersTab(
                    isDark = isDark,
                    trackers = trackers,
                    isProbing = isProbingTrackers,
                    backdrop = backdrop,
                    contentPadding = contentPadding,
                    onAddClick = { showAddTrackerSheet = true },
                    onReannounce = { onReannounce(stream.infoHash) },
                    onToggleTracker = onToggleTracker,
                    onRemoveTracker = onRemoveTracker,
                )

                else -> PlayerEpisodesTab(
                    isDark = isDark,
                    stream = stream,
                    contentPadding = contentPadding,
                    onSelectVideo = { video ->
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelectVideo(video)
                    },
                )
            }
        }
    }

    PlayerControlSheetHost(
        activeSheet = activeSheet,
        isFullscreen = isFullscreen,
        backdrop = pageBackdrop,
        textTracks = snapshot.textTracks,
        isTextTrackDisabled = snapshot.isTextTrackDisabled,
        audioTracks = snapshot.audioTracks,
        currentSpeed = snapshot.playbackSpeed,
        resizeMode = snapshot.resizeMode,
        episodes = stream.siblingVideos,
        currentFileIndex = stream.fileIndex,
        playerConfig = playerConfig,
        onDismiss = { activeSheet = PlayerSheetType.NONE },
        onSelectSubtitle = { track ->
            if (track == null) {
                controller?.disableTextTracks()
                onNotify(subtitleDisabledToast)
            } else {
                controller?.selectTextTrack(track)
                onNotify(subtitleSwitchedTpl.replace("%1\$s", track.label))
            }
        },
        onSelectAudio = { track ->
            controller?.selectAudioTrack(track)
            onNotify(audioSwitchedTpl.replace("%1\$s", track.label))
        },
        onSelectSpeed = { speed ->
            controller?.setSpeed(speed)
            onNotify(speedSwitchedTpl.replace("%1\$s", speed.toString()))
        },
        onSelectResizeMode = { mode ->
            controller?.setResizeMode(mode)
        },
        onSelectEpisode = onSelectVideo,
        onSwitchSheet = { next -> activeSheet = next },
        onUpdateConfig = onUpdatePlayerConfig,
    )

    AddTrackersSheet(
        show = showAddTrackerSheet,
        isDark = isDark,
        backdrop = pageBackdrop,
        confirmIcon = MiuixIcons.Symbol.Add.toImageVector(),
        onDismiss = { showAddTrackerSheet = false },
        onConfirm = { raw ->
            onAddTrackers(raw)
            onProbeTrackers(stream.infoHash, true)
        },
    )
}
