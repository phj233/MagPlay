package top.phj233.magplay.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.common_cancel
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 语义明确的主操作按钮（品牌蓝高亮）。
 */
@Composable
fun PrimaryGlassButton(
    text: String,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val accent = MagPlayPalette.accent(isDark)
    val haptic = LocalHapticFeedback.current
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            onClick()
        },
        enabled = enabled,
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            color = accent,
            disabledColor = accent.copy(alpha = 0.35f),
        ),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/**
 * 柔和玻璃次操作按钮，避免默认米灰色。
 */
@Composable
fun SecondaryGlassButton(
    text: String,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color = MiuixTheme.colorScheme.onBackground,
) {
    val haptic = LocalHapticFeedback.current
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
            onClick()
        },
        enabled = enabled,
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        colors = ButtonDefaults.buttonColors(
            color = MagPlayPalette.inputFill(isDark),
            disabledColor = MagPlayPalette.inputFill(isDark).copy(alpha = 0.4f),
        ),
        modifier = modifier.heightIn(min = 46.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) tint else tint.copy(alpha = 0.4f),
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) tint else tint.copy(alpha = 0.4f),
                maxLines = 1,
            )
        }
    }
}

/**
 * 弹窗/底栏通用的「取消 + 主确认」双按钮操作行。
 */
@Composable
fun GlassDialogActionRow(
    isDark: Boolean,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = stringResource(Res.string.common_cancel),
    confirmIcon: ImageVector? = null,
    confirmWeight: Float = 1.3f,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SecondaryGlassButton(
            text = dismissText,
            isDark = isDark,
            onClick = onDismiss,
            modifier = Modifier.weight(1f),
        )
        PrimaryGlassButton(
            text = confirmText,
            icon = confirmIcon,
            isDark = isDark,
            onClick = onConfirm,
            modifier = Modifier.weight(confirmWeight),
        )
    }
}
