package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassIntSliderRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_apply
import top.phj233.magplay.generated.resources.engine_anti_leech_summary
import top.phj233.magplay.generated.resources.engine_anti_leech_title
import top.phj233.magplay.generated.resources.engine_badge_pex_on
import top.phj233.magplay.generated.resources.engine_connect_timeout_summary
import top.phj233.magplay.generated.resources.engine_connect_timeout_title
import top.phj233.magplay.generated.resources.engine_dht_aggressive_summary
import top.phj233.magplay.generated.resources.engine_dht_aggressive_title
import top.phj233.magplay.generated.resources.engine_dht_summary
import top.phj233.magplay.generated.resources.engine_dht_title
import top.phj233.magplay.generated.resources.engine_encryption_summary
import top.phj233.magplay.generated.resources.engine_encryption_title
import top.phj233.magplay.generated.resources.engine_ipv4_only_summary
import top.phj233.magplay.generated.resources.engine_ipv4_only_title
import top.phj233.magplay.generated.resources.engine_listen_port_title
import top.phj233.magplay.generated.resources.engine_lsd_summary
import top.phj233.magplay.generated.resources.engine_lsd_title
import top.phj233.magplay.generated.resources.engine_nat_pmp_summary
import top.phj233.magplay.generated.resources.engine_nat_pmp_title
import top.phj233.magplay.generated.resources.engine_protocols_section
import top.phj233.magplay.generated.resources.engine_upnp_summary
import top.phj233.magplay.generated.resources.engine_upnp_title
import top.phj233.magplay.generated.resources.engine_utp_summary
import top.phj233.magplay.generated.resources.engine_utp_title
import top.phj233.magplay.generated.resources.engine_webtorrent_summary
import top.phj233.magplay.generated.resources.engine_webtorrent_title
import top.phj233.magplay.generated.resources.player_seconds

/**
 * P2P 发现与传输协议开关分组（DHT / uTP / UPnP / NAT-PMP / MSE / WebTorrent / 反吸血 / 监听端口）。
 */
@Composable
internal fun EngineProtocolsSection(
    isDark: Boolean,
    config: EnginePerformanceConfig,
    accent: Color,
    onUpdate: (hotApplyLimits: Boolean, (EnginePerformanceConfig) -> EnginePerformanceConfig) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val portState = rememberTextFieldState(initialText = if (config.listenPort > 0) config.listenPort.toString() else "")
    LaunchedEffect(config.listenPort) {
        val expected = if (config.listenPort > 0) config.listenPort.toString() else ""
        if (portState.text.toString() != expected) {
            portState.setTextAndPlaceCursorAtEnd(expected)
        }
    }

    val toggle: ((EnginePerformanceConfig, Boolean) -> EnginePerformanceConfig) -> (Boolean) -> Unit = { transform ->
        { enabled ->
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onUpdate(false) { transform(it.copy(presetIndex = 4), enabled) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassSectionHeader(
            title = stringResource(Res.string.engine_protocols_section),
            trailing = { GlassBadge(text = stringResource(Res.string.engine_badge_pex_on), tint = accent) },
        )
        GlassGroup(isDark = isDark) {
            SwitchPreference(
                title = stringResource(Res.string.engine_dht_title),
                summary = stringResource(Res.string.engine_dht_summary),
                checked = config.enableDht,
                onCheckedChange = toggle { c, v -> c.copy(enableDht = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_utp_title),
                summary = stringResource(Res.string.engine_utp_summary),
                checked = config.enableUtp,
                onCheckedChange = toggle { c, v -> c.copy(enableUtp = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_upnp_title),
                summary = stringResource(Res.string.engine_upnp_summary),
                checked = config.enableUpnp,
                onCheckedChange = toggle { c, v -> c.copy(enableUpnp = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_nat_pmp_title),
                summary = stringResource(Res.string.engine_nat_pmp_summary),
                checked = config.enableNatPmp,
                onCheckedChange = toggle { c, v -> c.copy(enableNatPmp = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_encryption_title),
                summary = stringResource(Res.string.engine_encryption_summary),
                checked = config.enableEncryption,
                onCheckedChange = toggle { c, v -> c.copy(enableEncryption = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_webtorrent_title),
                summary = stringResource(Res.string.engine_webtorrent_summary),
                checked = config.enableWebtorrent,
                onCheckedChange = toggle { c, v -> c.copy(enableWebtorrent = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_dht_aggressive_title),
                summary = stringResource(Res.string.engine_dht_aggressive_summary),
                checked = config.enableDhtAggressive,
                onCheckedChange = toggle { c, v -> c.copy(enableDhtAggressive = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_lsd_title),
                summary = stringResource(Res.string.engine_lsd_summary),
                checked = config.enableLsd,
                onCheckedChange = toggle { c, v -> c.copy(enableLsd = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_anti_leech_title),
                summary = stringResource(Res.string.engine_anti_leech_summary),
                checked = config.enableAntiLeech,
                onCheckedChange = toggle { c, v -> c.copy(enableAntiLeech = v) },
            )
            GlassInsetDivider(isDark)
            SwitchPreference(
                title = stringResource(Res.string.engine_ipv4_only_title),
                summary = stringResource(Res.string.engine_ipv4_only_summary),
                checked = config.ipv4Only,
                onCheckedChange = toggle { c, v -> c.copy(ipv4Only = v) },
            )
            GlassInsetDivider(isDark)
            GlassIntSliderRow(
                title = stringResource(Res.string.engine_connect_timeout_title),
                summary = stringResource(Res.string.engine_connect_timeout_summary),
                valueText = stringResource(Res.string.player_seconds, config.connectTimeoutSec),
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
                    text = stringResource(Res.string.engine_listen_port_title),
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
                        text = stringResource(Res.string.common_apply),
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
