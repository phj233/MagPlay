package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_seek_backward_hint
import top.phj233.magplay.generated.resources.player_seek_forward_hint
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.ui.platform.PlayerSystemAdjuster
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import kotlin.math.abs

internal enum class PlayerDragKind { NONE, SEEK, BRIGHTNESS, VOLUME }

/**
 * 播放舞台统一手势层：单击显隐、双击快退/快进、长按倍速、横滑调进度与左亮度右音量垂直滑动。
 */
@Composable
internal fun PlayerStageGestureOverlay(
    isLocked: Boolean,
    playerConfig: PlayerConfig,
    systemAdjuster: PlayerSystemAdjuster,
    snapshot: PlayerUiSnapshot,
    controller: PlayerController?,
    onDragKindChange: (PlayerDragKind) -> Unit,
    onAdjustFractionChange: (Float) -> Unit,
    onLongPressingChange: (Boolean) -> Unit,
    onToggleControls: () -> Unit,
    onShowControls: () -> Unit,
    onSeekHint: (String) -> Unit,
    onDragSeekPreview: (Float) -> Unit,
    onDragSeekEnd: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val seekForwardTpl = stringResource(Res.string.player_seek_forward_hint, "%1\$d")
    val seekBackwardTpl = stringResource(Res.string.player_seek_backward_hint, "%1\$d")
    val currentConfig by rememberUpdatedState(playerConfig)
    val currentSnapshot by rememberUpdatedState(snapshot)
    val currentController by rememberUpdatedState(controller)
    val currentLocked by rememberUpdatedState(isLocked)
    val currentOnDragKindChange by rememberUpdatedState(onDragKindChange)
    val currentOnAdjustFractionChange by rememberUpdatedState(onAdjustFractionChange)
    val currentOnLongPressingChange by rememberUpdatedState(onLongPressingChange)
    val currentOnDragSeekPreview by rememberUpdatedState(onDragSeekPreview)
    val currentOnDragSeekEnd by rememberUpdatedState(onDragSeekEnd)
    val currentOnToggleControls by rememberUpdatedState(onToggleControls)
    val currentOnShowControls by rememberUpdatedState(onShowControls)
    val currentOnSeekHint by rememberUpdatedState(onSeekHint)

    var dragKind by remember { mutableStateOf(PlayerDragKind.NONE) }
    var dragStartPosMs by remember { mutableLongStateOf(0L) }
    var dragStartValue by remember { mutableFloatStateOf(0f) }
    var dragAccumX by remember { mutableFloatStateOf(0f) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    var pendingSeekFraction by remember { mutableFloatStateOf(0f) }
    var isLongPressing by remember { mutableStateOf(false) }
    var speedBeforeLongPress by remember { mutableFloatStateOf(1f) }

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
                        currentOnLongPressingChange(true)
                        ctrl.setSpeed(currentConfig.longPressSpeed.coerceIn(1.5f, 3.0f))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isLongPressing) {
                            isLongPressing = false
                            currentOnLongPressingChange(false)
                            currentController?.setSpeed(speedBeforeLongPress)
                        }
                    },
                )
            }
            .pointerInput(systemAdjuster) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (currentLocked) return@detectDragGestures
                        dragKind = PlayerDragKind.NONE
                        currentOnDragKindChange(PlayerDragKind.NONE)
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
                        if (dragKind == PlayerDragKind.NONE) {
                            if (abs(dragAccumX) < 18f && abs(dragAccumY) < 18f) return@detectDragGestures
                            dragKind = when {
                                abs(dragAccumX) >= abs(dragAccumY) &&
                                    currentConfig.enableHorizontalSeekGesture &&
                                    currentSnapshot.durationMs > 0L &&
                                    currentController != null -> PlayerDragKind.SEEK
                                abs(dragAccumY) > abs(dragAccumX) &&
                                    currentConfig.enableVerticalGestures &&
                                    systemAdjuster.isSupported -> {
                                    if (change.position.x < size.width / 2f) {
                                        PlayerDragKind.BRIGHTNESS
                                    } else {
                                        PlayerDragKind.VOLUME
                                    }
                                }
                                else -> return@detectDragGestures
                            }
                            currentOnDragKindChange(dragKind)
                        }
                        change.consume()
                        when (dragKind) {
                            PlayerDragKind.SEEK -> {
                                val spanMs = currentConfig.horizontalSeekSecondsPerScreen.coerceIn(30, 300) * 1_000f
                                val deltaMs = (dragAccumX / size.width.coerceAtLeast(1)) * spanMs
                                val targetMs = (dragStartPosMs + deltaMs.toLong()).coerceIn(0L, currentSnapshot.durationMs)
                                val fraction = (targetMs.toFloat() / currentSnapshot.durationMs.toFloat()).coerceIn(0f, 1f)
                                pendingSeekFraction = fraction
                                currentOnDragSeekPreview(fraction)
                            }
                            PlayerDragKind.BRIGHTNESS -> {
                                val next = (dragStartValue - dragAccumY / (size.height.coerceAtLeast(1) * 0.78f)).coerceIn(0.02f, 1f)
                                currentOnAdjustFractionChange(next)
                                systemAdjuster.setBrightness(next)
                            }
                            PlayerDragKind.VOLUME -> {
                                val next = (dragStartValue - dragAccumY / (size.height.coerceAtLeast(1) * 0.78f)).coerceIn(0f, 1f)
                                currentOnAdjustFractionChange(next)
                                systemAdjuster.setVolume(next)
                            }
                            PlayerDragKind.NONE -> Unit
                        }
                    },
                    onDragEnd = {
                        if (dragKind == PlayerDragKind.SEEK && currentSnapshot.durationMs > 0L) {
                            val targetMs = (pendingSeekFraction.coerceIn(0f, 1f) * currentSnapshot.durationMs).toLong()
                            currentController?.seekTo(targetMs)
                            currentOnDragSeekEnd()
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        dragKind = PlayerDragKind.NONE
                        currentOnDragKindChange(PlayerDragKind.NONE)
                    },
                    onDragCancel = {
                        if (dragKind == PlayerDragKind.SEEK) currentOnDragSeekEnd()
                        dragKind = PlayerDragKind.NONE
                        currentOnDragKindChange(PlayerDragKind.NONE)
                    },
                )
            },
    )
}
