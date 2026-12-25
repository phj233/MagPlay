package top.phj233.magplay.data

import java.io.File

actual object PlatformStorage {
    actual fun appDataDir(): String {
        val home = System.getProperty("user.home", ".")
        val dir = File(home, ".magplay")
        if (!dir.exists()) dir.mkdirs()
        return dir.absolutePath
    }

    actual fun defaultDownloadDir(): String {
        val home = System.getProperty("user.home", ".")
        val dir = File(home, "Downloads/MagPlay")
        if (!dir.exists()) dir.mkdirs()
        return dir.absolutePath
    }

    actual fun readText(fileName: String): String? {
        val file = File(appDataDir(), fileName)
        return if (file.exists()) file.readText(Charsets.UTF_8) else null
    }

    actual fun writeText(fileName: String, content: String) {
        val target = File(appDataDir(), fileName)
        val tmp = File(appDataDir(), "$fileName.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    actual fun currentEpochMs(): Long = System.currentTimeMillis()
}
