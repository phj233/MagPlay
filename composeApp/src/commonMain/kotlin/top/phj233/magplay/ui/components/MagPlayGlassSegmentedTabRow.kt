package top.phj233.magplay.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow

/**
 * 统一绑定全局 GlassConfig 材质参数的分段标签栏，内置切换震动反馈。
 */
@Composable
fun MagPlayGlassSegmentedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    isDark: Boolean,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    GlassSegmentedTabRow(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = { idx ->
            if (idx != selectedIndex) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            onSelect(idx)
        },
        backdrop = backdrop,
        style = GlassConfigPresets.resolveStyle(isDark),
        material = GlassConfigPresets.resolveMaterial(glassConfig, isDark),
        stroke = GlassConfigPresets.resolveStroke(glassConfig, isDark),
        surfaceAlpha = glassConfig.surfaceAlpha,
        modifier = modifier,
    )
}
