package top.phj233.magplay.ui.platform

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.perm_all_files_denied_summary
import top.phj233.magplay.generated.resources.perm_all_files_granted_summary
import top.phj233.magplay.generated.resources.perm_all_files_title

@Composable
actual fun rememberStoragePermissionController(): Pair<StoragePermissionState, () -> Unit> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(Environment.isExternalStorageManager()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = Environment.isExternalStorageManager()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val title = stringResource(Res.string.perm_all_files_title)
    val summary = stringResource(
        if (granted) Res.string.perm_all_files_granted_summary else Res.string.perm_all_files_denied_summary,
    )
    val state = StoragePermissionState(
        needsRequest = !granted,
        granted = granted,
        title = title,
        summary = summary,
    )
    return state to { openAllFilesAccessSettings(context) }
}

internal fun openAllFilesAccessSettings(context: Context) {
    val appIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
        data = "package:${context.packageName}".toUri()
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(appIntent)
    } catch (_: Exception) {
        val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(fallback)
        } catch (_: Exception) {
            // 部分精简系统无该设置页时静默跳过，避免崩溃
        }
    }
}
