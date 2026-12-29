package top.phj233.magplay.data

import android.content.Context
import android.os.Environment
import java.io.File
import top.phj233.magplay.i18n.I18n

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

    actual fun directoryExists(path: String): Boolean =
        path.isNotBlank() && File(path).isDirectory

    actual fun readFileText(path: String): String? {
        val file = File(path)
        return if (file.isFile) runCatching { file.readText(Charsets.UTF_8) }.getOrNull() else null
    }

    actual fun writeFileText(path: String, content: String) {
        val target = File(path)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    actual fun deleteTorrentFiles(
        baseDirs: List<String>,
        relativePaths: List<String>,
        protectedRootDir: String,
    ): Result<Int> {
        val protectedRoot = runCatching { File(protectedRootDir).canonicalFile }.getOrNull()
        var deleted = 0
        val failed = mutableListOf<String>()
        for (rawBase in baseDirs.distinct()) {
            if (rawBase.isBlank()) continue
            val baseDir = runCatching { File(rawBase).canonicalFile }.getOrNull() ?: continue
            if (!baseDir.isDirectory) continue
            val dirsToPrune = linkedSetOf<File>()
            for (rel in relativePaths) {
                if (rel.isBlank()) continue
                val target = runCatching { File(baseDir, rel).canonicalFile }.getOrNull() ?: continue
                if (!target.path.startsWith(baseDir.path + File.separator) && target != baseDir) continue
                if (target.exists()) {
                    if (target.delete()) {
                        deleted++
                    } else if (target.exists()) {
                        failed += target.name
                    }
                }
                var parent = target.parentFile
                while (parent != null && parent != baseDir && parent != protectedRoot) {
                    if (!parent.path.startsWith(baseDir.path + File.separator)) break
                    if (parent.name.equals("MagPlay", ignoreCase = true)) break
                    dirsToPrune += parent
                    parent = parent.parentFile
                }
            }
            dirsToPrune.sortedByDescending { it.path.length }.forEach { dir ->
                if (dir.isDirectory && dir.list().isNullOrEmpty()) {
                    dir.delete()
                }
            }
            if (baseDir != protectedRoot &&
                !baseDir.name.equals("MagPlay", ignoreCase = true) &&
                baseDir.isDirectory &&
                baseDir.list().isNullOrEmpty()
            ) {
                baseDir.delete()
            }
        }
        return if (failed.isEmpty()) {
            Result.success(deleted)
        } else {
            val sample = failed.distinct().take(2).joinToString(", ")
            Result.failure(IllegalStateException(I18n.strings.errDeleteFilesRemain(failed.size, sample)))
        }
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
