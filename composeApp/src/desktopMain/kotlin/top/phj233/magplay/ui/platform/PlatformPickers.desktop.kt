package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit = remember(onFolderSelected) {
    {
        val chooser = JFileChooser().apply {
            dialogTitle = "选择 MagPlay 下载目录"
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

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit = remember(onContentRead) {
    {
        val chooser = JFileChooser().apply {
            dialogTitle = "导入 TrackerList 文本文件"
            fileFilter = FileNameExtensionFilter("文本文件 (*.txt, *.list)", "txt", "list")
        }
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            val result = runCatching { chooser.selectedFile.readText(Charsets.UTF_8) }
            onContentRead(result)
        }
    }
}
