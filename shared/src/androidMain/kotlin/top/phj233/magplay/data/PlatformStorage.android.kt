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

    actual fun ensureMagPlayDir(path: String): String {
        val base = File(path.trim()).takeIf { it.path.isNotBlank() } ?: File(defaultDownloadDir())
        val target = if (base.name.equals("MagPlay", ignoreCase = true)) base else File(base, "MagPlay")
        if (!target.exists()) target.mkdirs()
        return target.absolutePath
    }

    actual fun migrateDirectory(oldDir: String, newDir: String): Result<Int> = runCatching {
        val src = File(oldDir)
        val dst = File(newDir)
        if (!src.exists() || src.canonicalPath == dst.canonicalPath) return@runCatching 0
        if (!dst.exists()) dst.mkdirs()
        var moved = 0
        src.walkBottomUp().forEach { entry ->
            if (entry == src) return@forEach
            val rel = entry.relativeTo(src).path
            val target = File(dst, rel)
            if (entry.isDirectory) {
                target.mkdirs()
                entry.delete()
            } else {
                target.parentFile?.mkdirs()
                if (entry.renameTo(target)) {
                    moved++
                } else {
                    entry.copyTo(target, overwrite = true)
                    if (target.length() == entry.length()) {
                        entry.delete()
                        moved++
                    }
                }
            }
        }
        moved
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
