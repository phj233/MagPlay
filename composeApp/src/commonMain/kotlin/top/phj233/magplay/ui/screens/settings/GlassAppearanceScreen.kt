package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.ui.components.GlassFloatSliderRow
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.GlassConfigPresets
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Glasses
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.glass_blur_radius
import top.phj233.magplay.generated.resources.glass_edge_stroke
import top.phj233.magplay.generated.resources.glass_material_section
import top.phj233.magplay.generated.resources.glass_preset_title
import top.phj233.magplay.generated.resources.glass_preview_section
import top.phj233.magplay.generated.resources.glass_reset_button
import top.phj233.magplay.generated.resources.glass_surface_alpha
import top.phj233.magplay.generated.resources.glass_tint_alpha

/**
 * Glass 外观定制页面：实时预览舞台拆分为 GlassPreviewStage，底栏参数拆分为 GlassNavSettingsSection。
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
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val previewStyle = GlassConfigPresets.resolveStyle(isDark)
    val previewMaterial = GlassConfigPresets.resolveMaterial(glassConfig, isDark)
    val previewStroke = GlassConfigPresets.resolveStroke(glassConfig, isDark)
    val presetNames = GlassConfigPresets.presetNames()
    val strokeNames = GlassConfigPresets.strokeNames()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { GlassSectionHeader(title = stringResource(Res.string.glass_preview_section)) }

        item {
            GlassPreviewStage(
                isDark = isDark,
                accent = accent,
                glassConfig = glassConfig,
                previewStyle = previewStyle,
                previewMaterial = previewMaterial,
                previewStroke = previewStroke,
            )
        }

        item { GlassSectionHeader(title = stringResource(Res.string.glass_material_section)) }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                GlassDropdownPreference(
                    title = stringResource(Res.string.glass_preset_title),
                    items = presetNames,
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
                    GlassFloatSliderRow(
                        title = stringResource(Res.string.glass_blur_radius),
                        valueText = "${glassConfig.blurRadiusDp.roundToInt()} dp",
                        value = glassConfig.blurRadiusDp,
                        valueRange = 0f..48f,
                        accent = accent,
                        leading = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Glasses.toImageVector(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onValueChange = { value -> onUpdate { it.copy(blurRadiusDp = value) } },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassFloatSliderRow(
                        title = stringResource(Res.string.glass_tint_alpha),
                        valueText = "${(glassConfig.tintAlpha * 100).roundToInt()}%",
                        value = glassConfig.tintAlpha,
                        valueRange = 0f..1f,
                        accent = accent,
                        leading = {
                            Icon(
                                imageVector = MiuixIcons.Symbol.DisplayBrightness.toImageVector(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onValueChange = { value -> onUpdate { it.copy(tintAlpha = value) } },
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    GlassFloatSliderRow(
                        title = stringResource(Res.string.glass_surface_alpha),
                        valueText = "${(glassConfig.surfaceAlpha * 100).roundToInt()}%",
                        value = glassConfig.surfaceAlpha,
                        valueRange = 0.35f..1f,
                        accent = accent,
                        onValueChange = { value -> onUpdate { it.copy(surfaceAlpha = value) } },
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        stringResource(Res.string.glass_edge_stroke),
                        style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                    )
                    GlassSegmentedTabRow(
                        tabs = strokeNames,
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
                text = stringResource(Res.string.glass_reset_button),
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
