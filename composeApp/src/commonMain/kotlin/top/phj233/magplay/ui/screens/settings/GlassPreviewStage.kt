package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.ui.components.nav.LiquidLensNavigationBar
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassStyle
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.glass_preview_download_desc
import top.phj233.magplay.generated.resources.glass_preview_play_desc
import top.phj233.magplay.generated.resources.nav_downloads
import top.phj233.magplay.generated.resources.nav_history
import top.phj233.magplay.generated.resources.nav_parse
import top.phj233.magplay.generated.resources.nav_settings

/**
 * Glass 外观实时折射预览舞台（高对比色块背景 + 玻璃按钮 + 悬浮导航栏透镜预览）。
 */
@Composable
internal fun GlassPreviewStage(
    isDark: Boolean,
    accent: Color,
    glassConfig: GlassConfig,
    previewStyle: GlassStyle,
    previewMaterial: GlassMaterial,
    previewStroke: EdgeStroke?,
) {
    val haptic = LocalHapticFeedback.current
    val previewBackdrop = rememberLayerBackdrop()
    var previewTab by remember { mutableIntStateOf(0) }
    val previewNavItems = listOf(
        GlassNavigationItem(MiuixIcons.Symbol.Search.toImageVector(), stringResource(Res.string.nav_parse)),
        GlassNavigationItem(MiuixIcons.Symbol.Recent.toImageVector(), stringResource(Res.string.nav_history)),
        GlassNavigationItem(MiuixIcons.Symbol.Download.toImageVector(), stringResource(Res.string.nav_downloads)),
        GlassNavigationItem(MiuixIcons.Symbol.Settings.toImageVector(), stringResource(Res.string.nav_settings)),
    )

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
                        colors = listOf(Color(0xFF0A6CFF), Color(0xFF1FC8A8), Color(0xFF7B5EFF)),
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
                    contentDescription = stringResource(Res.string.glass_preview_play_desc),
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
                    contentDescription = stringResource(Res.string.glass_preview_download_desc),
                    tint = accent,
                )
            }
        }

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
