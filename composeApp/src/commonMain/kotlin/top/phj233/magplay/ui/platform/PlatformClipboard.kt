package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 跨平台剪贴板读取函数（避免使用已弃用的 LocalClipboardManager）。
 */
@Composable
expect fun rememberClipboardReader(): () -> String
