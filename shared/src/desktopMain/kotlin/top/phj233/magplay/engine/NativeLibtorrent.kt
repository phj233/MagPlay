package top.phj233.magplay.engine

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Desktop JVM 共用 JNI 声明：优先从本地 native/magplay-libtorrent 产物加载，
 * 其次从打包 JAR 资源中解压加载，最后回退系统库路径。
 */
internal object NativeLibtorrent {
    init {
        loadNativeLibrary()
    }

    private fun loadNativeLibrary() {
        val libName = System.mapLibraryName("magplay_libtorrent")
        val candidates = listOf(
            File("native/magplay-libtorrent/build/desktop/Release", libName),
            File("native/magplay-libtorrent/build/desktop", libName),
            File(System.getProperty("magplay.native.dir", "."), libName),
        )
        val local = candidates.firstOrNull { it.isFile }
        if (local != null) {
            System.load(local.absolutePath)
            return
        }
        val resStream = NativeLibtorrent::class.java.getResourceAsStream("/$libName")
        if (resStream != null) {
            val tmpDir = Files.createTempDirectory("magplay-native").toFile()
            tmpDir.deleteOnExit()
            // Windows 动态链接 OpenSSL 时，先将同目录打入 JAR 的依赖 DLL 解压并预加载
            // 需兼容 choco 新版 OpenSSL 4.x 与旧版 3.x，且必须先加载 libcrypto 再加载 libssl
            val isWindows = System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)
            if (isWindows) {
                val depNames = listOf(
                    "libcrypto-4-x64.dll",
                    "libcrypto-4.dll",
                    "libcrypto-3-x64.dll",
                    "libcrypto-3.dll",
                    "libssl-4-x64.dll",
                    "libssl-4.dll",
                    "libssl-3-x64.dll",
                    "libssl-3.dll",
                )
                for (depName in depNames) {
                    val depStream = NativeLibtorrent::class.java.getResourceAsStream("/$depName") ?: continue
                    val depFile = File(tmpDir, depName)
                    depFile.deleteOnExit()
                    depStream.use { input ->
                        Files.copy(input, depFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    }
                    System.load(depFile.absolutePath)
                }
            }
            val outFile = File(tmpDir, libName)
            outFile.deleteOnExit()
            resStream.use { input ->
                Files.copy(input, outFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            System.load(outFile.absolutePath)
            return
        }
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
