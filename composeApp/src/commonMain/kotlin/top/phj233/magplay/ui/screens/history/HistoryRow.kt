package top.phj233.magplay.ui.screens.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_delete
import top.phj233.magplay.generated.resources.common_edit
import top.phj233.magplay.generated.resources.home_file_count

@Composable
internal fun HistoryRow(
    entry: MagnetHistory,
    isDark: Boolean,
    backdrop: Backdrop,
    onReparse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = MagPlayPalette.accent(isDark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onReparse)
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = entry.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onBackground,
            )
            if (entry.note.isNotBlank()) {
                Text(
                    text = entry.note,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.footnote1,
                    color = accent,
                )
            }
            Text(
                text = buildList {
                    if (entry.totalSize > 0L) add(FormatUtils.formatBytes(entry.totalSize))
                    if (entry.fileCount > 0) add(stringResource(Res.string.home_file_count, entry.fileCount))
                    add(entry.infoHash.take(12))
                }.joinToString("  "),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        MagPlayGlassIconButton(
            isDark = isDark,
            backdrop = backdrop,
            size = 40.dp,
            onClick = onEdit,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                contentDescription = stringResource(Res.string.common_edit),
                tint = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        MagPlayGlassIconButton(
            isDark = isDark,
            backdrop = backdrop,
            size = 40.dp,
            onClick = onDelete,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                contentDescription = stringResource(Res.string.common_delete),
                tint = MiuixTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
