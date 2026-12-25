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

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = "新增磁力记录",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslucentGlassInput(state = titleState, label = "自定义标题（可选）", isDark = isDark)
            TranslucentGlassInput(
                state = linkState,
                label = "磁力链接 magnet:?...",
                isDark = isDark,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
            )
            TranslucentGlassInput(state = noteState, label = "备注（可选）", isDark = isDark)
            if (err != null) {
                Text(
                    text = err.orEmpty(),
                    color = MiuixTheme.colorScheme.error,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = "保存记录",
                onDismiss = onDismiss,
                onConfirm = {
                    onSave(
                        titleState.text.toString(),
                        linkState.text.toString(),
                        noteState.text.toString(),
                    )
                        .onSuccess { onDismiss() }
                        .onFailure { err = it.message ?: "链接无效" }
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
        title = "编辑历史记录",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TranslucentGlassInput(state = titleState, label = "标题", isDark = isDark)
            TranslucentGlassInput(state = noteState, label = "备注", isDark = isDark)
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = "保存",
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
        title = "删除记录",
        summary = "确定从解析历史中移除「${entry.title}」吗？",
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
                        text = "同步删除本地下载文件",
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "仅对引擎当前托管的任务生效",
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
                confirmText = if (alsoDeleteFiles) "删除记录与文件" else "仅删除记录",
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
