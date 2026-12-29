package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.picker_import_tracker_file
import top.phj233.magplay.generated.resources.picker_select_download_dir
import top.phj233.magplay.generated.resources.picker_text_files_filter

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit {
    val dialogTitleText = stringResource(Res.string.picker_select_download_dir)
    return remember(onFolderSelected, dialogTitleText) {
        {
            val chooser = JFileChooser().apply {
                dialogTitle = dialogTitleText
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val selected = chooser.selectedFile
                val target = if (selected.name.equals("MagPlay", ignoreCase = true)) {
                    selected
                } else {
                    File(selected, "MagPlay")
                }
                if (!target.exists()) target.mkdirs()
                onFolderSelected(target.absolutePath)
            }
        }
    }
}

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit {
    val dialogTitleText = stringResource(Res.string.picker_import_tracker_file)
    val filterText = stringResource(Res.string.picker_text_files_filter)
    return remember(onContentRead, dialogTitleText, filterText) {
        {
            val chooser = JFileChooser().apply {
                dialogTitle = dialogTitleText
                fileFilter = FileNameExtensionFilter(filterText, "txt", "list")
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val result = runCatching { chooser.selectedFile.readText(Charsets.UTF_8) }
                onContentRead(result)
            }
        }
    }
}
