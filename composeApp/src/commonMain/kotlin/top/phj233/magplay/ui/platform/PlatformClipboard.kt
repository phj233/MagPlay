package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 跨平台剪贴板读写函数（统一替换已弃用的 LocalClipboardManager）。
 */
@Composable
expect fun rememberClipboardReader(): () -> String

@Composable
expect fun rememberClipboardWriter(): (String) -> Unit
