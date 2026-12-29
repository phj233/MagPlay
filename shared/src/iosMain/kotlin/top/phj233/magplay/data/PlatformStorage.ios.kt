@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.phj233.magplay.data

import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import top.phj233.magplay.i18n.I18n

actual object PlatformStorage {
    actual fun appDataDir(): String {
        val docs = documentDir()
        val path = "$docs/magplay"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = path,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return path
    }

    actual fun defaultDownloadDir(): String {
        val docs = documentDir()
        val path = "$docs/Downloads/MagPlay"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = path,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return path
    }

    actual fun ensureMagPlayDir(path: String): String {
        val trimmed = path.trim().trimEnd('/')
        if (trimmed.isBlank()) return defaultDownloadDir()
        val target = if (trimmed.endsWith("/MagPlay", ignoreCase = true)) trimmed else "$trimmed/MagPlay"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = target,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        return target
    }

    actual fun migrateDirectory(oldDir: String, newDir: String): Result<Int> = runCatching {
        val fm = NSFileManager.defaultManager
        if (oldDir == newDir || !fm.fileExistsAtPath(oldDir)) return@runCatching 0
        fm.createDirectoryAtPath(newDir, withIntermediateDirectories = true, attributes = null, error = null)
        val items = fm.contentsOfDirectoryAtPath(oldDir, error = null) ?: return@runCatching 0
        var moved = 0
        for (item in items) {
            val name = item.toString()
            if (fm.moveItemAtPath("$oldDir/$name", toPath = "$newDir/$name", error = null)) {
                moved++
            }
        }
        moved
    }

    actual fun directoryExists(path: String): Boolean {
        if (path.isBlank()) return false
        return NSFileManager.defaultManager.fileExistsAtPath(path)
    }

    actual fun readFileText(path: String): String? {
        if (path.isBlank()) return null
        return NSString.stringWithContentsOfFile(
            path = path,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    }

    actual fun writeFileText(path: String, content: String) {
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotBlank()) {
            NSFileManager.defaultManager.createDirectoryAtPath(
                path = parent,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
        }
        NSString.create(string = content).writeToFile(
            path = path,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    }

    actual fun deleteTorrentFiles(
        baseDirs: List<String>,
        relativePaths: List<String>,
        protectedRootDir: String,
    ): Result<Int> {
        val fm = NSFileManager.defaultManager
        val cleanProtected = protectedRootDir.trimEnd('/')
        var deleted = 0
        val failed = mutableListOf<String>()
        for (rawBase in baseDirs.distinct()) {
            val base = rawBase.trimEnd('/')
            if (base.isBlank() || !fm.fileExistsAtPath(base)) continue
            val dirsToPrune = linkedSetOf<String>()
            for (rawRel in relativePaths) {
                val rel = rawRel.trimStart('/')
                if (rel.isBlank() || rel.split('/').any { it == ".." }) continue
                val target = "$base/$rel"
                if (fm.fileExistsAtPath(target)) {
                    if (fm.removeItemAtPath(target, error = null)) {
                        deleted++
                    } else if (fm.fileExistsAtPath(target)) {
                        failed += rel.substringAfterLast('/')
                    }
                }
                var parent = target.substringBeforeLast('/', missingDelimiterValue = "")
                while (parent.length > base.length && parent.startsWith("$base/") && parent != cleanProtected) {
                    if (parent.substringAfterLast('/').equals("MagPlay", ignoreCase = true)) break
                    dirsToPrune += parent
                    parent = parent.substringBeforeLast('/', missingDelimiterValue = "")
                }
            }
            dirsToPrune.sortedByDescending { it.length }.forEach { dir ->
                val contents = fm.contentsOfDirectoryAtPath(dir, error = null)
                if (contents != null && contents.isEmpty()) {
                    fm.removeItemAtPath(dir, error = null)
                }
            }
            if (base != cleanProtected && !base.substringAfterLast('/').equals("MagPlay", ignoreCase = true)) {
                val contents = fm.contentsOfDirectoryAtPath(base, error = null)
                if (contents != null && contents.isEmpty()) {
                    fm.removeItemAtPath(base, error = null)
                }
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
        val path = "${appDataDir()}/$fileName"
        return NSString.stringWithContentsOfFile(
            path = path,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    }

    actual fun writeText(fileName: String, content: String) {
        val path = "${appDataDir()}/$fileName"
        NSString.create(string = content).writeToFile(
            path = path,
            atomically = true,
            encoding = NSUTF8StringEncoding,
            error = null,
        )
    }

    actual fun currentEpochMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

    private fun documentDir(): String {
        val urls = NSFileManager.defaultManager.URLsForDirectory(
            directory = NSDocumentDirectory,
            inDomains = NSUserDomainMask,
        )
        return urls.firstOrNull()?.toString()?.removePrefix("file://") ?: "."
    }
}
