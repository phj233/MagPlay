package top.phj233.magplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.tracker_add_confirm_default
import top.phj233.magplay.generated.resources.tracker_add_input_label
import top.phj233.magplay.generated.resources.tracker_add_sheet_title
import top.phj233.magplay.generated.resources.tracker_delete_content_desc
import top.phj233.magplay.generated.resources.tracker_status_disabled
import top.phj233.magplay.generated.resources.tracker_status_failed
import top.phj233.magplay.generated.resources.tracker_status_pending
import top.phj233.magplay.generated.resources.tracker_status_working
import top.phj233.magplay.generated.resources.tracker_summary_counts_base
import top.phj233.magplay.generated.resources.tracker_summary_counts_with_pending
import top.phj233.magplay.model.TrackerEntry
import top.phj233.magplay.model.TrackerStatus
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 汇总已启用 Tracker 的最近一次汇报状态文案，无检测记录时返回默认说明。
 */
@Composable
fun formatTrackerSummarySubtitle(
    trackers: List<TrackerEntry>,
    defaultText: String,
): String {
    val enabled = trackers.filter { it.enabled }
    val working = enabled.count { it.status == TrackerStatus.WORKING }
    val failed = enabled.count { it.status == TrackerStatus.FAILED }
    if (working + failed == 0) return defaultText
    val unknown = enabled.size - working - failed
    return if (unknown > 0) {
        stringResource(Res.string.tracker_summary_counts_with_pending, working, failed, unknown)
    } else {
        stringResource(Res.string.tracker_summary_counts_base, working, failed)
    }
}

/**
 * 可复用的单条 Tracker 行组件（供 Tracker 管理页与播放页 Tracker Tab 共用）。
 */
@Composable
fun TrackerRow(
    entry: TrackerEntry,
    backdrop: Backdrop,
    isDark: Boolean,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mutedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    val (statusColor, statusText) = when {
        !entry.enabled -> mutedColor.copy(alpha = 0.65f) to stringResource(Res.string.tracker_status_disabled)
        entry.status == TrackerStatus.WORKING -> {
            MagPlayPalette.success(isDark) to stringResource(Res.string.tracker_status_working, entry.lastPeers)
        }
        entry.status == TrackerStatus.FAILED -> {
            val detail = entry.lastError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            MiuixTheme.colorScheme.error to "${stringResource(Res.string.tracker_status_failed)}$detail"
        }
        else -> mutedColor to stringResource(Res.string.tracker_status_pending)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = entry.url,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                color = if (entry.enabled) {
                    MiuixTheme.colorScheme.onBackground
                } else {
                    mutedColor
                },
            )
            // 同时用色点与文字表达工作状态，避免仅靠颜色区分
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(statusColor, CircleShape),
                )
                Text(
                    text = statusText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MiuixTheme.textStyles.footnote2,
                    color = statusColor,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = entry.enabled,
            onCheckedChange = { onToggle() },
        )
        Spacer(modifier = Modifier.width(6.dp))
        MagPlayGlassIconButton(
            isDark = isDark,
            backdrop = backdrop,
            size = 38.dp,
            hapticType = HapticFeedbackType.Reject,
            onClick = onRemove,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                contentDescription = stringResource(Res.string.tracker_delete_content_desc),
                tint = MiuixTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * 可复用的批量粘贴添加 Tracker 底部弹层。
 */
@Composable
fun AddTrackersSheet(
    show: Boolean,
    isDark: Boolean,
    backdrop: Backdrop,
    title: String = stringResource(Res.string.tracker_add_sheet_title),
    confirmText: String = stringResource(Res.string.tracker_add_confirm_default),
    confirmIcon: ImageVector? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val trackerState = rememberTextFieldState()
    GlassBottomSheet(
        show = show,
        backdrop = backdrop,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TranslucentGlassInput(
                state = trackerState,
                label = stringResource(Res.string.tracker_add_input_label),
                isDark = isDark,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
            )
            GlassDialogActionRow(
                isDark = isDark,
                confirmText = confirmText,
                confirmIcon = confirmIcon,
                onDismiss = onDismiss,
                onConfirm = {
                    onConfirm(trackerState.text.toString())
                    trackerState.clearText()
                    onDismiss()
                },
            )
        }
    }
}
