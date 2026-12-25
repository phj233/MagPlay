package top.phj233.magplay.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.player.VideoPlayerSurface
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.JumpNext
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val PLAYBACK_SPEEDS = listOf(1f, 1.25f, 1.5f, 2f)

/**
 * 顶部视频播放舞台：承载画面渲染、单击/双击手势、常驻实时网速胶囊与悬浮控制栏。
 */
@Composable
internal fun PlayerVideoStage(
    stream: ActiveStreamState,
    isFullscreen: Boolean,
    snapshot: PlayerUiSnapshot,
    controller: PlayerController?,
    controlsVisible: Boolean,
    seekHint: String?,
    isDraggingSeek: Boolean,
    dragSeekFraction: Float,
    downSpeedText: String,
    peerCount: Int,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    onToggleControls: () -> Unit,
    onShowControls: () -> Unit,
    onInteract: () -> Unit,
    onSeekHint: (String) -> Unit,
    onDragSeekPreview: (Float) -> Unit,
    onDragSeekEnd: () -> Unit,
    onToggleFullscreen: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = if (isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(22.dp))
                .background(Color.Black)
        },
    ) {
        if (stream.isReady) {
            VideoPlayerSurface(
                streamUrl = stream.streamUrl,
                title = stream.fileName,
                initialPositionMs = stream.resumePositionMs,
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
                    text = "正在启动下载并准备播放…",
                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
        }

        // 透明手势层：单击显隐控制栏，双击左右区域快退/快进 10 秒
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller) {
                    detectTapGestures(
                        onTap = { onToggleControls() },
                        onDoubleTap = { offset ->
                            val ctrl = controller ?: return@detectTapGestures
                            val isForward = offset.x > size.width / 2f
                            val delta = if (isForward) 10_000L else -10_000L
                            ctrl.seekBy(delta)
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSeekHint(if (isForward) "快进 10s" else "快退 10s")
                            onShowControls()
                        },
                    )
                },
        )

        // 左上角常驻实时网速胶囊（即便控制层自动隐藏也可一眼看到下载速度）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(if (isFullscreen) 18.dp else 10.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.48f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if ((stream.task?.downloadSpeedBytesPerSec ?: 0L) > 0L) {
                            MagPlayPalette.SuccessDark
                        } else {
                            Color.White.copy(alpha = 0.5f)
                        },
                    ),
            )
            Text(
                text = if (snapshot.isBuffering) "缓冲 · ↓ $downSpeedText" else "↓ $downSpeedText",
                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
            )
        }

        // 播放出错或编码不兼容时展示明确原因与手动重试按钮，避免长时间黑屏
        val errorMessage = snapshot.errorMessage
        if (stream.isReady && !errorMessage.isNullOrBlank() && seekHint == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = errorMessage,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White,
                )
                if (controller != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MagPlayPalette.accent(isDark = true).copy(alpha = 0.85f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                controller.retry()
                                onShowControls()
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "重试播放",
                            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // 双击快进/快退瞬时提示胶囊
        AnimatedVisibility(
            visible = seekHint != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = seekHint.orEmpty(),
                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
            }
        }

        // 悬浮玻璃控制层
        AnimatedVisibility(
            visible = controlsVisible || !snapshot.isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 顶部与底部柔和暗角渐变，保证白色图标与进度条在亮画面下同样清晰
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                            ),
                        ),
                )

                // 右上角倍速药丸 + 全屏按钮
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (isFullscreen) 18.dp else 10.dp),
                ) {
                    if (controller != null) {
                        val speedLabel = if (snapshot.playbackSpeed % 1f == 0f) {
                            "${snapshot.playbackSpeed.toInt()}.0x"
                        } else {
                            "${snapshot.playbackSpeed}x"
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable {
                                    val curIdx = PLAYBACK_SPEEDS.indexOfFirst {
                                        abs(it - snapshot.playbackSpeed) < 0.05f
                                    }
                                    val next = PLAYBACK_SPEEDS[(curIdx + 1) % PLAYBACK_SPEEDS.size]
                                    controller.setSpeed(next)
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    onInteract()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = speedLabel,
                                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onToggleFullscreen()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) {
                                MiuixIcons.Symbol.Close1.toImageVector()
                            } else {
                                MiuixIcons.Symbol.FullScreen.toImageVector()
                            },
                            contentDescription = if (isFullscreen) "退出全屏" else "全屏播放",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // 中央播放主控组（JumpNext/JumpPrevious 图标箭头方向在 miuix-icons-symbol 中与命名相反）
                if (controller != null && seekHint == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.align(Alignment.Center),
                    ) {
                        PlayerRoundAction(
                            icon = MiuixIcons.Symbol.JumpNext.toImageVector(),
                            contentDescription = "快退 10 秒",
                            sizeDp = 42,
                            iconDp = 20,
                            onClick = {
                                controller.seekBy(-10_000L)
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onInteract()
                            },
                        )
                        PlayerRoundAction(
                            icon = if (snapshot.isPlaying) {
                                MiuixIcons.Symbol.Pause.toImageVector()
                            } else {
                                MiuixIcons.Symbol.Play.toImageVector()
                            },
                            contentDescription = if (snapshot.isPlaying) "暂停" else "播放",
                            sizeDp = 56,
                            iconDp = 26,
                            highlighted = true,
                            onClick = {
                                controller.togglePlayPause()
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onInteract()
                            },
                        )
                        PlayerRoundAction(
                            icon = MiuixIcons.Symbol.JumpPrevious.toImageVector(),
                            contentDescription = "快进 10 秒",
                            sizeDp = 42,
                            iconDp = 20,
                            onClick = {
                                controller.seekBy(10_000L)
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                onInteract()
                            },
                        )
                    }
                }

                // 底部现代进度条
                if (controller != null && snapshot.durationMs > 0L) {
                    val displayFraction = if (isDraggingSeek) {
                        dragSeekFraction
                    } else {
                        (snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()).coerceIn(0f, 1f)
                    }
                    val displayPosMs = if (isDraggingSeek) {
                        (dragSeekFraction * snapshot.durationMs).toLong()
                    } else {
                        snapshot.positionMs
                    }

                    val bufferedFraction = (snapshot.bufferedPositionMs.toFloat() / snapshot.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(
                                horizontal = if (isFullscreen) 24.dp else 14.dp,
                                vertical = if (isFullscreen) 14.dp else 10.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${FormatUtils.formatDuration(displayPosMs)} / ${FormatUtils.formatDuration(snapshot.durationMs)}",
                                style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                                color = Color.White,
                            )
                            Text(
                                text = "$peerCount Peers",
                                style = MiuixTheme.textStyles.footnote2,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                        PlayerSeekBar(
                            progress = displayFraction,
                            buffered = bufferedFraction,
                            accentColor = MagPlayPalette.accent(isDark = true),
                            onSeekPreview = onDragSeekPreview,
                            onSeekCommit = { fraction ->
                                controller.seekTo((fraction * snapshot.durationMs).toLong())
                                onDragSeekEnd()
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            },
                            onSeekCancel = onDragSeekEnd,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 纤细现代视频进度条：底轨 + 缓冲轨 + 已播轨 + 白色圆点拖拽手柄，避免设置页粗滑块遮挡画面。
 */
@Composable
private fun PlayerSeekBar(
    progress: Float,
    buffered: Float,
    accentColor: Color,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
) {
    var latestFraction by remember { mutableFloatStateOf(progress) }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekCommit(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekPreview(latestFraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekPreview(latestFraction)
                    },
                    onDragEnd = { onSeekCommit(latestFraction) },
                    onDragCancel = onSeekCancel,
                )
            },
    ) {
        val trackHeight = 3.5.dp.toPx()
        val cy = size.height / 2f
        val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)
        // 未缓冲底轨
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(0f, cy - trackHeight / 2f),
            size = Size(size.width, trackHeight),
            cornerRadius = corner,
        )
        // 缓冲轨
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(0f, cy - trackHeight / 2f),
            size = Size(size.width * buffered.coerceIn(0f, 1f), trackHeight),
            cornerRadius = corner,
        )
        // 已播放进度轨
        val playW = size.width * progress.coerceIn(0f, 1f)
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(0f, cy - trackHeight / 2f),
            size = Size(playW, trackHeight),
            cornerRadius = corner,
        )
        // 精致白色拖拽圆点
        drawCircle(
            color = Color.White,
            radius = 6.dp.toPx(),
            center = Offset(playW, cy),
        )
    }
}

@Composable
private fun PlayerRoundAction(
    icon: ImageVector,
    contentDescription: String,
    sizeDp: Int,
    iconDp: Int,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                if (highlighted) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.42f),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconDp.dp),
        )
    }
}
