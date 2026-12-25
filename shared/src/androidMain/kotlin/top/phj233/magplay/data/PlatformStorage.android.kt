package top.phj233.magplay.data

import android.content.Context
import android.os.Environment
import java.io.File

actual object PlatformStorage {
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    actual fun appDataDir(): String {
        val dir = File(appContext.filesDir, "magplay")
        if (!dir.exists()) dir.mkdirs()
        return dir.absolutePath
    }

    actual fun defaultDownloadDir(): String {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: appContext.filesDir
        val dir = File(base, "MagPlay")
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
