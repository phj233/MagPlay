package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberStoragePermissionController(): Pair<StoragePermissionState, () -> Unit> = remember {
    StoragePermissionState(
        needsRequest = false,
        granted = true,
        title = "存储读写权限",
        summary = "桌面端默认拥有当前用户目录读写权限",
    ) to {}
}
