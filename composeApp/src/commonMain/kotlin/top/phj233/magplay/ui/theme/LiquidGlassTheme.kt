package top.phj233.magplay.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import top.phj233.magplay.model.ThemeMode
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * MagPlay 统一的 Liquid Glass 语义色板，克制使用单一品牌主色与高对比度中性色。
 */
object MagPlayPalette {
    val LightAccent = Color(0xFF0A6CFF)
    val DarkAccent = Color(0xFF4C9AFF)
    val LightGroupFill = Color(0xCCFFFFFF)
    val DarkGroupFill = Color(0x3D1C2434)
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
    MiuixTheme(controller = controller) {
        content(isDark)
    }
}

/**
 * 关键架构：将环境光背景与全部可滚动页面内容统一放进 layerBackdrop(backdrop)，
 * 确保浮在最上层的 GlassTopAppBar 与 GlassNavigationBar 能实时折射并穿透下方的卡片、文字与色彩。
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
            val topBase = if (isDark) Color(0xFF070B14) else Color(0xFFE7EFFC)
            val bottomBase = if (isDark) Color(0xFF0D1322) else Color(0xFFF3EEFA)
            drawRect(brush = Brush.verticalGradient(listOf(topBase, bottomBase)))

            // 适度对比度的环境色斑，使玻璃边缘折射与穿透层次清晰可见
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDark) Color(0x701B5DE8) else Color(0x887AB4FF),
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
                        if (isDark) Color(0x5A16A08A) else Color(0x756ADDCB),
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
                        if (isDark) Color(0x555E4AE3) else Color(0x66BFA9FF),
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
