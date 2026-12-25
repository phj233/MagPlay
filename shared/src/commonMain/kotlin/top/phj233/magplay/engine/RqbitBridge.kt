package top.phj233.magplay.engine

/**
 * 与原生 Rust librqbit 动态库/静态库交互的最小桥接层。
 */
expect object RqbitBridge {
    /** 启动内嵌 librqbit 会话与本地 HTTP Range 服务，返回监听端口。 */
    fun start(downloadDir: String, trackersJson: String, configJson: String): String

    /** 运行时热更新全局上传/下载限速（JSON）。 */
    fun updateLimits(limitsJson: String)

    /** 停止内嵌 librqbit 会话与本地 HTTP 服务。 */
    fun stop()

    /** 返回当前监听端口，未启动时返回 0。 */
    fun port(): Int

    /** 非破坏性并发探测各 Tracker 的真实可用状态与返回节点数，返回 JSON 结果。 */
    fun probeTrackers(requestJson: String): String

    /** 触发指定种子的手动 Tracker 重新汇报，返回 JSON 结果。 */
    fun reannounce(requestJson: String): String
}
