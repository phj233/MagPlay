package top.phj233.magplay.ui.screens.video

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import org.koin.compose.viewmodel.koinViewModel

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    magnetLink: String,
    fileIndex: Int,
    viewModel: VideoPlayerViewModel = koinViewModel()
) {
    val videoState by viewModel.videoState.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadSpeed by viewModel.downloadSpeed.collectAsState()

    DisposableEffect(Unit) {
        viewModel.prepareVideo(magnetLink, fileIndex)
        onDispose {
            viewModel.releasePlayer()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 播放器区域
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .padding(top = 30.dp)
        ) {
            when (val state = videoState) {
                is VideoState.Ready -> {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                player = state.player
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                useController = true
                                setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // 文件信息区域
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // 显示磁力链接（去掉tracker部分）
            val shortMagnet = magnetLink.split("&tr=")[0]
            Text(
                text = "磁力链接：${shortMagnet.take(50)}...",
                modifier = Modifier.padding(bottom = 8.dp),
                color = Color.DarkGray
            )

            Text(
                text = "文件索引：$fileIndex",
                modifier = Modifier.padding(bottom = 8.dp),
                color = Color.DarkGray
            )

            // 下载信息行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "下载进度：${(downloadProgress * 100).toInt()}%",
                    modifier = Modifier.weight(1f),
                    color = Color.DarkGray
                )
                Text(
                    text = "速度：${
                        when {
                            downloadSpeed >= 1024 * 1024 -> ("%.1f MB/s").format(downloadSpeed / 1024.0 / 1024.0)
                            downloadSpeed >= 1024 -> ("%.1f KB/s").format(downloadSpeed / 1024.0)
                            else -> "$downloadSpeed B/s"
                        }
                    }",
                    color = Color.DarkGray
                )
            }
        }
    }
}
