package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.engine_preset_balanced
import top.phj233.magplay.generated.resources.engine_preset_battery
import top.phj233.magplay.generated.resources.engine_preset_custom
import top.phj233.magplay.generated.resources.engine_preset_speed
import top.phj233.magplay.generated.resources.engine_preset_streaming
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.PreferenceIcon
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.phj233.magplay.generated.resources.engine_preset_title
import top.phj233.magplay.generated.resources.engine_reset_button
import top.phj233.magplay.generated.resources.engine_restart_button
import top.phj233.magplay.generated.resources.engine_restarting_button
import top.phj233.magplay.generated.resources.engine_status_description
import top.phj233.magplay.generated.resources.engine_status_needs_restart
import top.phj233.magplay.generated.resources.engine_status_restarting
import top.phj233.magplay.generated.resources.engine_status_running
import top.phj233.magplay.generated.resources.engine_status_standby

/**
 * 引擎与性能设置页编排壳：各独立分区拆分为同包 Section 文件。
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
    val presetNames = listOf(
        stringResource(Res.string.engine_preset_balanced),
        stringResource(Res.string.engine_preset_speed),
        stringResource(Res.string.engine_preset_streaming),
        stringResource(Res.string.engine_preset_battery),
        stringResource(Res.string.engine_preset_custom),
    )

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
                                    isRestarting -> stringResource(Res.string.engine_status_restarting)
                                    needsRestart -> stringResource(Res.string.engine_status_needs_restart)
                                    engineRunning -> stringResource(Res.string.engine_status_running)
                                    else -> stringResource(Res.string.engine_status_standby)
                                },
                                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = stringResource(Res.string.engine_status_description),
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    if (needsRestart) {
                        PrimaryGlassButton(
                            text = if (isRestarting) stringResource(Res.string.engine_restarting_button) else stringResource(Res.string.engine_restart_button),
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

        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                GlassDropdownPreference(
                    title = stringResource(Res.string.engine_preset_title),
                    items = presetNames,
                    selectedIndex = config.presetIndex.coerceIn(0, presetNames.lastIndex),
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

        item { EngineLimitsSection(isDark = isDark, config = config, onUpdate = onUpdate) }
        item {
            EngineConcurrencyAndThreadsSection(
                isDark = isDark,
                config = config,
                accent = accent,
                onUpdate = onUpdate,
            )
        }
        item { EngineProtocolsSection(isDark = isDark, config = config, accent = accent, onUpdate = onUpdate) }
        item {
            EngineClientIdentitySection(
                isDark = isDark,
                config = config,
                accent = accent,
                pageBackdrop = pageBackdrop,
                onUpdate = onUpdate,
            )
        }
        item { EngineIpFilterSection(isDark = isDark, config = config, accent = accent, onUpdate = onUpdate) }
        item { EngineNetworkDiagSection(isDark = isDark, accent = accent) }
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
                text = stringResource(Res.string.engine_reset_button),
                icon = MiuixIcons.Symbol.Reset.toImageVector(),
                isDark = isDark,
                onClick = onReset,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
