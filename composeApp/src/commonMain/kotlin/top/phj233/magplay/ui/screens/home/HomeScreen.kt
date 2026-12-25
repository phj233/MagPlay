package top.phj233.magplay.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassSectionTitle
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.ui.platform.rememberClipboardReader
import top.phj233.magplay.util.FormatUtils
import top.phj233.magplay.util.MagnetUriParser
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Send
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    autoDetectClipboard: Boolean,
    recentHistory: List<MagnetHistory>,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onParseMagnet: (String) -> Unit,
    onOpenHistory: () -> Unit,
) {
    val readClipboard = rememberClipboardReader()
    val inputState = rememberTextFieldState()
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }
    var inputError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(autoDetectClipboard) {
        if (autoDetectClipboard) {
            val text = readClipboard()
            if (MagnetUriParser.isMagnetLink(text)) {
                clipboardCandidate = text
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (clipboardCandidate != null) {
            item {
                LiquidGlassSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "检测到剪贴板磁力链接",
                                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                                color = MiuixTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = clipboardCandidate.orEmpty(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Button(
                            onClick = {
                                val target = clipboardCandidate ?: return@Button
                                clipboardCandidate = null
                                onParseMagnet(target)
                            },
                        ) {
                            Text("立即解析")
                        }
                    }
                }
            }
        }

        item {
            LiquidGlassSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "解析磁力链接",
                        style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    GlassTextField(
                        state = inputState,
                        label = "magnet:?xt=urn:btih:...",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (inputError != null) {
                        Text(
                            text = inputError.orEmpty(),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassIconButton(
                            onClick = {
                                val text = readClipboard()
                                if (text.isNotEmpty()) {
                                    inputState.setTextAndPlaceCursorAtEnd(text)
                                    inputError = null
                                }
                            },
                            backdrop = backdrop,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Paste.toImageVector(),
                                contentDescription = "粘贴",
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                        Button(
                            onClick = {
                                val candidate = inputState.text.toString().trim()
                                if (MagnetUriParser.isMagnetLink(candidate)) {
                                    inputError = null
                                    onParseMagnet(candidate)
                                } else {
                                    inputError = "请输入以 magnet:? 开头的有效磁力链接"
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Send.toImageVector(),
                                    contentDescription = null,
                                )
                                Text("解析并查看文件")
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSectionTitle(
                    title = "最近解析",
                    subtitle = "点击即可重新解析或边下边播",
                )
                if (recentHistory.isNotEmpty()) {
                    Text(
                        text = "全部记录",
                        style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onOpenHistory)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
        }

        if (recentHistory.isEmpty()) {
            item {
                GlassEmptyState(
                    title = "暂无解析记录",
                    description = "输入磁力链接后会自动保存，并支持完整增删改查。",
                )
            }
        } else {
            items(recentHistory.take(5), key = { it.id }) { item ->
                LiquidGlassSectionCard(
                    modifier = Modifier.clickable { onParseMagnet(item.magnetLink) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                            color = MiuixTheme.colorScheme.onBackground,
                        )
                        val meta = buildList {
                            if (item.totalSize > 0L) add(FormatUtils.formatBytes(item.totalSize))
                            if (item.fileCount > 0) add("${item.fileCount} 个文件")
                            if (item.note.isNotBlank()) add(item.note)
                        }.joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }
    }
}
