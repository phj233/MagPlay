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
            title = "内置 MCP 调试服务",
            trailing = { GlassBadge(text = "仅本机回环", tint = accent) },
        )
        GlassGroup(isDark = isDark) {
            SwitchPreference(
                title = "启用 MCP 服务 (/mcp)",
                summary = "提供 21 个引擎/节点/分片/播放器 JSON-RPC 工具，供 Agent 免截图调试",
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
                        text = mcpUrl ?: "引擎未启动（解析或播放后自动分配端口）",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onBackground,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = adbCmd ?: "仅监听 127.0.0.1 并拦截浏览器跨域 Origin",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (mcpUrl != null && adbCmd != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SecondaryGlassButton(
                            text = "复制 MCP 地址",
                            isDark = isDark,
                            onClick = {
                                writeClipboard(mcpUrl)
                                onNotify("已复制 $mcpUrl")
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryGlassButton(
                            text = "复制 adb 命令",
                            isDark = isDark,
                            onClick = {
                                writeClipboard(adbCmd)
                                onNotify("已复制端口转发命令")
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
