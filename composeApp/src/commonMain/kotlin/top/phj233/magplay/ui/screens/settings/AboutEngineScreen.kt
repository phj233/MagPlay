package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.about_engine_url_copied
import top.phj233.magplay.generated.resources.about_footer
import top.phj233.magplay.generated.resources.about_storage_copied
import top.phj233.magplay.generated.resources.about_version_copied

private const val VERSION_LABEL = "v0.7.0"

/**
 * 关于 MagPlay 页面编排壳，具体区块拆分为 AboutHeroSection 与 AboutInfoSections。
 */
@Composable
fun AboutEngineScreen(
    isDark: Boolean,
    streamBaseUrl: String?,
    downloadDirectory: String,
    contentPadding: PaddingValues,
    onNotify: (String) -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val haptic = LocalHapticFeedback.current
    val writeClipboard = rememberClipboardWriter()
    val accent = MagPlayPalette.accent(isDark)

    val openLink: (String) -> Unit = { url ->
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        try {
            uriHandler.openUri(url)
        } catch (_: Exception) {
            // 系统无可用浏览器或 URI 处理器时静默忽略
        }
    }

    val copyText: (String, String) -> Unit = { value, toast ->
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        writeClipboard(value)
        onNotify(toast)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            val versionCopiedMsg = stringResource(Res.string.about_version_copied)
            AboutHeroSection(
                isDark = isDark,
                accent = accent,
                versionLabel = VERSION_LABEL,
                onCopyVersion = {
                    copyText(
                        "MagPlay $VERSION_LABEL (libtorrent 2.1.3 / OpenSSL 3.5.10)",
                        versionCopiedMsg,
                    )
                },
            )
        }
        item {
            val urlCopiedMsg = stringResource(Res.string.about_engine_url_copied)
            AboutEngineStatusSection(
                isDark = isDark,
                streamBaseUrl = streamBaseUrl,
                onCopyUrl = { url -> copyText(url, urlCopiedMsg) },
            )
        }
        item {
            AboutProjectSection(
                isDark = isDark,
                accent = accent,
                onOpenLink = openLink,
            )
        }
        item {
            val storageCopiedMsg = stringResource(Res.string.about_storage_copied)
            AboutStorageSection(
                isDark = isDark,
                accent = accent,
                downloadDirectory = downloadDirectory,
                onCopyPath = { copyText(downloadDirectory, storageCopiedMsg) },
            )
        }
        item {
            AboutLibrariesSection(
                isDark = isDark,
                accent = accent,
                onOpenLink = openLink,
            )
        }
        item {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(Res.string.about_footer),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
