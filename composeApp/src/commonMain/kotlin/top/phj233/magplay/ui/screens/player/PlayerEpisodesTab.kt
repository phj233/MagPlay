package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.state.ActiveStreamState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_playing_prefix

@Composable
internal fun PlayerEpisodesTab(
    isDark: Boolean,
    stream: ActiveStreamState,
    contentPadding: PaddingValues,
    onSelectVideo: (TorrentFileInfo) -> Unit,
) {
    val accent = MagPlayPalette.accent(isDark)
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
    ) {
        item {
            GlassGroup(isDark = isDark) {
                stream.siblingVideos.forEachIndexed { idx, video ->
                    val active = video.index == stream.fileIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !active) { onSelectVideo(video) }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                            contentDescription = null,
                            tint = if (active) accent else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MiuixTheme.textStyles.body2.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (active) accent else MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = if (active) {
                                    stringResource(Res.string.player_playing_prefix, FormatUtils.formatBytes(video.size))
                                } else {
                                    FormatUtils.formatBytes(video.size)
                                },
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    if (idx < stream.siblingVideos.lastIndex) GlassInsetDivider(isDark)
                }
            }
        }
    }
}
