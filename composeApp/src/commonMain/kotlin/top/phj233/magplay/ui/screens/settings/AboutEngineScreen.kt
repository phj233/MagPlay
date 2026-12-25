package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 二级页面：引擎状态与应用信息（只展示真实运行时状态）。
 */
@Composable
fun AboutEngineScreen(
    isDark: Boolean,
    streamBaseUrl: String?,
    downloadDirectory: String,
    contentPadding: PaddingValues,
) {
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
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MagPlay",
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Kotlin Multiplatform · Compose Multiplatform · Miuix Glass",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        item { GlassSectionHeader(title = "磁力引擎运行状态") }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassKeyValueRow("内核", "librqbit 9.1.0 (Rust)")
                    GlassKeyValueRow("TLS 实现", "rust-tls (无 OpenSSL 依赖)")
                    GlassKeyValueRow(
                        label = "本地 HTTP 服务",
                        value = streamBaseUrl ?: "待机（首次解析时按需启动）",
                        valueColor = if (streamBaseUrl != null) {
                            MagPlayPalette.success(isDark)
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                    GlassKeyValueRow("流媒体协议", "HTTP Range (206 Partial Content)")
                    GlassKeyValueRow("DHT 持久化", "已关闭（适配移动沙箱）")
                }
            }
        }

        item { GlassSectionHeader(title = "默认下载目录") }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Text(
                    text = downloadDirectory,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
