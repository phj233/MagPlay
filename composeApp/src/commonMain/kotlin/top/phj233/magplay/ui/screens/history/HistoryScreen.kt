package top.phj233.magplay.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.MagnetHistory
import top.phj233.magplay.ui.components.GlassEmptyState
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.components.GlassInsetDivider
import top.phj233.magplay.ui.components.GlassSectionHeader
import top.phj233.magplay.ui.components.MagPlayGlassIconButton
import top.phj233.magplay.ui.components.MagPlayGlassSegmentedTabRow
import top.phj233.magplay.ui.components.TranslucentGlassInput
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.history_add_content_desc
import top.phj233.magplay.generated.resources.history_add_manual
import top.phj233.magplay.generated.resources.history_count_header
import top.phj233.magplay.generated.resources.history_empty_desc
import top.phj233.magplay.generated.resources.history_empty_title
import top.phj233.magplay.generated.resources.history_filter_all
import top.phj233.magplay.generated.resources.history_filter_multi_file
import top.phj233.magplay.generated.resources.history_filter_with_note
import top.phj233.magplay.generated.resources.history_no_match_desc
import top.phj233.magplay.generated.resources.history_no_match_title
import top.phj233.magplay.generated.resources.history_search_placeholder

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
    onDeleteEntry: (MagnetHistory, deleteFiles: Boolean) -> Unit,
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
            .scrollEndHaptic()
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
                    label = stringResource(Res.string.history_search_placeholder),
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
                MagPlayGlassIconButton(
                    isDark = isDark,
                    backdrop = backdrop,
                    onClick = { showAddSheet = true },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                        contentDescription = stringResource(Res.string.history_add_content_desc),
                        tint = accent,
                    )
                }
            }
        }

        if (items.isNotEmpty()) {
            item {
                MagPlayGlassSegmentedTabRow(
                    tabs = listOf(stringResource(Res.string.history_filter_all), stringResource(Res.string.history_filter_with_note), stringResource(Res.string.history_filter_multi_file)),
                    selectedIndex = filterIndex,
                    onSelect = { filterIndex = it },
                    isDark = isDark,
                    backdrop = backdrop,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassEmptyState(
                    icon = MiuixIcons.Symbol.Recent.toImageVector(),
                    title = if (items.isEmpty()) stringResource(Res.string.history_empty_title) else stringResource(Res.string.history_no_match_title),
                    description = if (items.isEmpty()) stringResource(Res.string.history_empty_desc) else stringResource(Res.string.history_no_match_desc),
                    isDark = isDark,
                    actionText = if (items.isEmpty()) stringResource(Res.string.history_add_manual) else null,
                    onAction = if (items.isEmpty()) ({ showAddSheet = true }) else null,
                )
            }
        } else {
            item {
                GlassSectionHeader(title = stringResource(Res.string.history_count_header, filtered.size))
            }
            item {
                GlassGroup(isDark = isDark) {
                    filtered.forEachIndexed { index, entry ->
                        HistoryRow(
                            entry = entry,
                            isDark = isDark,
                            backdrop = backdrop,
                            onReparse = { onReparse(entry.magnetLink) },
                            onEdit = { editing = entry },
                            onDelete = { pendingDelete = entry },
                        )
                        if (index < filtered.lastIndex) {
                            GlassInsetDivider(isDark)
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddHistorySheet(
            show = true,
            isDark = isDark,
            backdrop = pageBackdrop,
            onDismiss = { showAddSheet = false },
            onSave = onAddManual,
        )
    }

    editing?.let { entry ->
        EditHistoryDialog(
            entry = entry,
            isDark = isDark,
            backdrop = pageBackdrop,
            onDismiss = { editing = null },
            onSave = { title, note -> onUpdateEntry(entry, title, note) },
        )
    }

    pendingDelete?.let { entry ->
        DeleteHistoryDialog(
            entry = entry,
            isDark = isDark,
            backdrop = pageBackdrop,
            onDismiss = { pendingDelete = null },
            onConfirm = { deleteFiles -> onDeleteEntry(entry, deleteFiles) },
        )
    }
}
