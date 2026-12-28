package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * IP 过滤列表订阅配置（对接 libtorrent 原生 blocklist_url / allowlist_url）。
 */
@Composable
internal fun EngineIpFilterSection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    accent: Color,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val blockState = rememberTextFieldState(initialText = config.blocklistUrl)
    val allowState = rememberTextFieldState(initialText = config.allowlistUrl)
    LaunchedEffect(config.blocklistUrl) {
        if (blockState.text.toString() != config.blocklistUrl) {
            blockState.setTextAndPlaceCursorAtEnd(config.blocklistUrl)
        }
    }
    LaunchedEffect(config.allowlistUrl) {
        if (allowState.text.toString() != config.allowlistUrl) {
            allowState.setTextAndPlaceCursorAtEnd(config.allowlistUrl)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = "IP 过滤列表",
            trailing = { GlassBadge(text = "空队列热重载", tint = accent) },
        )
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TranslucentGlassInput(
                    state = blockState,
                    label = "黑名单 URL (blocklist，留空关闭)",
                    isDark = isDark,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                TranslucentGlassInput(
                    state = allowState,
                    label = "白名单 URL (allowlist，可选)",
                    isDark = isDark,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Text(
                    text = "支持 P2P / CIDR / .gz 列表（http/https）；地址不可达时启动自动跳过，避免阻塞引擎。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                SecondaryGlassButton(
                    text = "保存并应用过滤列表",
                    isDark = isDark,
                    onClick = {
                        val block = blockState.text.toString().trim()
                        val allow = allowState.text.toString().trim()
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onUpdate(false) { it.copy(blocklistUrl = block, allowlistUrl = allow) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
