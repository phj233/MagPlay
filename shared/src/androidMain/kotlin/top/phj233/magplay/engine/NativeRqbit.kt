package top.phj233.magplay.engine

/**
 * JVM/Android 共用 JNI 声明，对应 native/magplay-torrent 的导出符号。
 */
internal object NativeRqbit {
    init {
        System.loadLibrary("magplay_torrent")
    }

    external fun nativeStart(downloadDir: String, trackersJson: String): String
    external fun nativeStop()
    external fun nativePort(): Int
    external fun nativeReannounce(requestJson: String): String
}
