package top.phj233.magplay.ui.components.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 对齐 iOS 26 / KernelSU / FlClash 的悬浮液态玻璃导航栏。
 * 复用 miuix-blur 与 miuix-material：静止态克制，按住/拖动时浮起真正的透明玻璃透镜胶囊。
 */
@Composable
fun LiquidLensNavigationBar(
    items: List<GlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop,
    isDark: Boolean,
    style: GlassStyle,
    material: GlassMaterial?,
    stroke: EdgeStroke?,
    alpha: Float,
    indicatorColor: Color,
    indicatorPressedColor: Color,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    defaultWindowInsetsPadding: Boolean = true,
    shadow: GlassShadow? = GlassShadows.Float,
    height: Dp = GlassNavigationBarDefaults.Height,
    lensScale: Float = 1.18f,
    lensIor: Float = 1.48f,
    selectedColor: Color = if (MiuixTheme.isDynamicColor) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground,
    unselectedColor: Color = MiuixTheme.colorScheme.onBackground,
) {
    if (items.isEmpty()) return
    val index = selectedIndex.coerceIn(0, items.lastIndex)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val barShape = remember { GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50)) }
    val lensShape = remember { GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50)) }
    val labelSize = with(density) {
        if (fontScale >= 1.6f) GlassNavigationBarDefaults.LargeLabelSize.toSp() else GlassNavigationBarDefaults.LabelSize.toSp()
    }
    val contentInset = with(density) { GlassNavigationBarDefaults.ContentPaddingHorizontal.toPx() }
    val overhang = with(density) { GlassNavigationBarDefaults.IndicatorOverhang.toPx() }
    val indicatorPadV = GlassNavigationBarDefaults.IndicatorPaddingVertical

    val barWidthPx = remember { mutableIntStateOf(0) }
    val barHeightPx = remember { mutableIntStateOf(with(density) { height.roundToPx() }) }
    val pressedIndex = remember { mutableIntStateOf(-1) }
    val isDragging = remember { mutableStateOf(false) }
    var settleGeneration by remember { mutableIntStateOf(0) }
    val onSelectState by rememberUpdatedState(onSelect)

    val showScale = remember { Animatable(if (visible) 1f else GlassMotion.NAV_HIDE_SCALE) }
    var interactionEnabled by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            interactionEnabled = true
            delay(GlassMotion.NAV_SHOW_DELAY_MS.milliseconds)
            showScale.animateTo(1f, GlassMotion.navShowHide())
        } else {
            showScale.animateTo(GlassMotion.NAV_HIDE_SCALE, GlassMotion.navShowHide())
            interactionEnabled = false
        }
    }

    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }
    fun animateEdges(
        newLeft: Float,
        newRight: Float,
        leftSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft <= left.value),
        rightSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft > left.value),
    ) {
        if (left.targetValue == newLeft && right.targetValue == newRight) return
        scope.launch { left.animateTo(newLeft, leftSpring) }
        scope.launch { right.animateTo(newRight, rightSpring) }
    }

    LaunchedEffect(index, settleGeneration, items.size, contentInset, overhang) {
        snapshotFlow { barWidthPx.intValue }.collectLatest { width ->
            if (isDragging.value || width <= contentInset * 2f) return@collectLatest
            val slot = ((width - contentInset * 2f) / items.size).coerceAtLeast(0f)
            val targetLeft = contentInset - overhang + index * slot
            val targetRight = contentInset + overhang + (index + 1) * slot
            if (right.value <= left.value) {
                left.snapTo(targetLeft)
                right.snapTo(targetRight)
            } else {
                animateEdges(targetLeft, targetRight)
            }
        }
    }

    val isPressed = pressedIndex.intValue >= 0
    val lensProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) GlassMotion.springOf(0.72f, 0.24f) else GlassMotion.springOf(0.88f, 0.30f),
        label = "liquidLensProgress",
    )

    val barBackdrop = rememberLayerBackdrop()
    val lensBackdrop = remember(backdrop, barBackdrop) {
        CombinedBackdrop(background = backdrop, foreground = barBackdrop)
    }

    val horizontalInsetsModifier = if (defaultWindowInsetsPadding) {
        val cutout = WindowInsets.displayCutout
        val navBars = WindowInsets.navigationBars
        val insets = remember(cutout, navBars) { cutout.union(navBars).only(WindowInsetsSides.Horizontal) }
        Modifier.windowInsetsPadding(insets)
    } else {
        Modifier
    }
    val bottomInsetsModifier = if (defaultWindowInsetsPadding) {
        val navBars = WindowInsets.navigationBars
        Modifier.windowInsetsPadding(navBars.only(WindowInsetsSides.Bottom))
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .then(horizontalInsetsModifier)
            .then(bottomInsetsModifier)
            .then(modifier)
            .fillMaxWidth()
            .graphicsLayer {
                val show = showScale.value
                val visibility = ((show - GlassMotion.NAV_HIDE_SCALE) / (1f - GlassMotion.NAV_HIDE_SCALE))
                    .coerceIn(0f, 1f)
                scaleX = show
                scaleY = show
                this.alpha = visibility
                val blurPx = ((1f - visibility) * GlassMotion.NAV_HIDE_BLUR_DP).dp.toPx()
                renderEffect = if (blurPx > 0.5f) BlurEffect(blurPx, blurPx, TileMode.Decal) else null
            }
            .onSizeChanged {
                barWidthPx.intValue = it.width
                barHeightPx.intValue = it.height
            }
            .then(
                if (interactionEnabled) {
                    Modifier.pointerInput(items.size, contentInset, overhang, layoutDirection) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val width = size.width.toFloat()
                            if (width <= contentInset * 2f) return@awaitEachGesture
                            val slotWidth = (width - contentInset * 2f) / items.size
                            fun logicalX(x: Float) = if (layoutDirection == LayoutDirection.Rtl) width - x else x
                            fun indexAt(x: Float): Int = ((x - contentInset) / slotWidth)
                                .toInt()
                                .coerceIn(0, items.lastIndex)

                            val minLeft = contentInset - overhang
                            val downX = logicalX(down.position.x)
                            var selectionX = downX
                            var current = indexAt(downX)
                            pressedIndex.intValue = current
                            isDragging.value = true
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)

                            val pressedLeft = minLeft + current * slotWidth
                            animateEdges(pressedLeft, pressedLeft + slotWidth + overhang * 2f)
                            var grabOffset = Float.NaN
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.isConsumed) break
                                    if (!change.pressed) {
                                        if (change.changedToUp()) {
                                            val releaseDelta = change.position.x - change.previousPosition.x
                                            selectionX += if (layoutDirection == LayoutDirection.Rtl) -releaseDelta else releaseDelta
                                            onSelectState(indexAt(selectionX))
                                            change.consume()
                                        }
                                        break
                                    }
                                    val curWidth = size.width.toFloat()
                                    val chipW = ((curWidth - contentInset * 2f) / items.size)
                                        .coerceAtLeast(0f) + overhang * 2f
                                    val maxLeft = (curWidth - chipW).coerceAtLeast(0f)
                                    val x = logicalX(change.position.x)
                                    val pointerDelta = change.position.x - change.previousPosition.x
                                    val delta = if (layoutDirection == LayoutDirection.Rtl) -pointerDelta else pointerDelta
                                    selectionX += delta
                                    if (grabOffset.isNaN()) {
                                        if (abs(selectionX - downX) < viewConfiguration.touchSlop) continue
                                        grabOffset = downX - pressedLeft
                                    }
                                    val chipLeft = (x - grabOffset).coerceIn(0f, maxLeft)
                                    val next = indexAt(selectionX)
                                    val movingRight = delta >= 0f
                                    val lead = GlassMotion.springOf<Float>(0.78f, 0.14f)
                                    val trail = GlassMotion.springOf<Float>(0.68f, 0.28f)
                                    animateEdges(
                                        newLeft = chipLeft,
                                        newRight = chipLeft + chipW,
                                        leftSpring = if (movingRight) trail else lead,
                                        rightSpring = if (movingRight) lead else trail,
                                    )
                                    if (next != current) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        current = next
                                        pressedIndex.intValue = next
                                    }
                                    change.consume()
                                }
                            } finally {
                                pressedIndex.intValue = -1
                                isDragging.value = false
                                settleGeneration++
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 第 1 层：底栏玻璃容器（仅模糊背景）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .glassPanel(
                    backdrop = backdrop,
                    shape = barShape,
                    style = style,
                    alpha = alpha,
                    material = material,
                    stroke = stroke,
                    shadow = shadow,
                    shading = false,
                    fallback = if (!isRuntimeShaderSupported()) {
                        Modifier.clip(barShape).background(MiuixTheme.colorScheme.surfaceContainer)
                    } else {
                        null
                    },
                ),
        )

        val basePillHeight = with(density) { (barHeightPx.intValue.toDp() - indicatorPadV * 2).coerceAtLeast(0.dp) }
        val indicatorWidthPx = (right.value - left.value).coerceAtLeast(0f)

        // 第 2 层：静止态淡色胶囊 + 图标文字，录制进 barBackdrop 供透镜折射
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height)
                .layerBackdrop(barBackdrop),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (indicatorWidthPx > 0f && lensProgress < 0.99f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(left.value.roundToInt(), 0) }
                        .width(with(density) { indicatorWidthPx.toDp() })
                        .height(basePillHeight)
                        .graphicsLayer { this.alpha = (1f - lensProgress).coerceIn(0f, 1f) }
                        .clip(CircleShape)
                        .drawBehind { drawRect(indicatorColor) },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(horizontal = GlassNavigationBarDefaults.ContentPaddingHorizontal),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { position, item ->
                    key(item) {
                        LiquidLensNavItem(
                            item = item,
                            position = position,
                            selected = position == index,
                            selectedColor = selectedColor,
                            unselectedColor = unselectedColor,
                            labelSize = labelSize,
                            height = height,
                            interactionEnabled = interactionEnabled,
                            onSelect = onSelectState,
                        )
                    }
                }
            }
        }

        // 第 3 层：长按/拖动时浮起的 iOS 26 透明液态玻璃透镜胶囊
        LiquidLensCapsule(
            leftPx = left.value,
            widthPx = indicatorWidthPx,
            baseHeight = basePillHeight,
            progress = lensProgress,
            isDark = isDark,
            baseStyle = style,
            lensShape = lensShape,
            lensBackdrop = lensBackdrop,
            fallbackColor = indicatorPressedColor,
            lensScale = lensScale,
            lensIor = lensIor,
        )
    }
}
