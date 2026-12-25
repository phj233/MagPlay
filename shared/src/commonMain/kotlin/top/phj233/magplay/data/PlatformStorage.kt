package top.phj233.magplay.data

/**
 * 平台本地存储路径与基础文件读写抽象，避免共享模块依赖特定平台 API。
 */
expect object PlatformStorage {
    fun appDataDir(): String
    fun defaultDownloadDir(): String
    fun readText(fileName: String): String?
    fun writeText(fileName: String, content: String)
    fun currentEpochMs(): Long
}
