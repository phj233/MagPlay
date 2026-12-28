package top.phj233.magplay.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 会话持久化路径修复与任务文件清理候选目录计算工具。
 */
object SessionPathUtils {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * 计算删除某任务文件时需要检查的候选根目录，兼容目录迁移前后的旧路径与当前下载目录。
     */
    fun candidateTaskBaseDirs(
        taskOutputFolder: String,
        currentDownloadDir: String,
    ): List<String> {
        val out = LinkedHashSet<String>()
        val cleanTaskDir = trimTrailingSeparators(taskOutputFolder)
        val cleanCurrentDir = trimTrailingSeparators(currentDownloadDir)

        if (cleanTaskDir.isNotBlank()) {
            out += cleanTaskDir
            val subFolder = extractSubFolderAfterMagPlay(cleanTaskDir)
            if (!subFolder.isNullOrBlank() && cleanCurrentDir.isNotBlank()) {
                val sep = preferredSeparator(cleanCurrentDir)
                out += "$cleanCurrentDir$sep${subFolder.replace('/', sep).replace('\\', sep)}"
            }
        }
        if (cleanCurrentDir.isNotBlank()) {
            out += cleanCurrentDir
        }
        return out.toList()
    }

    /**
     * 重写 libtorrent `session.json` 中各任务的 `output_folder` 前缀，保留多文件子目录结构。
     * 仅在至少有一条记录被修改时返回新 JSON，否则返回 null。
     */
    fun rewriteSessionJsonOutputFolders(
        sessionJson: String,
        newDownloadDir: String,
        oldDownloadDir: String? = null,
        shouldRewrite: (String) -> Boolean = { true },
    ): String? {
        val root = runCatching { json.parseToJsonElement(sessionJson).jsonObject }.getOrNull()
            ?: return null
        val torrentsObj = root["torrents"] as? JsonObject ?: return null
        val cleanNew = trimTrailingSeparators(newDownloadDir)
        if (cleanNew.isBlank()) return null

        val cleanOld = oldDownloadDir?.let(::trimTrailingSeparators)?.takeIf { it.isNotBlank() }
        var changed = false
        val newTorrents = buildJsonObject {
            for ((key, value) in torrentsObj) {
                val entryObj = value as? JsonObject
                val oldFolder = entryObj?.get("output_folder")?.jsonPrimitive?.contentOrNull
                val rewritten = if (oldFolder != null && shouldRewrite(oldFolder)) {
                    replaceDownloadPrefix(oldFolder, cleanNew, cleanOld)
                } else {
                    null
                }
                if (entryObj != null && rewritten != null && rewritten != oldFolder) {
                    changed = true
                    put(
                        key,
                        buildJsonObject {
                            for ((field, fieldValue) in entryObj) {
                                if (field == "output_folder") {
                                    put(field, JsonPrimitive(rewritten))
                                } else {
                                    put(field, fieldValue)
                                }
                            }
                        },
                    )
                } else {
                    put(key, value)
                }
            }
        }
        if (!changed) return null

        val updatedRoot = buildJsonObject {
            for ((key, value) in root) {
                if (key == "torrents") {
                    put(key, newTorrents)
                } else {
                    put(key, value)
                }
            }
        }
        return json.encodeToString(JsonObject.serializer(), updatedRoot)
    }

    private fun replaceDownloadPrefix(
        folder: String,
        cleanNew: String,
        cleanOld: String?,
    ): String? {
        val normalizedFolder = trimTrailingSeparators(folder).replace('\\', '/')
        val sep = preferredSeparator(cleanNew)

        if (cleanOld != null) {
            val normalizedOld = cleanOld.replace('\\', '/')
            if (normalizedFolder.equals(normalizedOld, ignoreCase = true)) {
                return cleanNew
            }
            if (normalizedFolder.startsWith("$normalizedOld/", ignoreCase = true)) {
                val suffix = normalizedFolder.substring(normalizedOld.length + 1)
                return "$cleanNew$sep${suffix.replace('/', sep)}"
            }
            return null
        }

        val normalizedNew = cleanNew.replace('\\', '/')
        if (normalizedFolder.equals(normalizedNew, ignoreCase = true) ||
            normalizedFolder.startsWith("$normalizedNew/", ignoreCase = true)
        ) {
            return null
        }
        val marker = findMagPlaySegmentEnd(normalizedFolder) ?: return null
        val suffix = normalizedFolder.substring(marker).trimStart('/')
        return if (suffix.isEmpty()) cleanNew else "$cleanNew$sep${suffix.replace('/', sep)}"
    }

    private fun extractSubFolderAfterMagPlay(path: String): String? {
        val normalized = path.replace('\\', '/')
        val end = findMagPlaySegmentEnd(normalized) ?: return null
        return normalized.substring(end).trim('/').takeIf { it.isNotEmpty() }
    }

    private fun findMagPlaySegmentEnd(normalizedPath: String): Int? {
        val lower = normalizedPath.lowercase()
        val token = "/magplay"
        var idx = lower.lastIndexOf(token)
        while (idx >= 0) {
            val after = idx + token.length
            if (after == lower.length || lower[after] == '/') {
                return after
            }
            idx = lower.lastIndexOf(token, idx - 1)
        }
        return null
    }

    private fun trimTrailingSeparators(path: String): String =
        path.trim().trimEnd('/', '\\')

    private fun preferredSeparator(path: String): Char =
        if (path.contains('\\') && !path.contains('/')) '\\' else '/'
}
