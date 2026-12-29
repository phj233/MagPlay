package top.phj233.magplay.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.DownloadTask
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.platform.rememberClipboardReader
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.phj233.magplay.util.MagnetUriParser
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.home_active_section
import top.phj233.magplay.generated.resources.home_clipboard_found_title
import top.phj233.magplay.generated.resources.home_clipboard_ignore
import top.phj233.magplay.generated.resources.home_clipboard_parse_now
import top.phj233.magplay.generated.resources.home_empty_description
import top.phj233.magplay.generated.resources.home_empty_title
import top.phj233.magplay.generated.resources.home_error_clipboard_empty
import top.phj233.magplay.generated.resources.home_error_invalid_magnet
import top.phj233.magplay.generated.resources.home_file_count
import top.phj233.magplay.generated.resources.home_hero_subtitle
import top.phj233.magplay.generated.resources.home_hero_title
import top.phj233.magplay.generated.resources.home_input_placeholder
import top.phj233.magplay.generated.resources.home_parse_files
import top.phj233.magplay.generated.resources.home_paste
import top.phj233.magplay.generated.resources.home_recent_section
import top.phj233.magplay.generated.resources.home_view_all

@Composable
fun HomeScreen(
    isDark: Boolean,
    autoDetectClipboard: Boolean,
    recentHistory: List<MagnetHistory>,
    activeTasks: List<DownloadTask>,
    contentPadding: PaddingValues,
    onParseMagnet: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloadDetail: (String) -> Unit,
) {
    val readClipboard = rememberClipboardReader()
    val inputState = rememberTextFieldState()
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }
    var dismissedClipboard by remember { mutableStateOf<String?>(null) }
    var inputError by remember { mutableStateOf<String?>(null) }
    val accent = MagPlayPalette.accent(isDark)

    LaunchedEffect(autoDetectClipboard) {
        if (autoDetectClipboard) {
            val text = readClipboard()
            if (MagnetUriParser.isMagnetLink(text) && text != dismissedClipboard) {
                clipboardCandidate = text
            }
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
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 剪贴板识别条：仅在检测到有效磁链时呈现
        if (clipboardCandidate != null) {
            item {
                GlassGroup(
                    isDark = isDark,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Paste.toImageVector(),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(Res.string.home_clipboard_found_title),
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                    color = MiuixTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = clipboardCandidate.orEmpty(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SecondaryGlassButton(
                                text = stringResource(Res.string.home_clipboard_ignore),
                                isDark = isDark,
                                onClick = {
                                    dismissedClipboard = clipboardCandidate
                                    clipboardCandidate = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                            PrimaryGlassButton(
                                text = stringResource(Res.string.home_clipboard_parse_now),
                                isDark = isDark,
                                onClick = {
                                    val target = clipboardCandidate ?: return@PrimaryGlassButton
                                    clipboardCandidate = null
                                    onParseMagnet(target)
                                },
                                modifier = Modifier.weight(1.4f),
                            )
                        }
                    }
                }
            }
        }

        // 核心聚焦区域：磁力链接输入与一键解析
        item {
            GlassGroup(
                isDark = isDark,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(Res.string.home_hero_title),
                            style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.Bold),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(Res.string.home_hero_subtitle),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    TranslucentGlassInput(
                        state = inputState,
                        label = stringResource(Res.string.home_input_placeholder),
                        isDark = isDark,
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
                    )
                    if (inputError != null) {
                        Text(
                            text = inputError.orEmpty(),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    val clipboardEmptyErr = stringResource(Res.string.home_error_clipboard_empty)
                    val invalidMagnetErr = stringResource(Res.string.home_error_invalid_magnet)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SecondaryGlassButton(
                            text = stringResource(Res.string.home_paste),
                            icon = MiuixIcons.Symbol.Paste.toImageVector(),
                            isDark = isDark,
                            onClick = {
                                val text = readClipboard()
                                if (text.isNotEmpty()) {
                                    inputState.setTextAndPlaceCursorAtEnd(text)
                                    inputError = null
                                } else {
                                    inputError = clipboardEmptyErr
                                }
                            },
                            modifier = Modifier.weight(0.75f),
                        )
                        PrimaryGlassButton(
                            text = stringResource(Res.string.home_parse_files),
                            icon = MiuixIcons.Symbol.Search.toImageVector(),
                            isDark = isDark,
                            onClick = {
                                val candidate = inputState.text.toString().trim()
                                if (MagnetUriParser.isMagnetLink(candidate)) {
                                    inputError = null
                                    onParseMagnet(candidate)
                                } else {
                                    inputError = invalidMagnetErr
                                }
                            },
                            modifier = Modifier.weight(1.45f),
                        )
                    }
                }
            }
        }

        // 活跃任务迷你条（仅在有任务时显示，点击直达二级详情）
        val topTask = activeTasks.firstOrNull()
        if (topTask != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSectionHeader(title = stringResource(Res.string.home_active_section))
                    GlassGroup(
                        isDark = isDark,
                        modifier = Modifier.clickable { onOpenDownloadDetail(topTask.infoHash) },
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = topTask.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                                    color = MiuixTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = FormatUtils.formatSpeed(topTask.downloadSpeedBytesPerSec),
                                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent,
                                )
                            }
                            LinearProgressIndicator(
                                progress = topTask.progress,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // 最近解析：分组列表样式，避免满屏独立卡片
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSectionHeader(
                    title = stringResource(Res.string.home_recent_section),
                    trailing = if (recentHistory.isNotEmpty()) {
                        {
                            Text(
                                text = stringResource(Res.string.home_view_all),
                                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                                color = accent,
                                modifier = Modifier
                                    .clickable(onClick = onOpenHistory)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )
                        }
                    } else null,
                )

                if (recentHistory.isEmpty()) {
                    GlassEmptyState(
                        icon = MiuixIcons.Symbol.Recent.toImageVector(),
                        title = stringResource(Res.string.home_empty_title),
                        description = stringResource(Res.string.home_empty_description),
                        isDark = isDark,
                    )
                } else {
                    val preview = recentHistory.take(5)
                    GlassGroup(isDark = isDark) {
                        preview.forEachIndexed { index, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onParseMagnet(item.magnetLink) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                        color = MiuixTheme.colorScheme.onBackground,
                                    )
                                    val meta = buildList {
                                        if (item.totalSize > 0L) add(FormatUtils.formatBytes(item.totalSize))
                                        if (item.fileCount > 0) add(stringResource(Res.string.home_file_count, item.fileCount))
                                        if (item.note.isNotBlank()) add(item.note)
                                    }.joinToString("  ")
                                    Text(
                                        text = meta.ifEmpty { item.infoHash.take(16) },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            if (index < preview.lastIndex) {
                                GlassInsetDivider(isDark)
                            }
                        }
                    }
                }
            }
        }
    }
}
