package top.phj233.magplay.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults

/**
 * 高透玻璃输入框，去掉默认不透明厚灰底色。
 */
@Composable
fun TranslucentGlassInput(
    state: TextFieldState,
    label: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val accent = MagPlayPalette.accent(isDark)
    GlassTextField(
        state = state,
        label = label,
        lineLimits = lineLimits,
        cornerRadius = 16.dp,
        colors = GlassTextFieldDefaults.textFieldColors(
            backgroundColor = MagPlayPalette.inputFill(isDark),
            borderColor = accent,
        ),
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        modifier = modifier.fillMaxWidth(),
    )
}
