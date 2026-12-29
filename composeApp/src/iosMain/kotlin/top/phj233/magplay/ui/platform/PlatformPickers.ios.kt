package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.picker_ios_tracker_unsupported

@Composable
actual fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit = remember(onFolderSelected) {
    {
        // iOS 沙箱默认使用 Documents/Downloads/MagPlay
        onFolderSelected(PlatformStorage.defaultDownloadDir())
    }
}

@Composable
actual fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit {
    val unsupportedText = stringResource(Res.string.picker_ios_tracker_unsupported)
    return remember(onContentRead, unsupportedText) {
        {
            onContentRead(Result.failure(UnsupportedOperationException(unsupportedText)))
        }
    }
}
