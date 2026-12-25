package top.phj233.magplay.model

import kotlinx.serialization.Serializable

/**
 * librqbit 引擎并发与传输限速参数（限速支持热生效，并发结构参数重启引擎后生效）。
 */
@Serializable
data class EnginePerformanceConfig(
    /** 0 = 均衡, 1 = 极速, 2 = 边播, 3 = 省电, 4 = 自定义 */
    val presetIndex: Int = 0,
    /** 单任务最大并发连接 Peer 数（0 = 引擎默认，16..256） */
    val peerLimit: Int = 128,
    /** 单 Peer 最大流水线请求窗口（16..512，librqbit 默认 128；越小 Seek 越快） */
    val maxRequestWindow: Int = 128,
    /** Tokio 网络工作线程数（0 = 自动按 CPU 核心数，1..16） */
    val tokioWorkerThreads: Int = 0,
    /** 阻塞磁盘/校验线程池大小（0 = 引擎默认，1..32） */
    val blockingWorkerThreads: Int = 0,
    /** 并发初始化/元数据校验任务上限（1..16，librqbit 默认 3） */
    val concurrentInitLimit: Int = 3,
    /** 全局下载限速（KB/s，0 = 不限速），支持运行时即时热生效 */
    val downloadLimitKBps: Int = 0,
    /** 全局上传限速（KB/s，0 = 不限速），支持运行时即时热生效 */
    val uploadLimitKBps: Int = 0,
    /** 启用 DHT 分布式节点发现（含路由表持久化与多引导节点） */
    val enableDht: Boolean = true,
    /** 启用 LSD 局域网节点发现（BEP-14） */
    val enableLsd: Boolean = true,
    /** 启用 uTP 协议（BEP-29）出/入站连接 */
    val enableUtp: Boolean = true,
    /** 启用 UPnP 路由器自动端口映射，提升入站可连接性 */
    val enableUpnp: Boolean = true,
    /** 仅使用 IPv4（当 IPv6 网络质量差引发超时时可开启） */
    val ipv4Only: Boolean = false,
    /** 固定监听端口（0 = 自动随机，1024..65535 便于路由器手动映射） */
    val listenPort: Int = 0,
    /** 节点连接超时（秒，3..20，越小越快淘汰死节点） */
    val connectTimeoutSec: Int = 10,
) {
    /**
     * 判断需要重启引擎才能生效的结构性并发与协议参数是否一致。
     */
    fun hasSameRuntimeTopology(other: EnginePerformanceConfig): Boolean =
        peerLimit == other.peerLimit &&
            maxRequestWindow == other.maxRequestWindow &&
            tokioWorkerThreads == other.tokioWorkerThreads &&
            blockingWorkerThreads == other.blockingWorkerThreads &&
            concurrentInitLimit == other.concurrentInitLimit &&
            enableDht == other.enableDht &&
            enableLsd == other.enableLsd &&
            enableUtp == other.enableUtp &&
            enableUpnp == other.enableUpnp &&
            ipv4Only == other.ipv4Only &&
            listenPort == other.listenPort &&
            connectTimeoutSec == other.connectTimeoutSec

    companion object {
        val presetNames: List<String> = listOf("均衡（默认）", "极速下载", "边播低延迟", "省电轻量", "自定义")

        fun fromPreset(index: Int, current: EnginePerformanceConfig = EnginePerformanceConfig()): EnginePerformanceConfig =
            when (index) {
                4 -> current.copy(presetIndex = 4)
                1 -> current.copy(
                    presetIndex = 1,
                    peerLimit = 224,
                    maxRequestWindow = 256,
                    tokioWorkerThreads = 0,
                    blockingWorkerThreads = 16,
                    concurrentInitLimit = 8,
                    enableDht = true,
                    enableLsd = true,
                    enableUtp = true,
                    enableUpnp = true,
                    connectTimeoutSec = 6,
                )
                2 -> current.copy(
                    presetIndex = 2,
                    peerLimit = 128,
                    maxRequestWindow = 64,
                    tokioWorkerThreads = 0,
                    blockingWorkerThreads = 8,
                    concurrentInitLimit = 3,
                    enableDht = true,
                    enableLsd = true,
                    enableUtp = true,
                    enableUpnp = true,
                    connectTimeoutSec = 6,
                )
                3 -> current.copy(
                    presetIndex = 3,
                    peerLimit = 48,
                    maxRequestWindow = 64,
                    tokioWorkerThreads = 2,
                    blockingWorkerThreads = 4,
                    concurrentInitLimit = 2,
                    enableDht = true,
                    enableLsd = false,
                    enableUtp = true,
                    enableUpnp = false,
                    connectTimeoutSec = 10,
                )
                else -> current.copy(
                    presetIndex = 0,
                    peerLimit = 128,
                    maxRequestWindow = 128,
                    tokioWorkerThreads = 0,
                    blockingWorkerThreads = 0,
                    concurrentInitLimit = 3,
                    enableDht = true,
                    enableLsd = true,
                    enableUtp = true,
                    enableUpnp = true,
                    ipv4Only = false,
                    listenPort = 0,
                    connectTimeoutSec = 10,
                )
            }
    }
}
