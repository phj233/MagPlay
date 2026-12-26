package top.phj233.magplay.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton

/**
 * 统一绑定全局 GlassConfig 材质参数的玻璃图标按钮，确保全 App 按钮与顶栏/底栏视觉一致。
 */
@Composable
fun MagPlayGlassIconButton(
    isDark: Boolean,
    backdrop: Backdrop?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    hapticType: HapticFeedbackType = HapticFeedbackType.VirtualKey,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    GlassIconButton(
        onClick = {
            haptic.performHapticFeedback(hapticType)
            onClick()
        },
        backdrop = backdrop,
        style = GlassConfigPresets.resolveStyle(isDark),
        material = GlassConfigPresets.resolveMaterial(glassConfig, isDark),
        stroke = GlassConfigPresets.resolveStroke(glassConfig, isDark),
        surfaceAlpha = glassConfig.surfaceAlpha,
        size = size,
        modifier = modifier,
        content = content,
    )
}
