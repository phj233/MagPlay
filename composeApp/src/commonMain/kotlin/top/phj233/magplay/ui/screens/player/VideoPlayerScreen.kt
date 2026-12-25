package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.AddTrackersSheet
import top.phj233.magplay.ui.platform.PlayerFullscreenEffect
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.symbol.toImageVector

/**
 * 现代 Liquid Glass 边下边播页面：跟随全局外观，顶部固定小窗播放器，
 * 下方以分段 Tab 展示实时指标仪表盘、已连接节点、用户 Tracker 与同种子选集。
 */
@Composable
fun VideoPlayerScreen(
    isDark: Boolean,
    stream: ActiveStreamState,
    trackers: List<TrackerEntry>,
    isProbingTrackers: Boolean,
    isFullscreen: Boolean,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onToggleFullscreen: () -> Unit,
    onRefreshStats: () -> Unit,
    onProbeTrackers: (infoHash: String, force: Boolean) -> Unit,
    onSaveProgress: (infoHash: String, fileIndex: Int, positionMs: Long, durationMs: Long) -> Unit,
    onReannounce: (String) -> Unit,
    onSelectVideo: (TorrentFileInfo) -> Unit,
    onAddTrackers: (String) -> Unit,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    val glassStyle = GlassConfigPresets.resolveStyle(isDark)
    val glassMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
    val glassStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
    val writeClipboard = rememberClipboardWriter()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddTrackerSheet by remember { mutableStateOf(false) }

    var snapshot by remember { mutableStateOf(PlayerUiSnapshot()) }
    var controller by remember { mutableStateOf<PlayerController?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var seekHint by remember { mutableStateOf<String?>(null) }
    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }
    var lastSavedPosMs by remember(stream.infoHash, stream.fileIndex) { mutableLongStateOf(0L) }
    val latestSnapshot by rememberUpdatedState(snapshot)
    val currentOnSaveProgress by rememberUpdatedState(onSaveProgress)

    // 检测到有效历史进度时提示用户已自动续播
    LaunchedEffect(stream.infoHash, stream.fileIndex, stream.resumePositionMs) {
        if (stream.resumePositionMs > 0L) {
            onNotify("已从 ${FormatUtils.formatDuration(stream.resumePositionMs)} 继续播放")
        }
    }

    // 每前进 ≥2s 自动落盘记忆播放位置，离开页面时再兜底保存一次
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
    val enabledTrackerCount = trackers.count { it.enabled }
    val livePeerCount = stream.task?.connectedPeers ?: stream.peers.size
    val tabs = remember(hasSiblings, enabledTrackerCount, livePeerCount) {
        if (hasSiblings) {
            listOf("信息", "节点 ($livePeerCount)", "Tracker ($enabledTrackerCount)", "选集")
        } else {
            listOf("信息", "节点 ($livePeerCount)", "Tracker ($enabledTrackerCount)")
        }
    }

    LaunchedEffect(stream.infoHash) {
        while (isActive) {
            onRefreshStats()
            delay(1.seconds)
        }
    }

    // 停留在 Tracker Tab 时周期性实时探测各 Tracker 节点数（15s 间隔兼顾实时性与公共站点限频）
    LaunchedEffect(stream.infoHash, selectedTab) {
        if (selectedTab != 2) return@LaunchedEffect
        while (isActive) {
            onProbeTrackers(stream.infoHash, false)
            delay(15.seconds)
        }
    }

    // 播放中无操作 3.5s 后自动隐藏悬浮控制层
    LaunchedEffect(controlsVisible, interactionTick, snapshot.isPlaying, isDraggingSeek) {
        if (controlsVisible && snapshot.isPlaying && !isDraggingSeek) {
            delay(3.5.seconds)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(900.milliseconds)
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
        PlayerVideoStage(
            stream = stream,
            isFullscreen = isFullscreen,
            snapshot = snapshot,
            controller = controller,
            controlsVisible = controlsVisible,
            seekHint = seekHint,
            isDraggingSeek = isDraggingSeek,
            dragSeekFraction = dragSeekFraction,
            downSpeedText = downSpeedText,
            peerCount = peerCount,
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
        )

        if (!isFullscreen) {
            Spacer(modifier = Modifier.height(14.dp))

            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                onSelect = { idx ->
                    if (idx != selectedTab) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    }
                    selectedTab = idx
                },
                backdrop = backdrop,
                style = glassStyle,
                material = glassMaterial,
                stroke = glassStroke,
                surfaceAlpha = glassConfig.surfaceAlpha,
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
                        onNotify("已复制本地流媒体地址")
                    },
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

    // 播放页内快捷添加 Tracker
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
