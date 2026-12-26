package top.phj233.magplay.ui.platform

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import kotlin.math.roundToInt

@Composable
actual fun rememberPlayerSystemAdjuster(): PlayerSystemAdjuster {
    val view = LocalView.current
    val activity = view.context as? Activity
    val audioManager = remember(view.context) {
        view.context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    val adjuster = remember(activity, audioManager) {
        object : PlayerSystemAdjuster {
            override val isSupported: Boolean
                get() = activity != null && audioManager != null

            override fun getBrightness(): Float {
                val window = activity?.window ?: return 0.5f
                val current = window.attributes.screenBrightness
                if (current >= 0f) return current.coerceIn(0f, 1f)
                return try {
                    val sys = Settings.System.getInt(
                        activity.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                    )
                    (sys / 255f).coerceIn(0f, 1f)
                } catch (_: Exception) {
                    0.5f
                }
            }

            override fun setBrightness(fraction: Float) {
                val window = activity?.window ?: return
                val params = window.attributes
                params.screenBrightness = fraction.coerceIn(0.02f, 1f)
                window.attributes = params
            }

            override fun getVolume(): Float {
                val manager = audioManager ?: return 0.5f
                val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val cur = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
            }

            override fun setVolume(fraction: Float) {
                val manager = audioManager ?: return
                val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                val target = (fraction.coerceIn(0f, 1f) * max).roundToInt().coerceIn(0, max)
                manager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            }
        }
    }

    // 离开播放页时恢复系统自动亮度
    DisposableEffect(activity) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            val params = window.attributes
            if (params.screenBrightness >= 0f) {
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = params
            }
        }
    }

    return adjuster
}
