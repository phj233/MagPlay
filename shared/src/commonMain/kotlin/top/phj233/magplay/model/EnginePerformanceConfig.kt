package top.phj233.magplay.model

import kotlinx.serialization.Serializable

/**
 * libtorrent 引擎并发与传输限速参数（限速支持热生效，并发结构参数重启引擎后生效）。
 */
@Serializable
data class EnginePerformanceConfig(
    /** 0 = 均衡, 1 = 极速, 2 = 边播, 3 = 省电, 4 = 自定义 */
    val presetIndex: Int = 0,
    /** 单任务最大并发连接 Peer 数（0 = 引擎默认，16..256） */
    val peerLimit: Int = 128,
    /** 单 Peer 最大流水线请求窗口（16..512；越小 Seek 越快响应新分片，默认 64 兼顾边播与吞吐） */
    val maxRequestWindow: Int = 64,
    /** 保留兼容字段（libtorrent 引擎自动管理网络 I/O 线程） */
    val tokioWorkerThreads: Int = 0,
    /** 磁盘读写与校验线程池大小（0 = 引擎默认，映射到 libtorrent aio_threads） */
    val blockingWorkerThreads: Int = 0,
    /** 并发校验任务上限（1..16，映射到 libtorrent active_checking） */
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
    /** 启用 NAT-PMP / PCP 端口映射（与 UPnP 独立，适配 Apple/OpenWrt 路由） */
    val enableNatPmp: Boolean = true,
    /** 启用 MSE/PE 协议流加密/混淆（OpenSSL 构建下默认开启） */
    val enableEncryption: Boolean = true,
    /** 启用 WebTorrent（wss:// Tracker 与 WebRTC 节点，libtorrent 2.1 + OpenSSL 构建下生效） */
    val enableWebtorrent: Boolean = true,
    /** 启用 DHT 活跃探测与扩展路由表（BEP 5/32/42），加速冷门节点发现 */
    val enableDhtAggressive: Boolean = true,
    /** 启用按客户端名称/Peer ID 与零回传行为的反吸血拦截（默认开启，做种阶段跳过行为拦截） */
    val enableAntiLeech: Boolean = true,
    /** 启用内置 MCP 调试服务（仅监听 127.0.0.1，供外部/本机 Agent 调试查询） */
    val enableMcpServer: Boolean = true,
    /** 仅使用 IPv4（当 IPv6 网络质量差引发超时时可开启） */
    val ipv4Only: Boolean = false,
    /** 固定监听端口（0 = 自动随机，1024..65535 便于路由器手动映射） */
    val listenPort: Int = 0,
    /** 节点连接超时（秒，3..20，越小越快淘汰死节点） */
    val connectTimeoutSec: Int = 10,
    /** 汇报给 Tracker/节点的客户端身份预设：0=默认(MagPlay), 1=qBittorrent, 2=Transmission, 3=BitComet, 4=Deluge, 5=自定义 */
    val clientPresetIndex: Int = 0,
    /** 自定义客户端名称（仅 clientPresetIndex == 5 时生效） */
    val customClientName: String = "",
    /** IP 黑名单订阅 URL（支持 P2P / CIDR / .gz，留空关闭） */
    val blocklistUrl: String = "",
    /** IP 白名单订阅 URL（可选，非空时仅允许命中范围的节点连接） */
    val allowlistUrl: String = "",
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
            enableNatPmp == other.enableNatPmp &&
            enableEncryption == other.enableEncryption &&
            enableWebtorrent == other.enableWebtorrent &&
            enableDhtAggressive == other.enableDhtAggressive &&
            enableAntiLeech == other.enableAntiLeech &&
            enableMcpServer == other.enableMcpServer &&
            ipv4Only == other.ipv4Only &&
            listenPort == other.listenPort &&
            connectTimeoutSec == other.connectTimeoutSec &&
            clientPresetIndex == other.clientPresetIndex &&
            customClientName == other.customClientName &&
            blocklistUrl == other.blocklistUrl &&
            allowlistUrl == other.allowlistUrl

    /**
     * 解析发送给 Tracker/Peer 的客户端名与 Azureus 风格 8 字节 Peer ID 前缀。
     */
    fun resolveClientIdentity(): Pair<String?, String?> = when (clientPresetIndex) {
        1 -> "qBittorrent/5.0.4" to "-qB5040-"
        2 -> "Transmission/4.0.6" to "-TR4060-"
        3 -> "BitComet/2.09" to "-BC0209-"
        4 -> "Deluge/2.1.1" to "-DE211s-"
        5 -> customClientName.trim().takeIf { it.isNotEmpty() } to null
        else -> null to null
    }

    companion object {
        val presetNames: List<String> = listOf("均衡（默认）", "极速下载", "边播低延迟", "省电轻量", "自定义")
        val clientPresetNames: List<String> = listOf(
            "MagPlay 0.5.0（默认）",
            "qBittorrent/5.0.4",
            "Transmission/4.0.6",
            "BitComet/2.09",
            "Deluge/2.1.1",
            "自定义",
        )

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
                    peerLimit = 192,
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
                    maxRequestWindow = 64,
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
