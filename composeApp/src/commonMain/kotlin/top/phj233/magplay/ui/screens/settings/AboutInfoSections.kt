package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.about_lib_compose_desc
import top.phj233.magplay.generated.resources.about_lib_ktor_koin_desc
import top.phj233.magplay.generated.resources.about_lib_libtorrent_desc
import top.phj233.magplay.generated.resources.about_lib_media3_desc
import top.phj233.magplay.generated.resources.about_lib_miuix_desc
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsBook
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.phj233.magplay.generated.resources.about_author_title
import top.phj233.magplay.generated.resources.about_engine_core_label
import top.phj233.magplay.generated.resources.about_engine_dht_label
import top.phj233.magplay.generated.resources.about_engine_dht_value
import top.phj233.magplay.generated.resources.about_engine_http_label
import top.phj233.magplay.generated.resources.about_engine_http_standby
import top.phj233.magplay.generated.resources.about_engine_protocol_label
import top.phj233.magplay.generated.resources.about_engine_running
import top.phj233.magplay.generated.resources.about_engine_section
import top.phj233.magplay.generated.resources.about_engine_standby
import top.phj233.magplay.generated.resources.about_engine_tls_label
import top.phj233.magplay.generated.resources.about_engine_tls_value
import top.phj233.magplay.generated.resources.about_issues_summary
import top.phj233.magplay.generated.resources.about_issues_title
import top.phj233.magplay.generated.resources.about_libraries_section
import top.phj233.magplay.generated.resources.about_license_summary
import top.phj233.magplay.generated.resources.about_license_title
import top.phj233.magplay.generated.resources.about_project_section
import top.phj233.magplay.generated.resources.about_repo_title
import top.phj233.magplay.generated.resources.about_storage_section

private const val REPO_URL = "https://github.com/phj233/MagPlay"
private const val AUTHOR_URL = "https://github.com/phj233"
private const val ISSUES_URL = "https://github.com/phj233/MagPlay/issues"
private const val LICENSE_URL = "https://github.com/phj233/MagPlay/blob/main/LICENSE"

private data class OpenSourceLibrary(
    val name: String,
    val version: String,
    val descriptionRes: StringResource,
    val url: String,
)

private val openSourceLibraries = listOf(
    OpenSourceLibrary(
        name = "libtorrent-rasterbar",
        version = "2.1.3",
        descriptionRes = Res.string.about_lib_libtorrent_desc,
        url = "https://github.com/arvidn/libtorrent",
    ),
    OpenSourceLibrary(
        name = "Miuix",
        version = "0.9.5-rc06",
        descriptionRes = Res.string.about_lib_miuix_desc,
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    OpenSourceLibrary(
        name = "Compose Multiplatform",
        version = "1.13.0",
        descriptionRes = Res.string.about_lib_compose_desc,
        url = "https://github.com/JetBrains/compose-multiplatform",
    ),
    OpenSourceLibrary(
        name = "Ktor / Koin",
        version = "3.6.3 / 4.2.2",
        descriptionRes = Res.string.about_lib_ktor_koin_desc,
        url = "https://github.com/ktorio/ktor",
    ),
    OpenSourceLibrary(
        name = "AndroidX Media3",
        version = "1.11.2",
        descriptionRes = Res.string.about_lib_media3_desc,
        url = "https://github.com/androidx/media",
    ),
)

@Composable
internal fun AboutEngineStatusSection(
    isDark: Boolean,
    streamBaseUrl: String?,
    onCopyUrl: (String) -> Unit,
) {
    val runningColor = if (streamBaseUrl != null) {
        MagPlayPalette.success(isDark)
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.about_engine_section),
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(runningColor),
                    )
                    Text(
                        text = if (streamBaseUrl != null) stringResource(Res.string.about_engine_running) else stringResource(Res.string.about_engine_standby),
                        style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                        color = runningColor,
                    )
                }
            },
        )
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassKeyValueRow(stringResource(Res.string.about_engine_core_label), "libtorrent-rasterbar 2.1.3")
                GlassKeyValueRow(stringResource(Res.string.about_engine_tls_label), stringResource(Res.string.about_engine_tls_value))
                GlassKeyValueRow(
                    label = stringResource(Res.string.about_engine_http_label),
                    value = streamBaseUrl ?: stringResource(Res.string.about_engine_http_standby),
                    valueColor = runningColor,
                    modifier = if (streamBaseUrl != null) {
                        Modifier.clickable { onCopyUrl(streamBaseUrl) }
                    } else {
                        Modifier
                    },
                )
                GlassKeyValueRow(stringResource(Res.string.about_engine_protocol_label), "HTTP/1.1 Range (206)")
                GlassKeyValueRow(stringResource(Res.string.about_engine_dht_label), stringResource(Res.string.about_engine_dht_value))
            }
        }
    }
}

@Composable
internal fun AboutProjectSection(
    isDark: Boolean,
    accent: Color,
    onOpenLink: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.about_project_section))
        GlassGroup(isDark = isDark) {
            ArrowPreference(
                title = stringResource(Res.string.about_repo_title),
                summary = "phj233/MagPlay",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                        tint = accent,
                    )
                },
                onClick = { onOpenLink(REPO_URL) },
            )
            GlassInsetDivider(isDark)
            ArrowPreference(
                title = stringResource(Res.string.about_author_title),
                summary = "phj233",
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.ContactsBook.toImageVector(),
                        tint = Color(0xFF7B5EFF),
                    )
                },
                onClick = { onOpenLink(AUTHOR_URL) },
            )
            GlassInsetDivider(isDark)
            ArrowPreference(
                title = stringResource(Res.string.about_issues_title),
                summary = stringResource(Res.string.about_issues_summary),
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Help.toImageVector(),
                        tint = MagPlayPalette.warning(isDark),
                    )
                },
                onClick = { onOpenLink(ISSUES_URL) },
            )
            GlassInsetDivider(isDark)
            ArrowPreference(
                title = stringResource(Res.string.about_license_title),
                summary = stringResource(Res.string.about_license_summary),
                startAction = {
                    PreferenceIcon(
                        icon = MiuixIcons.Symbol.Document.toImageVector(),
                        tint = MagPlayPalette.success(isDark),
                    )
                },
                onClick = { onOpenLink(LICENSE_URL) },
            )
        }
    }
}

@Composable
internal fun AboutStorageSection(
    isDark: Boolean,
    accent: Color,
    downloadDirectory: String,
    onCopyPath: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.about_storage_section))
        GlassGroup(
            isDark = isDark,
            modifier = Modifier.clickable(onClick = onCopyPath),
            contentPadding = PaddingValues(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PreferenceIcon(
                    icon = MiuixIcons.Symbol.FolderFill.toImageVector(),
                    tint = accent,
                )
                Text(
                    text = downloadDirectory,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onBackground,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = MiuixIcons.Symbol.Copy.toImageVector(),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun AboutLibrariesSection(
    isDark: Boolean,
    accent: Color,
    onOpenLink: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(title = stringResource(Res.string.about_libraries_section))
        GlassGroup(isDark = isDark) {
            openSourceLibraries.forEachIndexed { idx, lib ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLink(lib.url) }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = lib.name,
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            GlassBadge(
                                text = lib.version,
                                tint = accent,
                            )
                        }
                        Text(
                            text = stringResource(lib.descriptionRes),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Icon(
                        imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (idx < openSourceLibraries.lastIndex) {
                    GlassInsetDivider(isDark)
                }
            }
        }
    }
}
