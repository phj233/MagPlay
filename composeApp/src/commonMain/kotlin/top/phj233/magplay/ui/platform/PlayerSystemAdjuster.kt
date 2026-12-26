package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 播放器手势关联的系统亮度与媒体音量调节句柄（Android 真实生效，其他平台降级为不支持）。
 */
interface PlayerSystemAdjuster {
    val isSupported: Boolean
    fun getBrightness(): Float
    fun setBrightness(fraction: Float)
    fun getVolume(): Float
    fun setVolume(fraction: Float)
}

@Composable
expect fun rememberPlayerSystemAdjuster(): PlayerSystemAdjuster
