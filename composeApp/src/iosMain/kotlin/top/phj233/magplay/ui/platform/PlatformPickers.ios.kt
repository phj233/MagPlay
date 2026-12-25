package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.phj233.magplay.data.PlatformStorage

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit = remember(onFolderSelected) {
    {
        // iOS 沙箱默认使用 Documents/Downloads/MagPlay
        onFolderSelected(PlatformStorage.defaultDownloadDir())
    }
}

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit = remember(onContentRead) {
    {
        onContentRead(Result.failure(UnsupportedOperationException("iOS 暂支持通过粘贴或 URL 导入 TrackerList")))
    }
}
