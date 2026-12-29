package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_preview_frame

/**
 * 纤细视频进度条（底轨 + 缓冲轨 + 已播轨 + 拖拽圆点），
 * 支持在拖动时于触点上方悬浮展示缩略图与目标时间预览卡片。
 */
@Composable
internal fun PlayerSeekBar(
    progress: Float,
    buffered: Float,
    durationMs: Long,
    accentColor: Color,
    isDragging: Boolean,
    previewFrame: ImageBitmap?,
    previewEnabled: Boolean,
    compact: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var latestFraction by remember { mutableFloatStateOf(progress) }
    val currentOnSeekPreview by rememberUpdatedState(onSeekPreview)
    val currentOnSeekCommit by rememberUpdatedState(onSeekCommit)
    val currentOnSeekCancel by rememberUpdatedState(onSeekCancel)
    val trackHeightDp = if (compact) 2.5.dp else 3.5.dp
    val thumbRadiusDp = if (isDragging) 7.dp else if (compact) 4.5.dp else 6.dp
    val barHeightDp = if (compact) 20.dp else 26.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeightDp),
    ) {
        val density = LocalDensity.current
        val barWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val bubbleGapPx = with(density) { (if (compact) 8.dp else 10.dp).roundToPx() }

        // 拖动时将预览气泡作为 0x0 零占位浮层放在轨道正上方，绝不撑高进度条或引起底栏跳动
        if (isDragging && durationMs > 0L) {
            val previewWidth = if (compact) 112.dp else 148.dp
            val targetMs = (progress.coerceIn(0f, 1f) * durationMs).toLong()
            val anchorFraction = progress.coerceIn(0f, 1f)

            SeekPreviewBubble(
                targetMs = targetMs,
                frame = previewFrame,
                showImageSlot = previewEnabled && previewFrame != null,
                widthDp = previewWidth,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Int.MAX_VALUE),
                        )
                        val anchorX = barWidthPx * anchorFraction
                        val clampedX = (anchorX - placeable.width / 2f)
                            .coerceIn(0f, (barWidthPx - placeable.width).coerceAtLeast(0f))
                            .roundToInt()
                        layout(0, 0) {
                            placeable.place(clampedX, -placeable.height - bubbleGapPx)
                        }
                    },
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeightDp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        currentOnSeekCommit(fraction)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            latestFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            currentOnSeekPreview(latestFraction)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            latestFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            currentOnSeekPreview(latestFraction)
                        },
                        onDragEnd = { currentOnSeekCommit(latestFraction) },
                        onDragCancel = { currentOnSeekCancel() },
                    )
                },
        ) {
            val trackH = trackHeightDp.toPx()
            val cy = size.height / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.52f),
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width * buffered.coerceIn(0f, 1f), trackH),
                cornerRadius = corner,
            )
            val playW = size.width * progress.coerceIn(0f, 1f)
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(playW, trackH),
                cornerRadius = corner,
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadiusDp.toPx(),
                center = Offset(playW, cy),
            )
        }
    }
}

@Composable
internal fun SeekPreviewBubble(
    targetMs: Long,
    frame: ImageBitmap?,
    showImageSlot: Boolean,
    widthDp: Dp,
    modifier: Modifier = Modifier,
    deltaText: String? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    val panelMod = modifier
        .clip(shape)
        .background(PlayerPanelFill)
        .border(0.7.dp, PlayerGlassBorder, shape)
        .padding(4.dp)

    Column(
        modifier = panelMod.then(if (showImageSlot) Modifier.width(widthDp) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showImageSlot && frame != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black),
            ) {
                Image(
                    bitmap = frame,
                    contentDescription = stringResource(Res.string.player_preview_frame),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        val text = if (!deltaText.isNullOrBlank()) {
            "${FormatUtils.formatDuration(targetMs)}  $deltaText"
        } else {
            FormatUtils.formatDuration(targetMs)
        }
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            maxLines = 1,
        )
    }
}
