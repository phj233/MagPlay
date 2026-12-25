package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor

@Composable
actual fun rememberClipboardReader(): () -> String = remember {
    {
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                (clipboard.getData(DataFlavor.stringFlavor) as? String)?.trim().orEmpty()
            } else {
                ""
            }
        }.getOrDefault("")
    }
}
