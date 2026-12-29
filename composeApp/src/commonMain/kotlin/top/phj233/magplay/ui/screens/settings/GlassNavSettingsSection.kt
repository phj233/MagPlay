package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.ui.components.GlassFloatSliderRow
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassSectionHeader
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.glass_nav_bottom_margin
import top.phj233.magplay.generated.resources.glass_nav_height
import top.phj233.magplay.generated.resources.glass_nav_horizontal_margin
import top.phj233.magplay.generated.resources.glass_nav_lens_ior
import top.phj233.magplay.generated.resources.glass_nav_lens_scale
import top.phj233.magplay.generated.resources.glass_nav_section

/**
 * 底部悬浮液态玻璃导航栏尺寸与透镜折射参数调节分组。
 */
@Composable
internal fun GlassNavSettingsSection(
    isDark: Boolean,
    glassConfig: GlassConfig,
    accent: Color,
    onUpdate: ((GlassConfig) -> GlassConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.glass_nav_section))
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            GlassFloatSliderRow(
                title = stringResource(Res.string.glass_nav_height),
                valueText = "${glassConfig.navHeightDp.roundToInt()} dp",
                value = glassConfig.navHeightDp,
                valueRange = 48f..72f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navHeightDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassFloatSliderRow(
                title = stringResource(Res.string.glass_nav_horizontal_margin),
                valueText = "${glassConfig.navHorizontalMarginDp.roundToInt()} dp",
                value = glassConfig.navHorizontalMarginDp,
                valueRange = 8f..36f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navHorizontalMarginDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassFloatSliderRow(
                title = stringResource(Res.string.glass_nav_bottom_margin),
                valueText = "${glassConfig.navBottomMarginDp.roundToInt()} dp",
                value = glassConfig.navBottomMarginDp,
                valueRange = 0f..28f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navBottomMarginDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassFloatSliderRow(
                title = stringResource(Res.string.glass_nav_lens_scale),
                valueText = "${((glassConfig.navLensScale * 100).roundToInt() / 100.0)}x",
                value = glassConfig.navLensScale,
                valueRange = 1.04f..1.32f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navLensScale = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlassFloatSliderRow(
                title = stringResource(Res.string.glass_nav_lens_ior),
                valueText = "${((glassConfig.navLensIor * 100).roundToInt() / 100.0)}",
                value = glassConfig.navLensIor,
                valueRange = 1.10f..1.75f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navLensIor = v) } },
            )
        }
    }
}
