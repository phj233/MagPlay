package top.phj233.magplay.ui.screens.parse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetInfo
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassStatusRow
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.ui.state.MagnetUiState
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ParseScreen(
    uiState: MagnetUiState,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onRetry: () -> Unit,
    onReannounce: (String) -> Unit,
    onStreamFile: (MagnetInfo, Int) -> Unit,
    onDownloadFile: (MagnetInfo, Int?) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            uiState.isParsing -> {
                item {
                    LiquidGlassSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            InfiniteProgressIndicator()
                            Text(
                                text = "正在通过 librqbit 获取种子元数据…",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            uiState.error != null -> {
                item {
                    LiquidGlassSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "解析失败",
                                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.error,
                            )
                            Text(
                                text = uiState.error,
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                                Text("重试解析")
                            }
                        }
                    }
                }
            }

            uiState.parsedInfo == null -> {
                item {
                    GlassEmptyState(
                        title = "等待解析",
                        description = "返回首页输入或粘贴磁力链接开始解析。",
                    )
                }
            }

            else -> {
                val info = uiState.parsedInfo
                item {
                    LiquidGlassSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = info.name,
                                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            GlassStatusRow("总大小", FormatUtils.formatBytes(info.totalSize))
                            GlassStatusRow("文件数量", "${info.files.size}")
                            GlassStatusRow("InfoHash", info.infoHash.take(16) + "…")
                            uiState.reannounceReport?.let { report ->
                                GlassStatusRow(
                                    label = "汇报结果",
                                    value = "${report.trackersSucceeded}/${report.trackersChecked} · ${report.peersFound} Peers",
                                    valueColor = MiuixTheme.colorScheme.primary,
                                )
                            }
                            val isManaged = info.infoHash.lowercase() in uiState.managedHashes
                            if (!isManaged) {
                                Text(
                                    text = "开始下载或边下边播后可手动重新汇报 Tracker",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = { onDownloadFile(info, null) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("全部下载")
                                }
                                if (isManaged) {
                                    GlassIconButton(
                                        onClick = { onReannounce(info.infoHash) },
                                        backdrop = backdrop,
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                            contentDescription = "重新汇报 Tracker",
                                            tint = MiuixTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(info.files, key = { it.index }) { file ->
                    LiquidGlassSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = if (file.isVideo) {
                                        "${FormatUtils.formatBytes(file.size)} · 视频可边下边播"
                                    } else {
                                        FormatUtils.formatBytes(file.size)
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            GlassIconButton(
                                onClick = { onDownloadFile(info, file.index) },
                                backdrop = backdrop,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                    contentDescription = "下载",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                )
                            }
                            if (file.isVideo) {
                                GlassIconButton(
                                    onClick = { onStreamFile(info, file.index) },
                                    backdrop = backdrop,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                        contentDescription = "边下边播",
                                        tint = MiuixTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
