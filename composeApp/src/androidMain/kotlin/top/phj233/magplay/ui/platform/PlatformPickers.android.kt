package top.phj233.magplay.ui.platform

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.io.File
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.picker_read_file_error

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 尽量持久化目录授权；libtorrent 直接走 POSIX 路径时仍需所有文件访问权限
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: Exception) {
            // 部分文档提供方不支持持久化授权标志，忽略即可
        }
        val resolved = resolveTreeUriToPath(uri)
        if (resolved != null) {
            if (!Environment.isExternalStorageManager()) {
                openAllFilesAccessSettings(context)
            }
            val target = ensureMagPlaySubfolder(resolved)
            onFolderSelected(target.absolutePath)
        }
    }
    return { launcher.launch(null) }
}

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit {
    val context = LocalContext.current
    val readErrorText = stringResource(Res.string.picker_read_file_error)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val result = runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error(readErrorText)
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
