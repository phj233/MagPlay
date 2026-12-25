package top.phj233.magplay.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.model.ThemeMode
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.material.GlassStyles
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

val LocalGlassConfig = compositionLocalOf { GlassConfig() }

object GlassConfigPresets {
    val presetNames = listOf("纯透水晶", "超薄透明", "弹层玻璃", "对话框磨砂", "顶栏遮罩")
    val strokeNames = listOf("无", "细", "中", "粗")

    /**
     * 基于官方 GlassMaterials 预设叠加用户自定义的模糊半径与着色层透明度，不重复造材质轮子。
     * 当 tintAlpha 为 0 时返回透明零雾层材质，同时供非空 GlassTopAppBar 与可空 GlassNavigationBar 使用。
     */
    fun resolveMaterial(config: GlassConfig, isDark: Boolean): GlassMaterial {
        val factor = config.tintAlpha.coerceIn(0f, 1f)
        val radius = config.blurRadiusDp.coerceIn(0f, 48f).dp
        if (factor <= 0.01f) {
            return GlassMaterial(
                blurRadius = radius,
                first = GlassColorLayer(Color.Transparent, GlassColorBlendMode.SrcOver),
            )
        }

        val base = when (config.presetIndex) {
            0 -> if (isDark) {
                GlassMaterial(
                    blurRadius = radius,
                    first = GlassColorLayer(Color(0x14000000), GlassColorBlendMode.PlusDarker),
                    second = GlassColorLayer(Color(0x38FFFFFF), GlassColorBlendMode.SoftLight),
                )
            } else {
                GlassMaterial(
                    blurRadius = radius,
                    first = GlassColorLayer(Color(0x04000000), GlassColorBlendMode.PlusDarker),
                    second = GlassColorLayer(Color(0x28FFFFFF), GlassColorBlendMode.SoftLight),
                )
            }
            1 -> GlassMaterials.puredThinGlass(isDark)
            2 -> GlassMaterials.popupViewGlass(isDark)
            3 -> GlassMaterials.dialogGlass(isDark)
            else -> GlassMaterials.actionBarMask(isDark)
        }
        return base.copy(
            blurRadius = radius,
            first = base.first.copy(
                color = base.first.color.copy(alpha = (base.first.color.alpha * factor).coerceIn(0f, 1f)),
            ),
            second = base.second?.copy(
                color = base.second!!.color.copy(alpha = (base.second!!.color.alpha * factor).coerceIn(0f, 1f)),
            ),
            third = base.third?.copy(
                color = base.third!!.color.copy(alpha = (base.third!!.color.alpha * factor).coerceIn(0f, 1f)),
            ),
        )
    }

    /** 清澈薄透光学风格，对标 KernelSU / iOS 26 悬浮胶囊底栏。 */
    fun resolveStyle(isDark: Boolean): GlassStyle = GlassStyles.forTheme(
        isDark = isDark,
        light = GlassStyles.CommonMediumThinLow,
        dark = GlassStyles.BionicMediumThin,
    )

    fun resolveIndicatorColor(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.055f)

    fun resolveIndicatorPressedColor(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.13f)

    fun resolveStroke(config: GlassConfig, isDark: Boolean): EdgeStroke? = when (config.strokeIndex) {
        1 -> if (isDark) GlassEdgeStrokes.SmallDark else GlassEdgeStrokes.SmallLight
        2 -> if (isDark) GlassEdgeStrokes.MiddleDark else GlassEdgeStrokes.MiddleLight
        3 -> if (isDark) GlassEdgeStrokes.BigDark else GlassEdgeStrokes.BigLight
        else -> null
    }
}

/**
 * MagPlay 语义色板，保持克制的单品牌主色与高对比度中性色。
 */
object MagPlayPalette {
    val LightAccent = Color(0xFF0A6CFF)
    val DarkAccent = Color(0xFF4C9AFF)
    val LightGroupFill = Color(0xB8FFFFFF)
    val DarkGroupFill = Color(0x361C2434)
    val LightInputFill = Color(0x140F1E3A)
    val DarkInputFill = Color(0x28FFFFFF)
    val LightDivider = Color(0x180F1E3A)
    val DarkDivider = Color(0x1EFFFFFF)
    val SuccessLight = Color(0xFF0F8A5F)
    val SuccessDark = Color(0xFF43D09A)
    val WarningLight = Color(0xFFB86E00)
    val WarningDark = Color(0xFFFFB84D)

    fun accent(isDark: Boolean): Color = if (isDark) DarkAccent else LightAccent
    fun groupFill(isDark: Boolean): Color = if (isDark) DarkGroupFill else LightGroupFill
    fun inputFill(isDark: Boolean): Color = if (isDark) DarkInputFill else LightInputFill
    fun divider(isDark: Boolean): Color = if (isDark) DarkDivider else LightDivider
    fun success(isDark: Boolean): Color = if (isDark) SuccessDark else SuccessLight
    fun warning(isDark: Boolean): Color = if (isDark) WarningDark else WarningLight
}

@Composable
fun LiquidGlassTheme(
    themeMode: ThemeMode,
    glassConfig: GlassConfig,
    content: @Composable (isDark: Boolean) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val mode = when (themeMode) {
        ThemeMode.SYSTEM -> ColorSchemeMode.System
        ThemeMode.LIGHT -> ColorSchemeMode.Light
        ThemeMode.DARK -> ColorSchemeMode.Dark
    }
    val controller = remember(mode) { ThemeController(colorSchemeMode = mode) }
    CompositionLocalProvider(LocalGlassConfig provides glassConfig) {
        MiuixTheme(controller = controller) {
            content(isDark)
        }
    }
}

/**
 * 将环境光背景与全部可滚动页面内容统一纳入 layerBackdrop，
 * 确保悬浮顶栏、底栏与按钮真正采样并穿透折射下方内容。
 */
@Composable
fun LiquidBackdropScene(
    backdrop: LayerBackdrop,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(backdrop),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topBase = if (isDark) Color(0xFF060A14) else Color(0xFFE6EEFC)
            val bottomBase = if (isDark) Color(0xFF0E1426) else Color(0xFFF3EEFA)
            drawRect(brush = Brush.verticalGradient(listOf(topBase, bottomBase)))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0x881B5DE8) else Color(0x9970AEFF),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.10f),
                    radius = size.maxDimension * 0.46f,
                ),
                radius = size.maxDimension * 0.46f,
                center = Offset(size.width * 0.14f, size.height * 0.10f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0x6E16A08A) else Color(0x8862DACA),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.56f),
                    radius = size.maxDimension * 0.44f,
                ),
                radius = size.maxDimension * 0.44f,
                center = Offset(size.width * 0.88f, size.height * 0.56f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0x665E4AE3) else Color(0x7AB8A0FF),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.88f),
                    radius = size.maxDimension * 0.42f,
                ),
                radius = size.maxDimension * 0.42f,
                center = Offset(size.width * 0.25f, size.height * 0.88f),
            )
        }
        content()
    }
}
