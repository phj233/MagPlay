package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberStoragePermissionController(): Pair<StoragePermissionState, () -> Unit> = remember {
    StoragePermissionState(
        needsRequest = false,
        granted = true,
        title = "存储读写权限",
        summary = "沙箱目录默认可读写，已在「文件」App 共享",
    ) to {}
}
