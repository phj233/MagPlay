package top.phj233.magplay.engine

import java.io.File

/**
 * Desktop JVM 共用 JNI 声明，优先从系统库路径加载，其次尝试本地 native/magplay-torrent 产物目录。
 */
internal object NativeRqbit {
    init {
        loadNativeLibrary()
    }

    private fun loadNativeLibrary() {
        val libName = System.mapLibraryName("magplay_torrent")
        val candidates = listOf(
            File("native/magplay-torrent/target/release", libName),
            File("native/magplay-torrent/target/debug", libName),
            File(System.getProperty("magplay.native.dir", "."), libName),
        )
        val local = candidates.firstOrNull { it.isFile }
        if (local != null) {
            System.load(local.absolutePath)
        } else {
            System.loadLibrary("magplay_torrent")
        }
    }

    external fun nativeStart(downloadDir: String, trackersJson: String, configJson: String): String
    external fun nativeUpdateLimits(limitsJson: String)
    external fun nativeStop()
    external fun nativePort(): Int
    external fun nativeProbeTrackers(requestJson: String): String
    external fun nativeReannounce(requestJson: String): String
}
