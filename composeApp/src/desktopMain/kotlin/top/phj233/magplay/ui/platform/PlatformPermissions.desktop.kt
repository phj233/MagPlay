package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.perm_desktop_summary
import top.phj233.magplay.generated.resources.perm_storage_title

@Composable
actual fun rememberStoragePermissionController(): Pair<StoragePermissionState, () -> Unit> {
    val title = stringResource(Res.string.perm_storage_title)
    val summary = stringResource(Res.string.perm_desktop_summary)
    return remember(title, summary) {
        StoragePermissionState(
            needsRequest = false,
            granted = true,
            title = title,
            summary = summary,
        ) to {}
    }
}
