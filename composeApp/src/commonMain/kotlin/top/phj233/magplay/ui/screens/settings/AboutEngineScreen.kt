package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val REPO_URL = "https://github.com/phj233/MagPlay"
private const val ISSUES_URL = "https://github.com/phj233/MagPlay/issues"
private const val LICENSE_URL = "https://github.com/phj233/MagPlay/blob/main/LICENSE"

private data class OpenSourceLibrary(
    val name: String,
    val description: String,
    val url: String,
)

private val openSourceLibraries = listOf(
    OpenSourceLibrary(
        name = "libtorrent 2.1.3",
        description = "C++17 BitTorrent 引擎（配合 cpp-httplib 本地 HTTP Range 流媒体）",
        url = "https://github.com/arvidn/libtorrent",
    ),
    OpenSourceLibrary(
        name = "Miuix 0.9.5-rc06",
        description = "Compose Multiplatform Liquid Glass 组件库",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    OpenSourceLibrary(
        name = "Compose Multiplatform 1.13.0",
        description = "跨平台声明式 UI 框架（Kotlin 2.5.0）",
        url = "https://github.com/JetBrains/compose-multiplatform",
    ),
    OpenSourceLibrary(
        name = "Ktor 3.6.3 / Koin 4.2.2",
        description = "跨平台 HTTP 客户端与轻量依赖注入",
        url = "https://github.com/ktorio/ktor",
    ),
    OpenSourceLibrary(
        name = "AndroidX Media3 1.11.2",
        description = "Android 端 ExoPlayer 视频播放内核",
        url = "https://github.com/androidx/media",
    ),
)

/**
 * 二级页面：应用信息、作者与仓库、引擎运行状态及核心开源依赖列表。
 */
@Composable
fun AboutEngineScreen(
    isDark: Boolean,
    streamBaseUrl: String?,
    downloadDirectory: String,
    contentPadding: PaddingValues,
) {
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    val openLink: (String) -> Unit = { url ->
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
            // 系统无可用浏览器或 URI 处理器时静默忽略，避免崩溃
        }
    }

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
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MagPlay v0.4.0",
                        style = MiuixTheme.textStyles.title2.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "跨平台磁力解析与边下边播客户端（Android / Desktop / iOS）",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        item { GlassSectionHeader(title = "作者与项目") }

        item {
            GlassGroup(isDark = isDark) {
                ArrowPreference(
                    title = "GitHub 仓库",
                    summary = "phj233/MagPlay",
                    onClick = { openLink(REPO_URL) },
                )
                GlassInsetDivider(isDark)
                ArrowPreference(
                    title = "作者",
                    summary = "phj233",
                    onClick = { openLink("https://github.com/phj233") },
                )
                GlassInsetDivider(isDark)
                ArrowPreference(
                    title = "问题反馈",
                    summary = "提交 Bug 或功能建议 (Issues)",
                    onClick = { openLink(ISSUES_URL) },
                )
                GlassInsetDivider(isDark)
                ArrowPreference(
                    title = "开源协议",
                    summary = "MITNC-1.1（MIT + No Capture）",
                    onClick = { openLink(LICENSE_URL) },
                )
            }
        }

        item { GlassSectionHeader(title = "磁力引擎运行状态") }

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassKeyValueRow("内核", "libtorrent-rasterbar 2.1.3 (C++17)")
                    GlassKeyValueRow("TLS / 加密", "OpenSSL 3.5.10（MSE/PE · WebTorrent）")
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
                    GlassKeyValueRow("DHT 持久化", "已启用（.magplay_session/lt_dht.state）")
                }
            }
        }

        item { GlassSectionHeader(title = "开源依赖与致谢") }

        item {
            GlassGroup(isDark = isDark) {
                openSourceLibraries.forEachIndexed { idx, lib ->
                    ArrowPreference(
                        title = lib.name,
                        summary = lib.description,
                        onClick = { openLink(lib.url) },
                    )
                    if (idx < openSourceLibraries.lastIndex) {
                        GlassInsetDivider(isDark)
                    }
                }
            }
        }

        item { GlassSectionHeader(title = "当前下载目录") }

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
