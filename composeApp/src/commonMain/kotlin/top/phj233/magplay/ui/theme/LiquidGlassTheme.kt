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
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

/**
 * 统一的 iOS Liquid Glass 主题包装，并向上层提供用于实时折射模糊的背景 Backdrop。
 */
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
 * 绘制柔和流动感的多层环境光背景并通过 layerBackdrop 捕获，供 miuix-glass 组件折射透出。
 */
@Composable
fun LiquidAmbientBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(backdrop: Backdrop) -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseTop = if (isDark) Color(0xFF0A1020) else Color(0xFFEEF4FF)
                val baseBottom = if (isDark) Color(0xFF111827) else Color(0xFFF6F1FF)
                drawRect(
                    brush = Brush.verticalGradient(listOf(baseTop, baseBottom)),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0x552D6CDF) else Color(0x667CB9FF),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.maxDimension * 0.55f,
                    ),
                    radius = size.maxDimension * 0.55f,
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0x4436C5B0) else Color(0x558DE8D7),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.34f),
                        radius = size.maxDimension * 0.48f,
                    ),
                    radius = size.maxDimension * 0.48f,
                    center = Offset(size.width * 0.88f, size.height * 0.34f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isDark) Color(0x447C5CFF) else Color(0x44C8B6FF),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.45f, size.height * 0.88f),
                        radius = size.maxDimension * 0.52f,
                    ),
                    radius = size.maxDimension * 0.52f,
                    center = Offset(size.width * 0.45f, size.height * 0.88f),
                )
            }
        }
        content(backdrop)
    }
}
