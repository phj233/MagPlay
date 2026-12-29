package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.platform.rememberFolderPicker
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.settings_storage_hint
import top.phj233.magplay.generated.resources.settings_storage_path_label
import top.phj233.magplay.generated.resources.settings_storage_pick_folder
import top.phj233.magplay.generated.resources.settings_storage_save_migrate
import top.phj233.magplay.generated.resources.settings_storage_sheet_title

/**
 * 下载目录编辑与自动迁移底部弹层（保持设置主页精炼清爽）。
 */
@Composable
internal fun DownloadStorageSheet(
    show: Boolean,
    isDark: Boolean,
    currentDirectory: String,
    backdrop: Backdrop,
    onDismiss: () -> Unit,
    onSaveDirectory: (String) -> Unit,
) {
    val downloadDirState = rememberTextFieldState(initialText = currentDirectory)
    LaunchedEffect(currentDirectory, show) {
        if (show && downloadDirState.text.toString() != currentDirectory) {
            downloadDirState.setTextAndPlaceCursorAtEnd(currentDirectory)
        }
    }
    val openFolderPicker = rememberFolderPicker { selected ->
        downloadDirState.setTextAndPlaceCursorAtEnd(selected)
        onSaveDirectory(selected)
        onDismiss()
    }

    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = stringResource(Res.string.settings_storage_sheet_title),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslucentGlassInput(
                state = downloadDirState,
                label = stringResource(Res.string.settings_storage_path_label),
                isDark = isDark,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
            )
            Text(
                text = stringResource(Res.string.settings_storage_hint),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryGlassButton(
                    text = stringResource(Res.string.settings_storage_pick_folder),
                    icon = MiuixIcons.Symbol.Folder.toImageVector(),
                    isDark = isDark,
                    onClick = openFolderPicker,
                    modifier = Modifier.weight(1f),
                )
                PrimaryGlassButton(
                    text = stringResource(Res.string.settings_storage_save_migrate),
                    icon = MiuixIcons.Symbol.Save.toImageVector(),
                    isDark = isDark,
                    onClick = {
                        onSaveDirectory(downloadDirState.text.toString())
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
