package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassIntSliderRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 二级页面：libtorrent 并发与性能参数调节。
 * 区分「重启引擎生效」的结构性并发参数与「即时热生效」的传输限速参数，提供一键预设与待重启提醒。
 */
@Composable
fun EnginePerformanceScreen(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    appliedConfig: EnginePerformanceConfig?,
    engineRunning: Boolean,
    streamBaseUrl: String? = null,
    isRestarting: Boolean,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
    onRestartEngine: () -> Unit,
    onReset: () -> Unit,
    onNotify: (String) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val accent = MagPlayPalette.accent(isDark)
    val needsRestart = engineRunning && appliedConfig != null && !config.hasSameRuntimeTopology(appliedConfig)
    val portState = rememberTextFieldState(initialText = if (config.listenPort > 0) config.listenPort.toString() else "")
    LaunchedEffect(config.listenPort) {
        val expected = if (config.listenPort > 0) config.listenPort.toString() else ""
        if (portState.text.toString() != expected) {
            portState.setTextAndPlaceCursorAtEnd(expected)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic()
            .imePadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 状态摘要 + 存在未生效并发改动时的快捷重启入口
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PreferenceIcon(
                            icon = MiuixIcons.Symbol.Tune.toImageVector(),
                            tint = if (needsRestart) MagPlayPalette.warning(isDark) else accent,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isRestarting -> "正在热更新引擎…"
                                    needsRestart -> "参数已修改 · 待重启应用"
                                    engineRunning -> "引擎运行中 · 参数已实时同步"
                                    else -> "引擎待机 · 下次启动自动应用"
                                },
                                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "限速零中断生效；空队列时并发参数自动热重载，有活跃任务时可手动重启以免断流。",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    if (needsRestart) {
                        PrimaryGlassButton(
                            text = if (isRestarting) "正在重启…" else "重启引擎应用新参数",
                            icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                            isDark = isDark,
                            enabled = !isRestarting,
                            onClick = onRestartEngine,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 一键场景预设（使用官方 GlassDropdownPreference，避免多标签宽度不足被截断为省略号）
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                GlassDropdownPreference(
                    title = "场景预设",
                    items = EnginePerformanceConfig.presetNames,
                    selectedIndex = config.presetIndex.coerceIn(0, EnginePerformanceConfig.presetNames.lastIndex),
                    backdrop = pageBackdrop,
                    startAction = {
                        PreferenceIcon(
                            icon = MiuixIcons.Symbol.Layers.toImageVector(),
                            tint = accent,
                        )
                    },
                    onSelectedIndexChange = { idx ->
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onUpdate(false) { EnginePerformanceConfig.fromPreset(idx, it) }
                    },
                )
            }
        }

        // P2P 发现与传输协议（默认全开，空队列热重载）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(
                    title = "P2P 发现与协议",
                    trailing = { GlassBadge(text = "PEX 常开", tint = accent) },
                )
                GlassGroup(isDark = isDark) {
                    SwitchPreference(
                        title = "DHT 分布式网络 (BEP-5)",
                        summary = "无 Tracker 也能发现节点，已启用路由表持久化与 6 引导节点",
                        checked = config.enableDht,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableDht = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "uTP 传输协议 (BEP-29)",
                        summary = "穿透 NAT 并连接更多 qBittorrent / 移动端节点",
                        checked = config.enableUtp,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableUtp = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "UPnP 自动端口映射",
                        summary = "自动向家用路由器申请端口转发，提升入站连接速度",
                        checked = config.enableUpnp,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableUpnp = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "NAT-PMP / PCP 映射",
                        summary = "适配 OpenWrt / Apple 等支持 NAT-PMP/PCP 的路由器",
                        checked = config.enableNatPmp,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableNatPmp = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "MSE/PE 协议加密",
                        summary = "优先使用加密握手减少明文 BT 干扰（OpenSSL 构建下生效）",
                        checked = config.enableEncryption,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableEncryption = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "WebTorrent（wss / WebRTC）",
                        summary = "连接网页端与 WebRTC 节点扩充冷门源（libtorrent 2.1 + OpenSSL 生效）",
                        checked = config.enableWebtorrent,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableWebtorrent = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "DHT 活跃探测与扩展路由表",
                        summary = "加速冷门种子节点发现（BEP 5/32/42），略增少量后台流量",
                        checked = config.enableDhtAggressive,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableDhtAggressive = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "LSD 局域网发现 (BEP-14)",
                        summary = "同一 Wi-Fi / 局域网内零外网带宽高速互传",
                        checked = config.enableLsd,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableLsd = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "反吸血客户端拦截",
                        summary = "按客户端/Peer ID（Gopeed、迅雷等）与零回传行为自动临时封禁，避免挤占带宽",
                        checked = config.enableAntiLeech,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, enableAntiLeech = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    SwitchPreference(
                        title = "仅使用 IPv4",
                        summary = "当 IPv6 线路异常导致节点大量超时时可开启",
                        checked = config.ipv4Only,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, ipv4Only = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "节点连接超时",
                        summary = "弱网下调小可更快淘汰死节点，把连接槽留给快节点",
                        valueText = "${config.connectTimeoutSec} 秒",
                        value = config.connectTimeoutSec,
                        valueRange = 3..20,
                        step = 1,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, connectTimeoutSec = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "监听端口（留空或 0 为随机）",
                            style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TranslucentGlassInput(
                                state = portState,
                                label = "1024 - 65535",
                                isDark = isDark,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                modifier = Modifier.weight(1f),
                            )
                            SecondaryGlassButton(
                                text = "应用",
                                isDark = isDark,
                                onClick = {
                                    val parsed = portState.text.toString().trim().toIntOrNull() ?: 0
                                    val safePort = if (parsed in 1024..65535) parsed else 0
                                    portState.setTextAndPlaceCursorAtEnd(if (safePort > 0) safePort.toString() else "")
                                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                    onUpdate(false) { it.copy(presetIndex = 4, listenPort = safePort) }
                                },
                            )
                        }
                    }
                }
            }
        }

        // 客户端身份标识（默认 MagPlay 0.4.0，可切换常见客户端名与 Peer ID）
        item {
            EngineClientIdentitySection(
                isDark = isDark,
                config = config,
                accent = accent,
                pageBackdrop = pageBackdrop,
                onUpdate = onUpdate,
            )
        }

        // IP 过滤列表（对接 libtorrent blocklist_url / allowlist_url）
        item {
            EngineIpFilterSection(
                isDark = isDark,
                config = config,
                accent = accent,
                onUpdate = onUpdate,
            )
        }

        // 并发连接参数（重启生效）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(
                    title = "并发连接",
                    trailing = { GlassBadge(text = "空队列热重载", tint = accent) },
                )
                GlassGroup(isDark = isDark) {
                    GlassIntSliderRow(
                        title = "最大并发节点数 (Peer Limit)",
                        summary = "单任务同时连接的节点上限，热门资源调高可提升速度",
                        valueText = "${config.peerLimit} 个",
                        value = config.peerLimit,
                        valueRange = 16..256,
                        step = 8,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, peerLimit = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "单节点请求窗口",
                        summary = "单 Peer 流水线并发请求数，越小边下边播 Seek 越快",
                        valueText = "${config.maxRequestWindow}",
                        value = config.maxRequestWindow,
                        valueRange = 16..512,
                        step = 16,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, maxRequestWindow = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "并发初始化任务数",
                        summary = "同时解析元数据与校验本地分片的任务上限",
                        valueText = "${config.concurrentInitLimit} 个",
                        value = config.concurrentInitLimit,
                        valueRange = 1..16,
                        step = 1,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, concurrentInitLimit = next) }
                        },
                    )
                }
            }
        }

        // 多线程调度（重启生效）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(
                    title = "多线程调度",
                    trailing = { GlassBadge(text = "空队列热重载", tint = accent) },
                )
                GlassGroup(isDark = isDark) {
                    GlassIntSliderRow(
                        title = "磁盘读写与校验线程",
                        summary = "0 为引擎默认（映射 libtorrent aio_threads），高带宽 UFS/NVMe 可调大",
                        valueText = if (config.blockingWorkerThreads == 0) "默认" else "${config.blockingWorkerThreads} 线程",
                        value = config.blockingWorkerThreads,
                        valueRange = 0..32,
                        step = 2,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, blockingWorkerThreads = next) }
                        },
                    )
                }
            }
        }

        // 传输限速（即时热生效）
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(
                    title = "传输限速",
                    trailing = { GlassBadge(text = "即时生效", tint = MagPlayPalette.success(isDark)) },
                )
                GlassGroup(isDark = isDark) {
                    GlassIntSliderRow(
                        title = "全局下载限速",
                        summary = "0 为不限速，可避免占满家庭局域网带宽",
                        valueText = formatLimitKBps(config.downloadLimitKBps),
                        value = config.downloadLimitKBps,
                        valueRange = 0..51200,
                        step = 512,
                        accent = MagPlayPalette.success(isDark),
                        onValueChange = { next ->
                            onUpdate(true) { it.copy(downloadLimitKBps = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    GlassIntSliderRow(
                        title = "全局上传限速",
                        summary = "0 为不限速，适当保留上传有助于换取更高下载速度",
                        valueText = formatLimitKBps(config.uploadLimitKBps),
                        value = config.uploadLimitKBps,
                        valueRange = 0..20480,
                        step = 256,
                        accent = MagPlayPalette.success(isDark),
                        onValueChange = { next ->
                            onUpdate(true) { it.copy(uploadLimitKBps = next) }
                        },
                    )
                }
            }
        }

        item {
            EngineNetworkDiagSection(
                isDark = isDark,
                accent = accent,
            )
        }

        item {
            EngineMcpSection(
                isDark = isDark,
                config = config,
                streamBaseUrl = streamBaseUrl,
                accent = accent,
                onUpdate = onUpdate,
                onNotify = onNotify,
            )
        }

        item {
            SecondaryGlassButton(
                text = "恢复默认并发参数",
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatLimitKBps(kbps: Int): String = when {
    kbps <= 0 -> "不限速"
    kbps >= 1024 -> {
        val mb = ((kbps / 1024.0) * 10.0).roundToInt() / 10.0
        "$mb MB/s"
    }
    else -> "$kbps KB/s"
}
