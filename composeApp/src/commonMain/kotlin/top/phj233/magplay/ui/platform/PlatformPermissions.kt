package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 跨平台存储访问权限状态：
 * - Android 13+ 读写用户自选公共目录需授予「所有文件访问权限」
 * - Desktop / iOS 沙箱默认具备读写权限，无需额外弹窗
 */
data class StoragePermissionState(
    val needsRequest: Boolean,
    val granted: Boolean,
    val title: String,
    val summary: String,
)

@Composable
expect fun rememberStoragePermissionController(): Pair<StoragePermissionState, () -> Unit>
