package top.phj233.magplay.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.components.LiquidGlassSectionCard
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI

@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    modifier: Modifier,
) {
    var hint by remember { mutableStateOf("桌面端可通过 VLC / MPV 或系统播放器直连本地 Range 流") }

    LiquidGlassSectionCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4.copy(fontWeight = FontWeight.SemiBold),
                color = MiuixTheme.colorScheme.onBackground,
            )
            Text(
                text = streamUrl,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = {
                        runCatching {
                            Desktop.getDesktop().browse(URI(streamUrl))
                        }.onSuccess {
                            hint = "已交由系统默认播放器打开"
                        }.onFailure { err ->
                            hint = "打开失败: ${err.message}"
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("系统打开")
                }
                Button(
                    onClick = {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(
                            StringSelection(streamUrl),
                            null,
                        )
                        hint = "已复制流媒体地址，可粘贴到 VLC / MPV"
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("复制地址")
                }
            }
            Text(
                text = hint,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}
