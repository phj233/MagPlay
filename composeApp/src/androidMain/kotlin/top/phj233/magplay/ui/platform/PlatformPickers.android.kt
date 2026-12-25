package top.phj233.magplay.ui.platform

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.io.File

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolved = resolveTreeUriToPath(uri)
        if (resolved != null) {
            val target = ensureMagPlaySubfolder(resolved)
            onFolderSelected(target.absolutePath)
        }
    }
    return { launcher.launch(null) }
}

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("无法读取所选文件")
            stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        onContentRead(result)
    }
    return { launcher.launch(arrayOf("text/*", "application/octet-stream")) }
}

private fun resolveTreeUriToPath(uri: Uri): File? {
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val parts = docId.split(":", limit = 2)
    if (parts.isEmpty()) return null
    val type = parts[0]
    val relative = parts.getOrElse(1) { "" }
    return if (type.equals("primary", ignoreCase = true)) {
        val base = Environment.getExternalStorageDirectory()
        if (relative.isBlank()) base else File(base, relative)
    } else {
        // 外置 SD 卡或自定义卷
        val base = File("/storage/$type")
        if (relative.isBlank()) base else File(base, relative)
    }
}

private fun ensureMagPlaySubfolder(selected: File): File {
    val target = if (selected.name.equals("MagPlay", ignoreCase = true)) {
        selected
    } else {
        File(selected, "MagPlay")
    }
    if (!target.exists()) {
        target.mkdirs()
    }
    return target
}
