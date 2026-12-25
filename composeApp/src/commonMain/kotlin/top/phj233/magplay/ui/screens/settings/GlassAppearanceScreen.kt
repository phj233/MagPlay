package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.nav.LiquidLensNavigationBar
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Glasses
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 二级页面：自定义 miuix-glass 实时材质参数并提供即时折射预览舞台。
 */
@Composable
fun GlassAppearanceScreen(
    isDark: Boolean,
    glassConfig: GlassConfig,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onUpdate: ((GlassConfig) -> GlassConfig) -> Unit,
    onReset: () -> Unit,
) {
    val previewBackdrop = rememberLayerBackdrop()
    var previewTab by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val previewStyle = GlassConfigPresets.resolveStyle(isDark)
    val previewMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
    val previewStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
    val previewNavItems = remember {
        listOf(
            GlassNavigationItem(MiuixIcons.Symbol.Search.toImageVector(), "解析"),
            GlassNavigationItem(MiuixIcons.Symbol.Recent.toImageVector(), "历史"),
            GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), "下载"),
            GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), "设置"),
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { GlassSectionHeader(title = "实时预览（拖动下方滑块即时生效）") }

        // 高对比度色块背景舞台，便于直观观察透明度、模糊半径与边缘高光描边
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .layerBackdrop(previewBackdrop),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF0A6CFF),
                                    Color(0xFF1FC8A8),
                                    Color(0xFF7B5EFF),
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                        )
                        drawCircle(
                            color = Color(0xFFFFD166).copy(alpha = 0.85f),
                            radius = size.minDimension * 0.28f,
                            center = Offset(size.width * 0.22f, size.height * 0.36f),
                        )
                        drawCircle(
                            color = Color(0xFFFF5E7E).copy(alpha = 0.82f),
                            radius = size.minDimension * 0.32f,
                            center = Offset(size.width * 0.78f, size.height * 0.72f),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "MagPlay Liquid Glass",
                            style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }

                // 预览玻璃按钮
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    GlassIconButton(
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey) },
                        backdrop = previewBackdrop,
                        style = previewStyle,
                        material = previewMaterial,
                        stroke = previewStroke,
                        surfaceAlpha = glassConfig.surfaceAlpha,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                            contentDescription = "播放预览",
                            tint = MiuixTheme.colorScheme.onBackground,
                        )
                    }
                    GlassIconButton(
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey) },
                        backdrop = previewBackdrop,
                        style = previewStyle,
                        material = previewMaterial,
                        stroke = previewStroke,
                        surfaceAlpha = glassConfig.surfaceAlpha,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                            contentDescription = "下载预览",
                            tint = accent,
                        )
                    }
                }

                // 预览悬浮液态玻璃导航栏（长按或拖动可实时体验透明玻璃透镜胶囊）
                LiquidLensNavigationBar(
                    items = previewNavItems,
                    selectedIndex = previewTab,
                    onSelect = { idx ->
                        if (idx != previewTab) {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        previewTab = idx
                    },
                    backdrop = previewBackdrop,
                    isDark = isDark,
                    defaultWindowInsetsPadding = false,
                    style = previewStyle,
                    material = if (glassConfig.tintAlpha <= 0.01f && glassConfig.blurRadiusDp <= 0.5f) {
                        null
                    } else {
                        previewMaterial
                    },
                    stroke = previewStroke,
                    alpha = glassConfig.surfaceAlpha,
                    height = glassConfig.navHeightDp.coerceIn(48f, 72f).dp,
                    lensScale = glassConfig.navLensScale,
                    lensIor = glassConfig.navLensIor,
                    indicatorColor = GlassConfigPresets.resolveIndicatorColor(isDark),
                    indicatorPressedColor = GlassConfigPresets.resolveIndicatorPressedColor(isDark),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp.coerceAtMost(28.dp),
                            end = glassConfig.navHorizontalMarginDp.coerceIn(8f, 36f).dp.coerceAtMost(28.dp),
                            bottom = glassConfig.navBottomMarginDp.coerceIn(0f, 28f).dp,
                        ),
                )
            }
        }

        item { GlassSectionHeader(title = "材质参数") }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                GlassDropdownPreference(
                    title = "材质预设",
                    items = GlassConfigPresets.presetNames,
                    selectedIndex = GlassConfigPresets.normalizePresetIndex(glassConfig.presetIndex),
                    backdrop = pageBackdrop,
                    startAction = {
                        PreferenceIcon(
                            icon = MiuixIcons.Symbol.Layers.toImageVector(),
                            tint = accent,
                        )
                    },
                    onSelectedIndexChange = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onUpdate { GlassConfigPresets.applyPreset(idx, it) }
                    },
                )

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Glasses.toImageVector(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("模糊半径", style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium))
                        }
                        Text(
                            "${glassConfig.blurRadiusDp.roundToInt()} dp",
                            style = MiuixTheme.textStyles.footnote1,
                            color = accent,
                        )
                    }
                    Slider(
                        value = glassConfig.blurRadiusDp,
                        onValueChange = { value -> onUpdate { it.copy(blurRadiusDp = value) } },
                        valueRange = 0f..48f,
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.DisplayBrightness.toImageVector(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("着色层不透明度", style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium))
                        }
                        Text(
                            "${(glassConfig.tintAlpha * 100).roundToInt()}%",
                            style = MiuixTheme.textStyles.footnote1,
                            color = accent,
                        )
                    }
                    Slider(
                        value = glassConfig.tintAlpha,
                        onValueChange = { value -> onUpdate { it.copy(tintAlpha = value) } },
                        valueRange = 0f..1f,
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("表面整体透明度", style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium))
                        Text(
                            "${(glassConfig.surfaceAlpha * 100).roundToInt()}%",
                            style = MiuixTheme.textStyles.footnote1,
                            color = accent,
                        )
                    }
                    Slider(
                        value = glassConfig.surfaceAlpha,
                        onValueChange = { value -> onUpdate { it.copy(surfaceAlpha = value) } },
                        valueRange = 0.35f..1f,
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("边缘高光描边", style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium))
                    GlassSegmentedTabRow(
                        tabs = GlassConfigPresets.strokeNames,
                        selectedIndex = glassConfig.strokeIndex,
                        onSelect = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate { it.copy(strokeIndex = idx) }
                        },
                        backdrop = backdrop,
                        style = previewStyle,
                        material = previewMaterial,
                        stroke = previewStroke,
                        surfaceAlpha = glassConfig.surfaceAlpha,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            GlassNavSettingsSection(
                isDark = isDark,
                glassConfig = glassConfig,
                accent = accent,
                onUpdate = onUpdate,
            )
        }

        item {
            SecondaryGlassButton(
                text = "恢复推荐纯透水晶参数",
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
