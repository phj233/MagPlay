package top.phj233.magplay.data

/**
 * 平台本地存储路径与基础文件读写抽象，避免共享模块依赖特定平台 API。
 */
expect object PlatformStorage {
    fun appDataDir(): String
    fun defaultDownloadDir(): String
    /** 确保目录存在，若未以 MagPlay 结尾则自动创建 MagPlay 子目录。 */
    fun ensureMagPlayDir(path: String): String
    /** 将旧目录中的文件迁移到新目录，返回迁移的文件数量。 */
    fun migrateDirectory(oldDir: String, newDir: String): Result<Int>
    fun directoryExists(path: String): Boolean
    fun readFileText(path: String): String?
    fun writeFileText(path: String, content: String)
    /** 在候选根目录中删除任务对应的文件与空子目录，并校验是否存在未删除残留。 */
    fun deleteTorrentFiles(
        baseDirs: List<String>,
        relativePaths: List<String>,
        protectedRootDir: String,
    ): Result<Int>
    fun readText(fileName: String): String?
    fun writeText(fileName: String, content: String)
    fun currentEpochMs(): Long
}
