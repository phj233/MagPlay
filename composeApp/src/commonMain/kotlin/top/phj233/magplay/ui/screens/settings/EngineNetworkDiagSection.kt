package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import top.phj233.magplay.engine.TorrentBridge
import top.phj233.magplay.model.NetworkDiagReport
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.downloads_state_error_fallback
import top.phj233.magplay.generated.resources.engine_diag_badge_good
import top.phj233.magplay.generated.resources.engine_diag_badge_limited
import top.phj233.magplay.generated.resources.engine_diag_badge_on_demand
import top.phj233.magplay.generated.resources.engine_diag_done
import top.phj233.magplay.generated.resources.engine_diag_failed
import top.phj233.magplay.generated.resources.engine_diag_intro
import top.phj233.magplay.generated.resources.engine_diag_ipv4_label
import top.phj233.magplay.generated.resources.engine_diag_ipv4_private_suffix
import top.phj233.magplay.generated.resources.engine_diag_ipv4_unknown
import top.phj233.magplay.generated.resources.engine_diag_ipv6_available
import top.phj233.magplay.generated.resources.engine_diag_ipv6_label
import top.phj233.magplay.generated.resources.engine_diag_ipv6_unavailable
import top.phj233.magplay.generated.resources.engine_diag_rerun
import top.phj233.magplay.generated.resources.engine_diag_result_label
import top.phj233.magplay.generated.resources.engine_diag_running
import top.phj233.magplay.generated.resources.engine_diag_section
import top.phj233.magplay.generated.resources.engine_diag_start
import top.phj233.magplay.generated.resources.engine_diag_stun_label
import top.phj233.magplay.generated.resources.engine_diag_stun_timeout
import top.phj233.magplay.generated.resources.nat_cgnat
import top.phj233.magplay.generated.resources.nat_dual_stack
import top.phj233.magplay.generated.resources.nat_ipv4_direct
import top.phj233.magplay.generated.resources.nat_ipv6_only
import top.phj233.magplay.generated.resources.nat_stun_timeout_no_ipv6

@Serializable
private data class NativeNetworkDiagDto(
    @SerialName("has_global_ipv6") val hasGlobalIpv6: Boolean = false,
    @SerialName("local_ipv6") val localIpv6: String = "",
    @SerialName("local_ipv4") val localIpv4: String = "",
    @SerialName("is_private_ipv4") val isPrivateIpv4: Boolean = false,
    @SerialName("stun_ok") val stunOk: Boolean = false,
    @SerialName("stun_server") val stunServer: String = "",
    @SerialName("external_addr") val externalAddr: String = "",
    @SerialName("rtt_ms") val rttMs: Long = 0L,
    @SerialName("nat_code") val natCode: String = "",
    @SerialName("nat_summary") val natSummary: String = "",
)

private val diagJson = Json { ignoreUnknownKeys = true }

/**
 * 轻量网络与 NAT/IPv6 可达性诊断区块（按需触发，无后台探测或遥测上报）。
 */
@Composable
internal fun EngineNetworkDiagSection(
    isDark: Boolean,
    accent: Color,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isRunning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<NetworkDiagReport?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val diagFailedTpl = stringResource(Res.string.engine_diag_failed, "%1\$s")
    val errorFallback = stringResource(Res.string.downloads_state_error_fallback)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.engine_diag_section),
            trailing = {
                val badge = report?.let {
                    if (it.hasGlobalIpv6 || (it.stunOk && !it.isPrivateIpv4)) {
                        stringResource(Res.string.engine_diag_badge_good)
                    } else {
                        stringResource(Res.string.engine_diag_badge_limited)
                    }
                } ?: stringResource(Res.string.engine_diag_badge_on_demand)
                val tint = report?.let {
                    if (it.hasGlobalIpv6 || (it.stunOk && !it.isPrivateIpv4)) {
                        MagPlayPalette.success(isDark)
                    } else {
                        MagPlayPalette.warning(isDark)
                    }
                } ?: accent
                GlassBadge(text = badge, tint = tint)
            },
        )
        GlassGroup(
            isDark = isDark,
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val current = report
                if (current == null) {
                    Text(
                        text = errorText ?: stringResource(Res.string.engine_diag_intro),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    val localizedSummary = when (current.natCode) {
                        "stun_timeout_no_ipv6" -> stringResource(Res.string.nat_stun_timeout_no_ipv6)
                        "ipv6_only" -> stringResource(Res.string.nat_ipv6_only)
                        "ipv4_direct" -> stringResource(Res.string.nat_ipv4_direct)
                        "dual_stack_nat" -> stringResource(Res.string.nat_dual_stack)
                        "nat_cgnat" -> stringResource(Res.string.nat_cgnat)
                        else -> current.natSummary.ifBlank { stringResource(Res.string.engine_diag_done) }
                    }
                    GlassKeyValueRow(
                        label = stringResource(Res.string.engine_diag_result_label),
                        value = localizedSummary,
                        valueColor = if (current.hasGlobalIpv6 || (current.stunOk && !current.isPrivateIpv4)) {
                            MagPlayPalette.success(isDark)
                        } else {
                            MagPlayPalette.warning(isDark)
                        },
                    )
                    GlassKeyValueRow(
                        label = stringResource(Res.string.engine_diag_ipv6_label),
                        value = if (current.hasGlobalIpv6) {
                            stringResource(Res.string.engine_diag_ipv6_available, current.localIpv6)
                        } else {
                            stringResource(Res.string.engine_diag_ipv6_unavailable)
                        },
                        valueColor = if (current.hasGlobalIpv6) MagPlayPalette.success(isDark) else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    GlassKeyValueRow(
                        label = stringResource(Res.string.engine_diag_ipv4_label),
                        value = current.localIpv4.ifBlank { stringResource(Res.string.engine_diag_ipv4_unknown) } +
                            if (current.isPrivateIpv4) stringResource(Res.string.engine_diag_ipv4_private_suffix) else "",
                        valueColor = MiuixTheme.colorScheme.onBackground,
                    )
                    GlassKeyValueRow(
                        label = stringResource(Res.string.engine_diag_stun_label),
                        value = if (current.stunOk) {
                            "${current.externalAddr} (${current.rttMs} ms)"
                        } else {
                            stringResource(Res.string.engine_diag_stun_timeout)
                        },
                        valueColor = if (current.stunOk) accent else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                SecondaryGlassButton(
                    text = if (isRunning) stringResource(Res.string.engine_diag_running) else if (current == null) stringResource(Res.string.engine_diag_start) else stringResource(Res.string.engine_diag_rerun),
                    isDark = isDark,
                    enabled = !isRunning,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        isRunning = true
                        errorText = null
                        scope.launch {
                            val res = runCatching {
                                withContext(Dispatchers.Default) {
                                    val raw = TorrentBridge.diagnoseNetwork()
                                    val dto = diagJson.decodeFromString<NativeNetworkDiagDto>(raw)
                                    NetworkDiagReport(
                                        hasGlobalIpv6 = dto.hasGlobalIpv6,
                                        localIpv6 = dto.localIpv6,
                                        localIpv4 = dto.localIpv4,
                                        isPrivateIpv4 = dto.isPrivateIpv4,
                                        stunOk = dto.stunOk,
                                        stunServer = dto.stunServer,
                                        externalAddr = dto.externalAddr,
                                        rttMs = dto.rttMs,
                                        natCode = dto.natCode,
                                        natSummary = dto.natSummary,
                                    )
                                }
                            }
                            isRunning = false
                            res.onSuccess { report = it }
                                .onFailure { errorText = diagFailedTpl.replace("%1\$s", it.message ?: errorFallback) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
