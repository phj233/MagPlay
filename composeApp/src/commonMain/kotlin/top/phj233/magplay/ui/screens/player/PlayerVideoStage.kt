package top.phj233.magplay.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.platform.PlayerSystemAdjuster
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerResizeMode
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.player.VideoPlayerSurface
import top.phj233.magplay.ui.screens.player.stage.CenterGlassPill
import top.phj233.magplay.ui.screens.player.stage.PlayerAdjustOverlay
import top.phj233.magplay.ui.screens.player.stage.PlayerBufferingOverlay
import top.phj233.magplay.ui.screens.player.stage.PlayerCompactControls
import top.phj233.magplay.ui.screens.player.stage.PlayerErrorOverlay
import top.phj233.magplay.ui.screens.player.stage.PlayerFullscreenControls
import top.phj233.magplay.ui.screens.player.stage.PlayerSheetType
import top.phj233.magplay.ui.screens.player.stage.SeekPreviewBubble
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_buffering
import top.phj233.magplay.generated.resources.player_buffering_tail_compact
import top.phj233.magplay.generated.resources.player_buffering_tail_full
import top.phj233.magplay.generated.resources.player_long_press_speed
import top.phj233.magplay.generated.resources.player_preparing
import top.phj233.magplay.generated.resources.player_resize_fill
import top.phj233.magplay.generated.resources.player_resize_fit
import top.phj233.magplay.generated.resources.player_resize_hint
import top.phj233.magplay.generated.resources.player_resize_zoom
import top.phj233.magplay.generated.resources.player_seek_backward_hint
import top.phj233.magplay.generated.resources.player_seek_forward_hint

private enum class DragGestureKind { NONE, SEEK, BRIGHTNESS, VOLUME }

/**
 * 顶部视频播放舞台：
 * - 无常驻覆盖 UI，轻点唤出后按用户配置延迟自动完全隐藏
 * - 支持单击显隐、双击快退/快进、长按临时倍速、横滑改时间（附缩略图预览）、左亮度右音量垂直滑动
 * - 全程采用深烟通透玻璃控件，避免无 Backdrop / 浅色模式下出现刺眼灰白按钮
 */
@Composable
internal fun PlayerVideoStage(
    stream: ActiveStreamState,
    isFullscreen: Boolean,
    isLocked: Boolean,
    playerConfig: PlayerConfig,
    systemAdjuster: PlayerSystemAdjuster,
    snapshot: PlayerUiSnapshot,
    controller: PlayerController?,
    controlsVisible: Boolean,
    seekHint: String?,
    isDraggingSeek: Boolean,
    dragSeekFraction: Float,
    downSpeedText: String,
    peerCount: Int,
    hasNextEpisode: Boolean,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    onToggleControls: () -> Unit,
    onShowControls: () -> Unit,
    onToggleLock: () -> Unit,
    onInteract: () -> Unit,
    onSeekHint: (String) -> Unit,
    onDragSeekPreview: (Float) -> Unit,
    onDragSeekEnd: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onNextEpisode: () -> Unit,
    onOpenSheet: (PlayerSheetType) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val resizeFitLabel = stringResource(Res.string.player_resize_fit)
    val resizeZoomLabel = stringResource(Res.string.player_resize_zoom)
    val resizeFillLabel = stringResource(Res.string.player_resize_fill)
    val resizeHintTpl = stringResource(Res.string.player_resize_hint, "%1\$s")
    val seekForwardTpl = stringResource(Res.string.player_seek_forward_hint, "%1\$d")
    val seekBackwardTpl = stringResource(Res.string.player_seek_backward_hint, "%1\$d")
    val currentConfig by rememberUpdatedState(playerConfig)
    val currentSnapshot by rememberUpdatedState(snapshot)
    val currentController by rememberUpdatedState(controller)
    val currentLocked by rememberUpdatedState(isLocked)
    val currentOnDragSeekPreview by rememberUpdatedState(onDragSeekPreview)
    val currentOnDragSeekEnd by rememberUpdatedState(onDragSeekEnd)
    val currentOnToggleControls by rememberUpdatedState(onToggleControls)
    val currentOnShowControls by rememberUpdatedState(onShowControls)
    val currentOnSeekHint by rememberUpdatedState(onSeekHint)

    var dragKind by remember { mutableStateOf(DragGestureKind.NONE) }
    var dragStartPosMs by remember { mutableLongStateOf(0L) }
    var dragStartValue by remember { mutableFloatStateOf(0f) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    var pendingSeekFraction by remember { mutableFloatStateOf(0f) }
    var adjustFraction by remember { mutableFloatStateOf(0f) }
    var isLongPressing by remember { mutableStateOf(false) }
    var speedBeforeLongPress by remember { mutableFloatStateOf(1f) }
    var previewFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var previewFramePosMs by remember { mutableLongStateOf(-1L) }

    val displayFraction = when {
        isDraggingSeek && snapshot.durationMs > 0L -> dragSeekFraction
        snapshot.durationMs > 0L -> (snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val displayPosMs = if (isDraggingSeek && snapshot.durationMs > 0L) {
        (dragSeekFraction * snapshot.durationMs).toLong()
    } else {
        snapshot.positionMs
    }
    val currentDisplayPosMs by rememberUpdatedState(displayPosMs)
    val bufferedFraction = if (snapshot.durationMs > 0L) {
        (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    // 仅当缓存帧时间戳与当前目标时间偏差在 2.5s 内时展示，杜绝旧位置缩略图张冠李戴
    val visiblePreviewFrame = previewFrame?.takeIf {
        isDraggingSeek && previewFramePosMs >= 0L && abs(previewFramePosMs - displayPosMs) <= 2_500L
    }

    // 连续拖动期间按最新目标时间桶串行抓帧；返回时若手指已滑远则丢弃过时结果
    LaunchedEffect(isDraggingSeek, playerConfig.enableSeekPreviewThumbnail, controller) {
        if (!isDraggingSeek || !playerConfig.enableSeekPreviewThumbnail || controller == null) {
            previewFrame = null
            previewFramePosMs = -1L
            return@LaunchedEffect
        }
        var lastRequestedBucket = -1L
        while (isActive) {
            val targetMs = currentDisplayPosMs
            val bucketMs = (targetMs / 1_000L) * 1_000L
            if (bucketMs != lastRequestedBucket) {
                lastRequestedBucket = bucketMs
                val frame = controller.loadPreviewFrame(bucketMs)
                if (frame != null && abs(bucketMs - currentDisplayPosMs) <= 2_500L) {
                    previewFrame = frame
                    previewFramePosMs = bucketMs
                }
            }
            delay(60.milliseconds)
        }
    }

    val overlayVisible = controlsVisible || (!snapshot.isPlaying && !isLocked && dragKind == DragGestureKind.NONE)
    val shouldShowStageControls = stream.isReady && overlayVisible && dragKind == DragGestureKind.NONE

    val stageModifier = if (isFullscreen) {
        Modifier.fillMaxSize().background(Color.Black)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
    }

    Box(modifier = stageModifier) {
        if (stream.isReady) {
            VideoPlayerSurface(
                streamUrl = stream.streamUrl,
                title = stream.fileName,
                initialPositionMs = stream.resumePositionMs,
                playerConfig = playerConfig,
                controlsVisible = shouldShowStageControls && !isLocked,
                onSnapshot = onSnapshot,
                onControllerReady = onControllerReady,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfiniteProgressIndicator()
                Text(
                    text = stringResource(Res.string.player_preparing),
                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }

        // 统一手势交互层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { currentOnToggleControls() },
                        onDoubleTap = { offset ->
                            if (currentLocked) {
                                currentOnToggleControls()
                                return@detectTapGestures
                            }
                            val ctrl = currentController ?: return@detectTapGestures
                            val stepSec = currentConfig.doubleTapSeekSec.coerceIn(5, 30)
                            val isForward = offset.x > size.width / 2f
                            ctrl.seekBy((if (isForward) stepSec else -stepSec) * 1_000L)
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            currentOnSeekHint(
                                (if (isForward) seekForwardTpl else seekBackwardTpl)
                                    .replace("%1\$d", stepSec.toString()),
                            )
                            currentOnShowControls()
                        },
                        onLongPress = {
                            if (currentLocked) return@detectTapGestures
                            val ctrl = currentController ?: return@detectTapGestures
                            if (!currentSnapshot.isPlaying) return@detectTapGestures
                            speedBeforeLongPress = currentSnapshot.playbackSpeed
                            isLongPressing = true
                            ctrl.setSpeed(currentConfig.longPressSpeed.coerceIn(1.5f, 3.0f))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (isLongPressing) {
                                isLongPressing = false
                                currentController?.setSpeed(speedBeforeLongPress)
                            }
                        },
                    )
                }
                .pointerInput(systemAdjuster) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            if (currentLocked) return@detectDragGestures
                            dragKind = DragGestureKind.NONE
                            dragAccumX = 0f
                            dragAccumY = 0f
                            dragStartPosMs = currentSnapshot.positionMs
                            pendingSeekFraction = if (currentSnapshot.durationMs > 0L) {
                                (currentSnapshot.positionMs.toFloat() / currentSnapshot.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            dragStartValue = if (startOffset.x < size.width / 2f) {
                                systemAdjuster.getBrightness()
                            } else {
                                systemAdjuster.getVolume()
                            }
                        },
                        onDrag = { change, dragAmount ->
                            if (currentLocked) return@detectDragGestures
                            dragAccumX += dragAmount.x
                            dragAccumY += dragAmount.y
                            if (dragKind == DragGestureKind.NONE) {
                                if (abs(dragAccumX) < 18f && abs(dragAccumY) < 18f) return@detectDragGestures
                                dragKind = when {
                                    abs(dragAccumX) >= abs(dragAccumY) &&
                                        currentConfig.enableHorizontalSeekGesture &&
                                        currentSnapshot.durationMs > 0L &&
                                        currentController != null -> DragGestureKind.SEEK
                                    abs(dragAccumY) > abs(dragAccumX) &&
                                        currentConfig.enableVerticalGestures &&
                                        systemAdjuster.isSupported -> {
                                        if (change.position.x < size.width / 2f) DragGestureKind.BRIGHTNESS else DragGestureKind.VOLUME
                                    }
                                    else -> return@detectDragGestures
                                }
                            }
                            change.consume()
                            when (dragKind) {
                                DragGestureKind.SEEK -> {
                                    val spanMs = currentConfig.horizontalSeekSecondsPerScreen.coerceIn(30, 300) * 1_000f
                                    val deltaMs = (dragAccumX / size.width.coerceAtLeast(1)) * spanMs
                                    val targetMs = (dragStartPosMs + deltaMs.toLong()).coerceIn(0L, currentSnapshot.durationMs)
                                    val fraction = (targetMs.toFloat() / currentSnapshot.durationMs.toFloat()).coerceIn(0f, 1f)
                                    pendingSeekFraction = fraction
                                    currentOnDragSeekPreview(fraction)
                                }
                                DragGestureKind.BRIGHTNESS -> {
                                    val next = (dragStartValue - dragAccumY / (size.height.coerceAtLeast(1) * 0.78f)).coerceIn(0.02f, 1f)
                                    adjustFraction = next
                                    systemAdjuster.setBrightness(next)
                                }
                                DragGestureKind.VOLUME -> {
                                    val next = (dragStartValue - dragAccumY / (size.height.coerceAtLeast(1) * 0.78f)).coerceIn(0f, 1f)
                                    adjustFraction = next
                                    systemAdjuster.setVolume(next)
                                }
                                DragGestureKind.NONE -> Unit
                            }
                        },
                        onDragEnd = {
                            if (dragKind == DragGestureKind.SEEK && currentSnapshot.durationMs > 0L) {
                                val targetMs = (pendingSeekFraction.coerceIn(0f, 1f) * currentSnapshot.durationMs).toLong()
                                currentController?.seekTo(targetMs)
                                currentOnDragSeekEnd()
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            dragKind = DragGestureKind.NONE
                        },
                        onDragCancel = {
                            if (dragKind == DragGestureKind.SEEK) currentOnDragSeekEnd()
                            dragKind = DragGestureKind.NONE
                        },
                    )
                },
        )

        // 中央缓冲提示：尚无完整校验分片时展示已拉取字节数，避免大分片等待首尾索引期间长期显示 0%
        if (stream.isReady && snapshot.isBuffering && snapshot.errorMessage.isNullOrBlank() && dragKind == DragGestureKind.NONE && seekHint == null) {
            val task = stream.task
            val bufferingLabel = if (task != null && task.checkedPieces == 0 && task.fetchedBytes > 0L) {
                val fetched = FormatUtils.formatBytes(task.fetchedBytes)
                if (isFullscreen) {
                    stringResource(Res.string.player_buffering_tail_full, fetched, downSpeedText)
                } else {
                    stringResource(Res.string.player_buffering_tail_compact, fetched, downSpeedText)
                }
            } else {
                stringResource(Res.string.player_buffering, downSpeedText)
            }
            PlayerBufferingOverlay(
                downSpeedText = downSpeedText,
                compact = !isFullscreen,
                label = bufferingLabel,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        AnimatedVisibility(
            visible = isLongPressing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (isFullscreen) 26.dp else 12.dp),
        ) {
            CenterGlassPill(text = stringResource(Res.string.player_long_press_speed, playerConfig.longPressSpeed))
        }

        AnimatedVisibility(
            visible = dragKind == DragGestureKind.SEEK && snapshot.durationMs > 0L,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val deltaSec = (displayPosMs - dragStartPosMs) / 1_000L
            SeekPreviewBubble(
                targetMs = displayPosMs,
                frame = visiblePreviewFrame,
                showImageSlot = playerConfig.enableSeekPreviewThumbnail && visiblePreviewFrame != null,
                widthDp = if (isFullscreen) 172.dp else 132.dp,
                deltaText = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s",
            )
        }

        AnimatedVisibility(
            visible = dragKind == DragGestureKind.BRIGHTNESS || dragKind == DragGestureKind.VOLUME,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            PlayerAdjustOverlay(
                isBrightness = dragKind == DragGestureKind.BRIGHTNESS,
                fraction = adjustFraction,
            )
        }

        AnimatedVisibility(
            visible = seekHint != null && dragKind == DragGestureKind.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            CenterGlassPill(text = seekHint.orEmpty())
        }

        val errorMessage = snapshot.errorMessage
        if (stream.isReady && !errorMessage.isNullOrBlank() && seekHint == null && dragKind == DragGestureKind.NONE) {
            PlayerErrorOverlay(
                message = errorMessage,
                showRetry = controller != null,
                onRetry = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    controller?.retry()
                    onShowControls()
                },
                modifier = Modifier.align(Alignment.Center),
            )
        }

        AnimatedVisibility(
            visible = shouldShowStageControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            val commitSeek: (Float) -> Unit = { fraction ->
                controller?.seekTo((fraction * snapshot.durationMs).toLong())
                onDragSeekEnd()
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            if (isFullscreen) {
                PlayerFullscreenControls(
                    title = stream.fileName,
                    downSpeedText = downSpeedText,
                    peerCount = peerCount,
                    hasNextEpisode = hasNextEpisode,
                    isLocked = isLocked,
                    snapshot = snapshot,
                    controller = controller,
                    isDraggingSeek = isDraggingSeek,
                    displayFraction = displayFraction,
                    displayPosMs = displayPosMs,
                    bufferedFraction = bufferedFraction,
                    previewFrame = visiblePreviewFrame,
                    previewEnabled = playerConfig.enableSeekPreviewThumbnail,
                    onBack = onToggleFullscreen,
                    onToggleLock = onToggleLock,
                    onCycleResizeMode = {
                        val entries = PlayerResizeMode.entries
                        val next = entries[(snapshot.resizeMode.ordinal + 1) % entries.size]
                        controller?.setResizeMode(next)
                        val label = when (next) {
                            PlayerResizeMode.FIT -> resizeFitLabel
                            PlayerResizeMode.ZOOM -> resizeZoomLabel
                            PlayerResizeMode.FILL -> resizeFillLabel
                        }
                        onSeekHint(resizeHintTpl.replace("%1\$s", label))
                    },
                    onNextEpisode = onNextEpisode,
                    onOpenSubtitles = { onOpenSheet(PlayerSheetType.SUBTITLES) },
                    onOpenAudioTracks = { onOpenSheet(PlayerSheetType.AUDIO) },
                    onOpenSpeed = { onOpenSheet(PlayerSheetType.SPEED) },
                    onOpenEpisodes = { onOpenSheet(PlayerSheetType.EPISODES) },
                    onOpenMore = { onOpenSheet(PlayerSheetType.SETTINGS) },
                    onSeekPreview = onDragSeekPreview,
                    onSeekCommit = commitSeek,
                    onSeekCancel = onDragSeekEnd,
                    onInteract = onInteract,
                )
            } else {
                PlayerCompactControls(
                    title = stream.fileName,
                    downSpeedText = downSpeedText,
                    snapshot = snapshot,
                    controller = controller,
                    isDraggingSeek = isDraggingSeek,
                    displayFraction = displayFraction,
                    displayPosMs = displayPosMs,
                    bufferedFraction = bufferedFraction,
                    previewFrame = visiblePreviewFrame,
                    previewEnabled = playerConfig.enableSeekPreviewThumbnail,
                    onSeekPreview = onDragSeekPreview,
                    onSeekCommit = commitSeek,
                    onSeekCancel = onDragSeekEnd,
                    onOpenMore = { onOpenSheet(PlayerSheetType.SETTINGS) },
                    onToggleFullscreen = onToggleFullscreen,
                    onInteract = onInteract,
                )
            }
        }
    }
}
