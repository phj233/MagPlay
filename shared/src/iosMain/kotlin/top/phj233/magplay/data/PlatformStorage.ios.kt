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
