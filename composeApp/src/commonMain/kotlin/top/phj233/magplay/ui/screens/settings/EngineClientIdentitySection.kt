package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.engine_client_custom
import top.phj233.magplay.generated.resources.engine_client_default
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.phj233.magplay.generated.resources.common_apply
import top.phj233.magplay.generated.resources.engine_client_identity_custom_label
import top.phj233.magplay.generated.resources.engine_client_identity_dropdown_title
import top.phj233.magplay.generated.resources.engine_client_identity_section

/**
 * 客户端身份预设与自定义名称设置（用于改善部分 Tracker/Peer 的客户端白名单兼容性）。
 */
@Composable
internal fun EngineClientIdentitySection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    accent: Color,
    pageBackdrop: Backdrop,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val nameState = rememberTextFieldState(initialText = config.customClientName)
    LaunchedEffect(config.customClientName) {
        if (nameState.text.toString() != config.customClientName) {
            nameState.setTextAndPlaceCursorAtEnd(config.customClientName)
        }
    }
    val clientItems = listOf(
        stringResource(Res.string.engine_client_default),
        "qBittorrent/5.0.4",
        "Transmission/4.0.6",
        "BitComet/2.09",
        "Deluge/2.1.1",
        stringResource(Res.string.engine_client_custom),
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.engine_client_identity_section),
            trailing = {
                val label = config.resolveClientIdentity().first ?: "MagPlay 0.7.0"
                GlassBadge(text = label, tint = accent)
            },
        )
        GlassGroup(isDark = isDark) {
            GlassDropdownPreference(
                title = stringResource(Res.string.engine_client_identity_dropdown_title),
                items = clientItems,
                selectedIndex = config.clientPresetIndex.coerceIn(0, clientItems.lastIndex),
                backdrop = pageBackdrop,
                onSelectedIndexChange = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onUpdate(false) { it.copy(clientPresetIndex = idx) }
                },
            )
            if (config.clientPresetIndex == 5) {
                GlassInsetDivider(isDark)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TranslucentGlassInput(
                        state = nameState,
                        label = stringResource(Res.string.engine_client_identity_custom_label),
                        isDark = isDark,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryGlassButton(
                        text = stringResource(Res.string.common_apply),
                        isDark = isDark,
                        onClick = {
                            val trimmed = nameState.text.toString().trim()
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            onUpdate(false) { it.copy(customClientName = trimmed) }
                        },
                    )
                }
            }
        }
    }
}
