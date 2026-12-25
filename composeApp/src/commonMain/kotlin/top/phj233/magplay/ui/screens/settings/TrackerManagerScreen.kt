package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 二级页面：Tracker 管理（汇总统计、批量添加、同步推荐列表与分组启停）。
 */
@Composable
fun TrackerManagerScreen(
    isDark: Boolean,
    trackers: List<TrackerEntry>,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onAddTrackers: (String) -> Unit,
    onToggleTracker: (String) -> Unit,
    onRemoveTracker: (String) -> Unit,
    onFetchBestTrackers: () -> Unit,
    onResetTrackers: () -> Unit,
) {
    var showAddSheet by remember { mutableStateOf(false) }
    val enabledCount = trackers.count { it.enabled }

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
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassKeyValueRow(
                        label = "已启用 Tracker",
                        value = "$enabledCount / ${trackers.size}",
                        valueColor = MagPlayPalette.accent(isDark),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrimaryGlassButton(
                            text = "批量添加",
                            isDark = isDark,
                            onClick = { showAddSheet = true },
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryGlassButton(
                            text = "同步推荐",
                            isDark = isDark,
                            onClick = onFetchBestTrackers,
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryGlassButton(
                            text = "重置",
                            isDark = isDark,
                            onClick = onResetTrackers,
                            modifier = Modifier.weight(0.75f),
                        )
                    }
                }
            }
        }

        if (trackers.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Refresh.toImageVector(),
                    title = "暂无 Tracker",
                    description = "可手动批量添加或点击同步推荐拉取公共 best.txt。",
                    isDark = isDark,
                    actionText = "同步推荐",
                    onAction = onFetchBestTrackers,
                )
            }
        } else {
            item { GlassSectionHeader(title = "Tracker 列表") }
            item {
                GlassGroup(isDark = isDark) {
                    trackers.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.url,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                                color = if (entry.enabled) {
                                    MiuixTheme.colorScheme.onBackground
                                } else {
                                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = entry.enabled,
                                onCheckedChange = { onToggleTracker(entry.url) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            GlassIconButton(
                                onClick = { onRemoveTracker(entry.url) },
                                backdrop = backdrop,
                                size = 38.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除 Tracker",
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (idx < trackers.lastIndex) {
                            GlassInsetDivider(isDark)
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val trackerState = rememberTextFieldState()
        GlassBottomSheet(
            show = true,
            backdrop = pageBackdrop,
            title = "批量添加 Tracker",
            onDismissRequest = { showAddSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TranslucentGlassInput(
                    state = trackerState,
                    label = "每行一个 udp:// 或 http(s):// 地址",
                    isDark = isDark,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryGlassButton(
                        text = "取消",
                        isDark = isDark,
                        onClick = { showAddSheet = false },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryGlassButton(
                        text = "添加并去重",
                        isDark = isDark,
                        onClick = {
                            onAddTrackers(trackerState.text.toString())
                            trackerState.clearText()
                            showAddSheet = false
                        },
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
        }
    }
}
