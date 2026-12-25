package top.phj233.magplay.ui.screens.history

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.PrimaryGlassButton
import top.phj233.magplay.ui.components.SecondaryGlassButton
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HistoryScreen(
    isDark: Boolean,
    items: List<MagnetHistory>,
    query: String,
    backdrop: Backdrop,
    pageBackdrop: Backdrop,
    contentPadding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onAddManual: (title: String, magnetLink: String, note: String) -> Result<Unit>,
    onUpdateEntry: (MagnetHistory, title: String, note: String) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onReparse: (String) -> Unit,
) {
    var filterIndex by remember { mutableIntStateOf(0) }
    var showAddSheet by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MagnetHistory?>(null) }
    var pendingDelete by remember { mutableStateOf<MagnetHistory?>(null) }
    val searchState = rememberTextFieldState(initialText = query)
    val accent = MagPlayPalette.accent(isDark)

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }.collect(onQueryChange)
    }

    val filtered = remember(items, filterIndex) {
        when (filterIndex) {
            1 -> items.filter { it.note.isNotBlank() }
            2 -> items.filter { it.fileCount > 1 }
            else -> items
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TranslucentGlassInput(
                    state = searchState,
                    label = "搜索标题、备注或 Hash",
                    isDark = isDark,
                    leadingIcon = {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    onClick = { showAddSheet = true },
                    backdrop = backdrop,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = "新增历史记录",
                        tint = accent,
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                GlassSegmentedTabRow(
                    tabs = listOf("全部", "有备注", "多文件"),
                    selectedIndex = filterIndex,
                    onSelect = { filterIndex = it },
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Recent.toImageVector(),
                    title = if (items.isEmpty()) "暂无解析历史" else "未找到匹配记录",
                    description = if (items.isEmpty()) {
                        "解析过的磁力链接会自动保存，也支持手动添加与备注管理。"
                    } else {
                        "尝试清空搜索词或切换上方筛选分类。"
                    },
                    isDark = isDark,
                    actionText = if (items.isEmpty()) "手动添加" else null,
                    onAction = if (items.isEmpty()) ({ showAddSheet = true }) else null,
                )
            }
        } else {
            item {
                GlassSectionHeader(title = "共 ${filtered.size} 条记录 · 点击重新解析")
            }
            item {
                GlassGroup(isDark = isDark) {
                    filtered.forEachIndexed { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onReparse(entry.magnetLink) }
                                .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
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
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = accent,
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
                            Spacer(modifier = Modifier.width(6.dp))
                            GlassIconButton(
                                onClick = { editing = entry },
                                backdrop = backdrop,
                                size = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Edit.toImageVector(),
                                    contentDescription = "编辑",
                                    tint = MiuixTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            GlassIconButton(
                                onClick = { pendingDelete = entry },
                                backdrop = backdrop,
                                size = 40.dp,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                    contentDescription = "删除",
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (index < filtered.lastIndex) {
                            GlassInsetDivider(isDark)
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        val titleState = rememberTextFieldState()
        val linkState = rememberTextFieldState()
        val noteState = rememberTextFieldState()
        var err by remember { mutableStateOf<String?>(null) }

        GlassBottomSheet(
            show = true,
            backdrop = pageBackdrop,
            title = "新增磁力记录",
            onDismissRequest = { showAddSheet = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TranslucentGlassInput(state = titleState, label = "自定义标题（可选）", isDark = isDark)
                TranslucentGlassInput(
                    state = linkState,
                    label = "磁力链接 magnet:?...",
                    isDark = isDark,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 3),
                )
                TranslucentGlassInput(state = noteState, label = "备注（可选）", isDark = isDark)
                if (err != null) {
                    Text(
                        text = err.orEmpty(),
                        color = MiuixTheme.colorScheme.error,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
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
                        text = "保存记录",
                        isDark = isDark,
                        onClick = {
                            onAddManual(
                                titleState.text.toString(),
                                linkState.text.toString(),
                                noteState.text.toString(),
                            )
                                .onSuccess { showAddSheet = false }
                                .onFailure { err = it.message ?: "链接无效" }
                        },
                        modifier = Modifier.weight(1.3f),
                    )
                }
            }
        }
    }

    editing?.let { entry ->
        val titleState = rememberTextFieldState(initialText = entry.title)
        val noteState = rememberTextFieldState(initialText = entry.note)

        GlassDialog(
            show = true,
            backdrop = pageBackdrop,
            title = "编辑历史记录",
            onDismissRequest = { editing = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TranslucentGlassInput(state = titleState, label = "标题", isDark = isDark)
                TranslucentGlassInput(state = noteState, label = "备注", isDark = isDark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryGlassButton(
                        text = "取消",
                        isDark = isDark,
                        onClick = { editing = null },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryGlassButton(
                        text = "保存",
                        isDark = isDark,
                        onClick = {
                            onUpdateEntry(entry, titleState.text.toString(), noteState.text.toString())
                            editing = null
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        GlassDialog(
            show = true,
            backdrop = pageBackdrop,
            title = "删除记录",
            summary = "确定从解析历史中移除「${entry.title}」吗？",
            onDismissRequest = { pendingDelete = null },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryGlassButton(
                    text = "取消",
                    isDark = isDark,
                    onClick = { pendingDelete = null },
                    modifier = Modifier.weight(1f),
                )
                PrimaryGlassButton(
                    text = "确认删除",
                    isDark = isDark,
                    onClick = {
                        onDeleteEntry(entry.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
