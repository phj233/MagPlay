package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 跨平台目录选择器：返回触发选择的函数；选定目录后自动回调规范化路径（默认追加 MagPlay 子目录）。
 */
@Composable
expect fun rememberFolderPicker(onFolderSelected: (String) -> Unit): () -> Unit

/**
 * 跨平台文本文件导入器（用于导入 TrackerList .txt 文件）。
 */
@Composable
expect fun rememberTextFilePicker(onContentRead: (Result<String>) -> Unit): () -> Unit
