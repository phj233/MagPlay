package top.phj233.magplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.LocalGlassConfig
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow

private val TabBadgeRed = Color(0xFFFF3B30)

/**
 * 统一绑定全局 GlassConfig 材质参数的分段标签栏，内置切换震动反馈与可选右上角红色数字角标。
 */
@Composable
fun MagPlayGlassSegmentedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    isDark: Boolean,
    backdrop: Backdrop,
    badges: List<Int?> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val glassConfig = LocalGlassConfig.current
    Box(modifier = modifier) {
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
            modifier = Modifier.fillMaxWidth(),
        )
        if (badges.any { it != null && it > 0 }) {
            // 与等宽分段对齐，零占位悬浮在各 Tab 右上角避免挤占标题导致截断
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 4.dp),
            ) {
                tabs.indices.forEach { idx ->
                    val count = badges.getOrNull(idx)
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        if (count != null && count > 0) {
                            val label = if (count > 99) "99+" else count.toString()
                            Box(
                                modifier = Modifier
                                    .offset(x = (-2).dp, y = (-5).dp)
                                    .background(TabBadgeRed, CircleShape)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
