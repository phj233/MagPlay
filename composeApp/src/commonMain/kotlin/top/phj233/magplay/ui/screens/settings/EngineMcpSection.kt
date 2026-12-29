package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.engine_mcp_badge_loopback
import top.phj233.magplay.generated.resources.engine_mcp_copied_adb
import top.phj233.magplay.generated.resources.engine_mcp_copied_url
import top.phj233.magplay.generated.resources.engine_mcp_copy_adb
import top.phj233.magplay.generated.resources.engine_mcp_copy_url
import top.phj233.magplay.generated.resources.engine_mcp_enable_summary
import top.phj233.magplay.generated.resources.engine_mcp_enable_title
import top.phj233.magplay.generated.resources.engine_mcp_loopback_note
import top.phj233.magplay.generated.resources.engine_mcp_section
import top.phj233.magplay.generated.resources.engine_mcp_standby_hint

/**
 * 内置 MCP（Model Context Protocol）调试服务配置与地址复制区块。
 * 仅绑定本机回环 127.0.0.1，供外部 Agent（adb forward）或手机本机 Agent 低开销读取状态。
 */
@Composable
internal fun EngineMcpSection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    streamBaseUrl: String?,
    accent: Color,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
    onNotify: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val writeClipboard = rememberClipboardWriter()
    val port = streamBaseUrl?.substringAfterLast(':')?.toIntOrNull()
    val mcpUrl = port?.let { "http://127.0.0.1:$it/mcp" }
    val adbCmd = port?.let { "adb forward tcp:18080 tcp:$it" }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.engine_mcp_section),
            trailing = { GlassBadge(text = stringResource(Res.string.engine_mcp_badge_loopback), tint = accent) },
        )
        GlassGroup(isDark = isDark) {
            SwitchPreference(
                title = stringResource(Res.string.engine_mcp_enable_title),
                summary = stringResource(Res.string.engine_mcp_enable_summary, MCP_TOOL_COUNT),
                checked = config.enableMcpServer,
                onCheckedChange = { checked ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    onUpdate(false) { it.copy(enableMcpServer = checked) }
                },
            )
            GlassInsetDivider(isDark)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = mcpUrl ?: stringResource(Res.string.engine_mcp_standby_hint),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = adbCmd ?: stringResource(Res.string.engine_mcp_loopback_note),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (mcpUrl != null && adbCmd != null) {
                    val copiedUrlMsg = stringResource(Res.string.engine_mcp_copied_url, mcpUrl)
                    val copiedAdbMsg = stringResource(Res.string.engine_mcp_copied_adb)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SecondaryGlassButton(
                            text = stringResource(Res.string.engine_mcp_copy_url),
                            isDark = isDark,
                            onClick = {
                                writeClipboard(mcpUrl)
                                onNotify(copiedUrlMsg)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryGlassButton(
                            text = stringResource(Res.string.engine_mcp_copy_adb),
                            isDark = isDark,
                            onClick = {
                                writeClipboard(adbCmd)
                                onNotify(copiedAdbMsg)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

private const val MCP_TOOL_COUNT = 25
