package top.phj233.magplay.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.GlassDialogActionRow
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_save
import top.phj233.magplay.generated.resources.history_add_sheet_title
import top.phj233.magplay.generated.resources.history_delete_dialog_summary
import top.phj233.magplay.generated.resources.history_delete_dialog_title
import top.phj233.magplay.generated.resources.history_delete_files_summary
import top.phj233.magplay.generated.resources.history_delete_files_title
import top.phj233.magplay.generated.resources.history_delete_record_and_files
import top.phj233.magplay.generated.resources.history_delete_record_only
import top.phj233.magplay.generated.resources.history_edit_dialog_title
import top.phj233.magplay.generated.resources.history_error_invalid_link
import top.phj233.magplay.generated.resources.history_field_magnet_placeholder
import top.phj233.magplay.generated.resources.history_field_note
import top.phj233.magplay.generated.resources.history_field_note_optional
import top.phj233.magplay.generated.resources.history_field_title
import top.phj233.magplay.generated.resources.history_field_title_optional
import top.phj233.magplay.generated.resources.history_save_record

@Composable
internal fun AddHistorySheet(
    show: Boolean,
    isDark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSave: (title: String, magnetLink: String, note: String) -> Result<Unit>,
) {
    val titleState = rememberTextFieldState()
    val linkState = rememberTextFieldState()
    val noteState = rememberTextFieldState()
    var err by remember { mutableStateOf<String?>(null) }
    val invalidLinkErr = stringResource(Res.string.history_error_invalid_link)

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = stringResource(Res.string.history_add_sheet_title),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslucentGlassInput(state = titleState, label = stringResource(Res.string.history_field_title_optional), isDark = isDark)
            TranslucentGlassInput(
                state = linkState,
                label = stringResource(Res.string.history_field_magnet_placeholder),
                isDark = isDark,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
            )
            TranslucentGlassInput(state = noteState, label = stringResource(Res.string.history_field_note_optional), isDark = isDark)
            if (err != null) {
                Text(
                    text = err.orEmpty(),
                    color = MiuixTheme.colorScheme.error,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = stringResource(Res.string.history_save_record),
                onDismiss = onDismiss,
                onConfirm = {
                    onSave(
                        titleState.text.toString(),
                        linkState.text.toString(),
                        noteState.text.toString(),
                    )
                        .onSuccess { onDismiss() }
                        .onFailure { err = it.message ?: invalidLinkErr }
                },
            )
        }
    }
}

@Composable
internal fun EditHistoryDialog(
    entry: MagnetHistory,
    isDark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String) -> Unit,
) {
    val titleState = rememberTextFieldState(initialText = entry.title)
    val noteState = rememberTextFieldState(initialText = entry.note)

    GlassDialog(
        show = true,
        backdrop = backdrop,
        title = stringResource(Res.string.history_edit_dialog_title),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TranslucentGlassInput(state = titleState, label = stringResource(Res.string.history_field_title), isDark = isDark)
            TranslucentGlassInput(state = noteState, label = stringResource(Res.string.history_field_note), isDark = isDark)
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = stringResource(Res.string.common_save),
                confirmWeight = 1f,
                onDismiss = onDismiss,
                onConfirm = {
                    onSave(titleState.text.toString(), noteState.text.toString())
                    onDismiss()
                },
            )
        }
    }
}

@Composable
internal fun DeleteHistoryDialog(
    entry: MagnetHistory,
    isDark: Boolean,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onConfirm: (deleteFiles: Boolean) -> Unit,
) {
    var alsoDeleteFiles by remember(entry.id) { mutableStateOf(true) }
    GlassDialog(
        show = true,
        backdrop = backdrop,
        title = stringResource(Res.string.history_delete_dialog_title),
        summary = stringResource(Res.string.history_delete_dialog_summary, entry.title),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.history_delete_files_title),
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(Res.string.history_delete_files_summary),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Switch(
                    checked = alsoDeleteFiles,
                    onCheckedChange = { alsoDeleteFiles = it },
                )
            }
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = if (alsoDeleteFiles) stringResource(Res.string.history_delete_record_and_files) else stringResource(Res.string.history_delete_record_only),
                confirmWeight = 1.2f,
                onDismiss = onDismiss,
                onConfirm = {
                    onConfirm(alsoDeleteFiles)
                    onDismiss()
                },
            )
        }
    }
}
