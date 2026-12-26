package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberPlayerSystemAdjuster(): PlayerSystemAdjuster = remember {
    object : PlayerSystemAdjuster {
        override val isSupported: Boolean = false
        override fun getBrightness(): Float = 0.5f
        override fun setBrightness(fraction: Float) {}
        override fun getVolume(): Float = 0.5f
        override fun setVolume(fraction: Float) {}
    }
}
