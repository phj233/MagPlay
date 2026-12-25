package top.phj233.magplay.ui.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberClipboardReader(): () -> String {
    val context = LocalContext.current
    return remember(context) {
        {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            manager?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)
                ?.coerceToText(context)
                ?.toString()
                ?.trim()
                .orEmpty()
        }
    }
}

@Composable
actual fun rememberClipboardWriter(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { text ->
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            manager?.setPrimaryClip(ClipData.newPlainText("MagPlay", text))
        }
    }
}
