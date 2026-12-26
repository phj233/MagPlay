package top.phj233.magplay.ui.screens.parse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassKeyValueRow
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.platform.rememberClipboardWriter
import top.phj233.magplay.ui.state.MagnetUiState
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Error1
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Video
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ParseScreen(
    isDark: Boolean,
    uiState: MagnetUiState,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onRetry: () -> Unit,
    onReannounce: (String) -> Unit,
    onStreamFile: (MagnetInfo, Int) -> Unit,
    onDownloadFile: (MagnetInfo, Int?) -> Unit,
    onNotify: (String) -> Unit,
) {
    val writeClipboard = rememberClipboardWriter()
    var filterIndex by remember { mutableIntStateOf(0) }
    val accent = MagPlayPalette.accent(isDark)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .scrollEndHaptic(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            uiState.isParsing -> {
                item {
                    GlassGroup(
                        isDark = isDark,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 40.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            InfiniteProgressIndicator()
                            Text(
                                text = "正在获取种子元数据…",
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "正在通过 DHT 与已启用 Tracker 联系节点",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            uiState.error != null -> {
                item {
                    GlassEmptyState(
                        icon = MiuixIcons.Symbol.Error1.toImageVector(),
                        title = "解析失败",
                        description = uiState.error,
                        isDark = isDark,
                        actionText = "重试解析",
                        onAction = onRetry,
                    )
                }
            }

            uiState.parsedInfo == null -> {
                item {
                    GlassEmptyState(
                        icon = MiuixIcons.Symbol.Search.toImageVector(),
                        title = "等待解析",
                        description = "返回解析页输入或粘贴磁力链接即可查看文件列表。",
                        isDark = isDark,
                    )
                }
            }

            else -> {
                val info = uiState.parsedInfo
                val isManaged = info.infoHash.lowercase() in uiState.managedHashes
                val videoCount = info.files.count { it.isVideo }
                val visibleFiles = if (filterIndex == 1) info.files.filter { it.isVideo } else info.files

                item {
                    GlassGroup(
                        isDark = isDark,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = info.name,
                                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            GlassKeyValueRow("总大小", FormatUtils.formatBytes(info.totalSize))
                            GlassKeyValueRow("文件数量", "${info.files.size} 个（视频 $videoCount 个）")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "InfoHash",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Row(
                                    modifier = Modifier
                                        .clickable {
                                            writeClipboard(info.infoHash)
                                            onNotify("已复制 InfoHash")
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = info.infoHash.take(16) + "…",
                                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                        color = accent,
                                    )
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Copy.toImageVector(),
                                        contentDescription = "复制 InfoHash",
                                        tint = accent,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            uiState.reannounceReport?.let { report ->
                                GlassKeyValueRow(
                                    label = "汇报结果",
                                    value = "${report.trackersSucceeded}/${report.trackersChecked} · ${report.peersFound} Peers",
                                    valueColor = MagPlayPalette.success(isDark),
                                )
                            }
                            if (!isManaged) {
                                Text(
                                    text = "点击任意视频播放或加入下载后，可手动重新汇报 Tracker",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                val firstVideo = info.files.firstOrNull { it.isVideo }
                                if (firstVideo != null) {
                                    PrimaryGlassButton(
                                        text = "边下边播",
                                        icon = MiuixIcons.Symbol.Play.toImageVector(),
                                        isDark = isDark,
                                        onClick = { onStreamFile(info, firstVideo.index) },
                                        modifier = Modifier.weight(1.3f),
                                    )
                                }
                                SecondaryGlassButton(
                                    text = "全部下载",
                                    isDark = isDark,
                                    onClick = { onDownloadFile(info, null) },
                                    modifier = Modifier.weight(1f),
                                )
                                if (isManaged) {
                                    MagPlayGlassIconButton(
                                        isDark = isDark,
                                        backdrop = backdrop,
                                        onClick = { onReannounce(info.infoHash) },
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                            contentDescription = "重新汇报 Tracker",
                                            tint = accent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (videoCount > 0 && videoCount < info.files.size) {
                    item {
                        MagPlayGlassSegmentedTabRow(
                            tabs = listOf("全部 (${info.files.size})", "视频 ($videoCount)"),
                            selectedIndex = filterIndex,
                            onSelect = { filterIndex = it },
                            isDark = isDark,
                            backdrop = backdrop,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item {
                    GlassSectionHeader(title = "文件列表")
                }

                item {
                    GlassGroup(isDark = isDark) {
                        visibleFiles.forEachIndexed { idx, file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (file.isVideo) {
                                            onStreamFile(info, file.index)
                                        } else {
                                            onDownloadFile(info, file.index)
                                        }
                                    }
                                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = file.name,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = if (file.isVideo) {
                                            "${FormatUtils.formatBytes(file.size)} · 支持边下边播"
                                        } else {
                                            FormatUtils.formatBytes(file.size)
                                        },
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = if (file.isVideo) accent else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                MagPlayGlassIconButton(
                                    isDark = isDark,
                                    backdrop = backdrop,
                                    size = 38.dp,
                                    onClick = { onDownloadFile(info, file.index) },
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                        contentDescription = "下载",
                                        tint = MiuixTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (file.isVideo) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    MagPlayGlassIconButton(
                                        isDark = isDark,
                                        backdrop = backdrop,
                                        size = 38.dp,
                                        onClick = { onStreamFile(info, file.index) },
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Video.toImageVector(),
                                            contentDescription = "边下边播",
                                            tint = accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (idx < visibleFiles.lastIndex) {
                                GlassInsetDivider(isDark)
                            }
                        }
                    }
                }
            }
        }
    }
}
