package top.phj233.magplay.ui.components.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassRefract
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

/**
 * 长按/拖动时浮起的 iOS 26 风格透明液态玻璃透镜胶囊，使用 `shading = true` 真实折射底栏与页面内容。
 */
@Composable
internal fun LiquidLensCapsule(
    leftPx: Float,
    widthPx: Float,
    baseHeight: Dp,
    progress: Float,
    isDark: Boolean,
    baseStyle: GlassStyle,
    lensShape: GlassShape,
    lensBackdrop: Backdrop,
    fallbackColor: Color,
    lensScale: Float = 1.18f,
    lensIor: Float = 1.48f,
) {
    if (progress <= 0.005f || widthPx <= 0f) return
    val density = LocalDensity.current
    val safeIor = lensIor.coerceIn(1.10f, 1.75f)
    val lensStyle = remember(baseStyle, safeIor) {
        baseStyle.copy(
            refract = GlassRefract(ior = safeIor),
            edge = baseStyle.edge.copy(width = 36f, pow = 2.6f, thickness = 52f),
            reflect = baseStyle.reflect.copy(lighten = 2.2f, strength = 0.72f),
        )
    }
    val lensMaterial = remember(isDark) {
        GlassMaterial(
            blurRadius = 0.5.dp,
            first = GlassColorLayer(
                color = if (isDark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.10f),
                mode = GlassColorBlendMode.SrcOver,
            ),
        )
    }
    val lensStroke = remember(isDark) {
        if (isDark) GlassEdgeStrokes.MiddleDark else GlassEdgeStrokes.MiddleLight
    }
    val p = progress.coerceIn(0f, 1.15f)
    val verticalBoost = (lensScale.coerceIn(1.04f, 1.32f) - 1f)
    val horizontalBoost = verticalBoost * 0.5f
    val transitionFillAlpha = (0.16f * (1f - p.coerceIn(0f, 1f))).coerceAtLeast(0f)

    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), 0) }
            .width(with(density) { widthPx.toDp() })
            .height(baseHeight)
            .graphicsLayer {
                scaleX = 1f + horizontalBoost * p
                scaleY = 1f + verticalBoost * p
                this.alpha = p.coerceIn(0f, 1f)
            }
            .glassPanel(
                backdrop = if (isRuntimeShaderSupported()) lensBackdrop else null,
                shape = lensShape,
                style = lensStyle,
                alpha = 1f,
                material = lensMaterial,
                stroke = lensStroke,
                shadow = GlassShadows.Float,
                shading = true,
                fallback = Modifier
                    .clip(CircleShape)
                    .background(fallbackColor.copy(alpha = fallbackColor.alpha * 0.85f)),
            )
            .drawBehind {
                if (transitionFillAlpha > 0f) {
                    drawRect(fallbackColor.copy(alpha = transitionFillAlpha))
                }
            },
    )
}
