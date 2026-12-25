package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
        GlassSectionHeader(title = "底部导航栏")
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            NavParamSlider(
                label = "导航栏高度",
                valueText = "${glassConfig.navHeightDp.roundToInt()} dp",
                value = glassConfig.navHeightDp,
                valueRange = 48f..72f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navHeightDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            NavParamSlider(
                label = "左右外边距",
                valueText = "${glassConfig.navHorizontalMarginDp.roundToInt()} dp",
                value = glassConfig.navHorizontalMarginDp,
                valueRange = 8f..36f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navHorizontalMarginDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            NavParamSlider(
                label = "底部外边距",
                valueText = "${glassConfig.navBottomMarginDp.roundToInt()} dp",
                value = glassConfig.navBottomMarginDp,
                valueRange = 0f..28f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navBottomMarginDp = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            NavParamSlider(
                label = "透镜浮起倍率",
                valueText = "${((glassConfig.navLensScale * 100).roundToInt() / 100.0)}x",
                value = glassConfig.navLensScale,
                valueRange = 1.04f..1.32f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navLensScale = v) } },
            )
            Spacer(modifier = Modifier.height(6.dp))
            NavParamSlider(
                label = "透镜折射率 (IOR)",
                valueText = "${((glassConfig.navLensIor * 100).roundToInt() / 100.0)}",
                value = glassConfig.navLensIor,
                valueRange = 1.10f..1.75f,
                accent = accent,
                onValueChange = { v -> onUpdate { it.copy(navLensIor = v) } },
            )
        }
    }
}

@Composable
private fun NavParamSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
            )
            Text(
                text = valueText,
                style = MiuixTheme.textStyles.footnote1,
                color = accent,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
        )
    }
}
