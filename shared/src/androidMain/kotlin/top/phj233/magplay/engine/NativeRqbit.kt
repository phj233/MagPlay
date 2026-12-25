package top.phj233.magplay.engine

import android.content.Context

/**
 * Android JNI 声明，对应 native/magplay-torrent 的导出符号。
 */
internal object NativeRqbit {
    init {
        System.loadLibrary("magplay_torrent")
    }

    external fun nativeInitTls(context: Context)
    external fun nativeStart(downloadDir: String, trackersJson: String, configJson: String): String
    external fun nativeUpdateLimits(limitsJson: String)
    external fun nativeStop()
    external fun nativePort(): Int
    external fun nativeProbeTrackers(requestJson: String): String
    external fun nativeReannounce(requestJson: String): String
}
