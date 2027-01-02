package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 桌面端外部播放器调用桥接（Android / iOS 返回 null，保持移动端界面纯净）。
 */
interface ExternalPlayerAction {
    /** 已检测到的外部播放器名称（如 PotPlayer / mpv / VLC / IINA / ffplay / 系统默认） */
    val playerName: String

    /** 启动外部播放器打开流地址；成功返回 null，失败返回可读错误文本 */
    fun open(url: String, title: String, startPositionMs: Long = 0L): String?
}

@Composable
expect fun rememberExternalPlayerAction(): ExternalPlayerAction?
