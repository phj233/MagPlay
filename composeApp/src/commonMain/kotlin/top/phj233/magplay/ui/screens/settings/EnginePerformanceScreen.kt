package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Slider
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

/**
 * 二级页面：librqbit 并发与性能参数调节。
 * 区分「重启引擎生效」的结构性并发参数与「即时热生效」的传输限速参数，提供一键预设与待重启提醒。
 */
@Composable
fun EnginePerformanceScreen(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    appliedConfig: EnginePerformanceConfig?,
    engineRunning: Boolean,
    isRestarting: Boolean,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
    onRestartEngine: () -> Unit,
    onReset: () -> Unit,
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
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "限速零中断生效；空队列时并发参数自动热重载，有活跃任务时可手动重启以免断流。",
                                style = MiuixTheme.textStyles.footnote2,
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
                    trailing = { StatusTag(text = "PEX 常开", color = accent) },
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
                        title = "仅使用 IPv4",
                        summary = "当 IPv6 线路异常导致节点大量超时时可开启",
                        checked = config.ipv4Only,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onUpdate(false) { it.copy(presetIndex = 4, ipv4Only = enabled) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    ConcurrencySliderRow(
                        title = "节点连接超时",
                        summary = "弱网下调小可更快淘汰死节点，把连接槽留给快节点",
                        valueText = "${config.connectTimeoutSec} 秒",
                        value = config.connectTimeoutSec.toFloat(),
                        valueRange = 3f..20f,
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
                            style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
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

        // 客户端身份标识（默认 rqbit 9.1.0，可切换常见客户端名与 Peer ID）
        item {
            EngineClientIdentitySection(
                isDark = isDark,
                config = config,
                accent = accent,
                pageBackdrop = pageBackdrop,
                onUpdate = onUpdate,
            )
        }

        // IP 过滤列表（对接 librqbit blocklist_url / allowlist_url）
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
                    trailing = { StatusTag(text = "空队列热重载", color = accent) },
                )
                GlassGroup(isDark = isDark) {
                    ConcurrencySliderRow(
                        title = "最大并发节点数 (Peer Limit)",
                        summary = "单任务同时连接的节点上限，热门资源调高可提升速度",
                        valueText = "${config.peerLimit} 个",
                        value = config.peerLimit.toFloat(),
                        valueRange = 16f..256f,
                        step = 8,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, peerLimit = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    ConcurrencySliderRow(
                        title = "单节点请求窗口",
                        summary = "单 Peer 流水线并发请求数，越小边下边播 Seek 越快",
                        valueText = "${config.maxRequestWindow}",
                        value = config.maxRequestWindow.toFloat(),
                        valueRange = 16f..512f,
                        step = 16,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, maxRequestWindow = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    ConcurrencySliderRow(
                        title = "并发初始化任务数",
                        summary = "同时解析元数据与校验本地分片的任务上限",
                        valueText = "${config.concurrentInitLimit} 个",
                        value = config.concurrentInitLimit.toFloat(),
                        valueRange = 1f..16f,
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
                    trailing = { StatusTag(text = "空队列热重载", color = accent) },
                )
                GlassGroup(isDark = isDark) {
                    ConcurrencySliderRow(
                        title = "Tokio 网络工作线程",
                        summary = "0 为自动按设备 CPU 核心数分配异步 I/O 线程",
                        valueText = if (config.tokioWorkerThreads == 0) "自动" else "${config.tokioWorkerThreads} 线程",
                        value = config.tokioWorkerThreads.toFloat(),
                        valueRange = 0f..16f,
                        step = 1,
                        accent = accent,
                        onValueChange = { next ->
                            onUpdate(false) { it.copy(presetIndex = 4, tokioWorkerThreads = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    ConcurrencySliderRow(
                        title = "磁盘读写与校验线程",
                        summary = "0 为引擎默认，高带宽 NVMe/UFS 可适当调大",
                        valueText = if (config.blockingWorkerThreads == 0) "默认" else "${config.blockingWorkerThreads} 线程",
                        value = config.blockingWorkerThreads.toFloat(),
                        valueRange = 0f..32f,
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
                    trailing = { StatusTag(text = "即时生效", color = MagPlayPalette.success(isDark)) },
                )
                GlassGroup(isDark = isDark) {
                    ConcurrencySliderRow(
                        title = "全局下载限速",
                        summary = "0 为不限速，可避免占满家庭局域网带宽",
                        valueText = formatLimitKBps(config.downloadLimitKBps),
                        value = config.downloadLimitKBps.toFloat(),
                        valueRange = 0f..51200f,
                        step = 512,
                        accent = MagPlayPalette.success(isDark),
                        onValueChange = { next ->
                            onUpdate(true) { it.copy(downloadLimitKBps = next) }
                        },
                    )
                    GlassInsetDivider(isDark)
                    ConcurrencySliderRow(
                        title = "全局上传限速",
                        summary = "0 为不限速，适当保留上传有助于换取更高下载速度",
                        valueText = formatLimitKBps(config.uploadLimitKBps),
                        value = config.uploadLimitKBps.toFloat(),
                        valueRange = 0f..20480f,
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

@Composable
internal fun StatusTag(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = color,
        )
    }
}

@Composable
private fun ConcurrencySliderRow(
    title: String,
    summary: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                color = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
            )
        }
        Text(
            text = summary,
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Slider(
            value = value,
            valueRange = valueRange,
            onValueChange = { raw ->
                val snapped = ((raw / step).roundToInt() * step)
                    .coerceIn(valueRange.start.toInt(), valueRange.endInclusive.toInt())
                if (snapped != value.roundToInt()) {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onValueChange(snapped)
                }
            },
        )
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
