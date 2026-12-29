package top.phj233.magplay.engine

import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.model.PeerInfo
import top.phj233.magplay.model.PieceMap
import top.phj233.magplay.model.ReannounceReport

/**
 * 跨平台磁力引擎抽象，统一封装元数据解析、下载管理、边下边播与手动汇报 Tracker。
 */
interface TorrentEngine {
    val streamBaseUrl: String?

    suspend fun ensureStarted(
        downloadDir: String,
        trackers: List<String>,
        config: EnginePerformanceConfig = EnginePerformanceConfig(),
    ): Result<Int>
    suspend fun updateRateLimits(downloadLimitKBps: Int, uploadLimitKBps: Int)
    suspend fun stop()

    suspend fun parseMagnet(magnetLink: String, extraTrackers: List<String>): Result<MagnetInfo>
    suspend fun startStream(
        magnetLink: String,
        fileIndex: Int,
        extraTrackers: List<String>,
    ): Result<Pair<DownloadTask, String>>

    suspend fun startDownload(
        magnetLink: String,
        fileIndices: List<Int>,
        extraTrackers: List<String>,
    ): Result<DownloadTask>

    suspend fun listTasks(): Result<List<DownloadTask>>
    suspend fun getTask(idOrHash: String): Result<DownloadTask>
    suspend fun pauseTask(idOrHash: String): Result<Unit>
    suspend fun resumeTask(idOrHash: String): Result<Unit>
    suspend fun deleteTask(idOrHash: String, deleteFiles: Boolean): Result<Unit>

    /**
     * 查询当前活跃连接的节点（Peer）详情，类似 qBittorrent 用户面板。
     */
    suspend fun getLivePeers(idOrHash: String): Result<List<PeerInfo>>

    /**
     * 读取分片拥有位图（MSB-first），用于绘制分片下载占比与分布条。
     */
    suspend fun getPieceMap(idOrHash: String): Result<PieceMap>

    /**
     * 非破坏性并发探测各 Tracker 的真实可用状态与返回节点数，不影响当前下载/播放任务。
     */
    suspend fun probeTrackers(infoHash: String, trackers: List<String>): Result<ReannounceReport>

    /**
     * 向指定或全局 Tracker 手动重新汇报，返回汇报统计结果。
     */
    suspend fun reannounce(infoHash: String, trackers: List<String>): Result<ReannounceReport>

    /**
     * 上报播放器 UI 实时状态给内置 MCP 调试服务（`/debug/player_state`），默认空实现。
     */
    suspend fun reportPlayerState(stateJson: String) {}

    /**
     * 双向同步应用设置快照给内置 MCP 服务（`/debug/app_settings`），
     * 返回服务端待应用的 patch JSON 数组字符串（无待办时返回 null）。
     */
    suspend fun syncAppSettings(settingsJson: String): String? = null

    fun streamUrlFor(idOrHash: String, fileIndex: Int): String
}
