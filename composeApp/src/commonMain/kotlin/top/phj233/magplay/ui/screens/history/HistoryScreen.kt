package top.phj233.magplay.ui.screens.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HistoryScreen(
    items: List<MagnetHistory>,
    query: String,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onAddManual: (title: String, magnetLink: String, note: String) -> Result<Unit>,
    onUpdateEntry: (MagnetHistory, title: String, note: String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onReparse: (String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MagnetHistory?>(null) }
    var pendingDelete by remember { mutableStateOf<MagnetHistory?>(null) }
    val searchState = rememberTextFieldState(initialText = query)

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collect(onQueryChange)
    }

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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTextField(
                    state = searchState,
                    label = "搜索标题、备注或 Hash",
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    onClick = { showAddDialog = true },
                    backdrop = backdrop,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = "新增记录",
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item {
                GlassEmptyState(
                    title = "没有匹配的历史记录",
                    description = "可点击右上角 + 手动添加磁力记录，或从首页解析自动保存。",
                )
            }
        } else {
            items(items, key = { it.id }) { entry ->
                LiquidGlassSectionCard(
                    modifier = Modifier.clickable { onReparse(entry.magnetLink) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = entry.title,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MiuixTheme.textStyles.body1.copy(fontWeight = FontWeight.Medium),
                                color = MiuixTheme.colorScheme.onBackground,
                            )
                            if (entry.note.isNotBlank()) {
                                Text(
                                    text = entry.note,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = buildList {
                                    if (entry.totalSize > 0L) add(FormatUtils.formatBytes(entry.totalSize))
                                    if (entry.fileCount > 0) add("${entry.fileCount} 文件")
                                    add(entry.infoHash.take(12))
                                }.joinToString(" · "),
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        GlassIconButton(
                            onClick = { editing = entry },
                            backdrop = backdrop,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                                contentDescription = "编辑",
                                tint = MiuixTheme.colorScheme.onBackground,
                            )
                        }
                        GlassIconButton(
                            onClick = { pendingDelete = entry },
                            backdrop = backdrop,
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                contentDescription = "删除",
                                tint = MiuixTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val titleState = rememberTextFieldState()
        val linkState = rememberTextFieldState()
        val noteState = rememberTextFieldState()
        var err by remember { mutableStateOf<String?>(null) }

        GlassDialog(
            show = true,
            backdrop = backdrop,
            title = "新增磁力记录",
            onDismissRequest = { showAddDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(state = titleState, label = "标题（可选）")
                GlassTextField(state = linkState, label = "磁力链接 magnet:?...")
                GlassTextField(state = noteState, label = "备注（可选）")
                if (err != null) {
                    Text(err.orEmpty(), color = MiuixTheme.colorScheme.error, style = MiuixTheme.textStyles.footnote1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { showAddDialog = false }, modifier = Modifier.weight(1f)) {
                        Text("取消")
                    }
                    Button(
                        onClick = {
                            onAddManual(
                                titleState.text.toString(),
                                linkState.text.toString(),
                                noteState.text.toString(),
                            )
                                .onSuccess { showAddDialog = false }
                                .onFailure { err = it.message ?: "链接无效" }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存")
                    }
                }
            }
        }
    }

    editing?.let { entry ->
        val titleState = rememberTextFieldState(initialText = entry.title)
        val noteState = rememberTextFieldState(initialText = entry.note)

        GlassDialog(
            show = true,
            backdrop = backdrop,
            title = "编辑历史记录",
            onDismissRequest = { editing = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(state = titleState, label = "标题")
                GlassTextField(state = noteState, label = "备注")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { editing = null }, modifier = Modifier.weight(1f)) {
                        Text("取消")
                    }
                    Button(
                        onClick = {
                            onUpdateEntry(entry, titleState.text.toString(), noteState.text.toString())
                            editing = null
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("保存修改")
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        GlassDialog(
            show = true,
            backdrop = backdrop,
            title = "删除记录",
            summary = "确定删除「${entry.title}」吗？",
            onDismissRequest = { pendingDelete = null },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { pendingDelete = null }, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        onDeleteEntry(entry.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("确认删除")
                }
            }
        }
    }
}
