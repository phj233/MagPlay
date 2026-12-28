package top.phj233.magplay.engine

/**
 * Android JNI 声明，对应 native/magplay-libtorrent 的导出符号。
 */
internal object NativeLibtorrent {
    init {
        System.loadLibrary("magplay_libtorrent")
    }

    external fun nativeStart(downloadDir: String, trackersJson: String, configJson: String): String
    external fun nativeUpdateLimits(limitsJson: String)
    external fun nativeStop()
    external fun nativePort(): Int
    external fun nativeProbeTrackers(requestJson: String): String
    external fun nativeReannounce(requestJson: String): String
    external fun nativeNotifyNetworkChanged()
    external fun nativeDiagnoseNetwork(): String
}
