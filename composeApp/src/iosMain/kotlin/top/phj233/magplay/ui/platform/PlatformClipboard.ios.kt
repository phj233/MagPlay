package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIPasteboard

@Composable
actual fun rememberClipboardReader(): () -> String = remember {
    { UIPasteboard.generalPasteboard.string?.trim().orEmpty() }
}

@Composable
actual fun rememberClipboardWriter(): (String) -> Unit = remember {
    { text -> UIPasteboard.generalPasteboard.string = text }
}
