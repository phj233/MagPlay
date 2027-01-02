package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_fullscreen
import top.phj233.magplay.generated.resources.player_open_external
import top.phj233.magplay.generated.resources.player_pause
import top.phj233.magplay.generated.resources.player_play
import top.phj233.magplay.generated.resources.player_settings_content_desc
import top.phj233.magplay.ui.player.PlayerController
import top.phj233.magplay.ui.player.PlayerUiSnapshot
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.phj233.magplay.util.FormatUtils
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FullScreen
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.OpenWithOtherApp
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 紧凑型小窗播放控制层：
 * - 全部按钮使用暗色通透玻璃材质，不随浅色主题退化为灰白底色
 * - 播放/暂停小键固定在底栏左侧，与中央缓冲提示彻底分离，零重叠
 * - 未缓冲且控制层显示时，中央额外提供单个精致轻量的播放/暂停键
 */
@Composable
internal fun PlayerCompactControls(
    title: String,
    downSpeedText: String,
    snapshot: PlayerUiSnapshot,
    controller: PlayerController?,
    isDraggingSeek: Boolean,
    displayFraction: Float,
    displayPosMs: Long,
    bufferedFraction: Float,
    previewFrame: ImageBitmap?,
    previewEnabled: Boolean,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: (Float) -> Unit,
    onSeekCancel: () -> Unit,
    externalPlayerName: String? = null,
    onOpenExternal: (() -> Unit)? = null,
    onOpenMore: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onInteract: () -> Unit,
) {
    val showCenterPlay = controller != null && !snapshot.isBuffering && snapshot.errorMessage.isNullOrBlank()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.46f), Color.Transparent)),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))),
                ),
        )

        // 顶部单行：标题 + 网速 + 更多按钮
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PlayerGlassFill)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "↓ $downSpeedText",
                    style = MiuixTheme.textStyles.footnote2,
                    color = Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                )
            }
            if (externalPlayerName != null && onOpenExternal != null) {
                PlayerOverlayIconButton(
                    size = 28.dp,
                    onClick = {
                        onInteract()
                        onOpenExternal()
                    },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.OpenWithOtherApp.toImageVector(),
                        contentDescription = stringResource(Res.string.player_open_external, externalPlayerName),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (controller != null) {
                PlayerOverlayIconButton(
                    size = 28.dp,
                    onClick = {
                        onInteract()
                        onOpenMore()
                    },
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.toImageVector(),
                        contentDescription = stringResource(Res.string.player_settings_content_desc),
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        // 仅在未缓冲且无错误时展示居中播放/暂停键，避免与缓冲指示器重叠
        if (showCenterPlay) {
            PlayerOverlayIconButton(
                size = 42.dp,
                onClick = {
                    controller.togglePlayPause()
                    onInteract()
                },
                modifier = Modifier.align(Alignment.Center),
            ) {
                Icon(
                    imageVector = if (snapshot.isPlaying) {
                        MiuixIcons.Symbol.Pause.toImageVector()
                    } else {
                        MiuixIcons.Symbol.Play.toImageVector()
                    },
                    contentDescription = if (snapshot.isPlaying) stringResource(Res.string.player_pause) else stringResource(Res.string.player_play),
                    tint = Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        // 底部单行紧凑工具条：[播放/暂停] [当前] [进度条] [总时长] [全屏]
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (controller != null) {
                PlayerOverlayIconButton(
                    size = 28.dp,
                    onClick = {
                        controller.togglePlayPause()
                        onInteract()
                    },
                ) {
                    Icon(
                        imageVector = if (snapshot.isPlaying) {
                            MiuixIcons.Symbol.Pause.toImageVector()
                        } else {
                            MiuixIcons.Symbol.Play.toImageVector()
                        },
                        contentDescription = if (snapshot.isPlaying) stringResource(Res.string.player_pause) else stringResource(Res.string.player_play),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (controller != null && snapshot.durationMs > 0L) {
                Text(
                    text = FormatUtils.formatDuration(displayPosMs),
                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                )
                PlayerSeekBar(
                    progress = displayFraction,
                    buffered = bufferedFraction,
                    durationMs = snapshot.durationMs,
                    accentColor = MagPlayPalette.accent(isDark = true),
                    isDragging = isDraggingSeek,
                    previewFrame = previewFrame,
                    previewEnabled = previewEnabled,
                    compact = true,
                    onSeekPreview = onSeekPreview,
                    onSeekCommit = onSeekCommit,
                    onSeekCancel = onSeekCancel,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = FormatUtils.formatDuration(snapshot.durationMs),
                    style = MiuixTheme.textStyles.footnote2,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                )
            } else {
                Box(modifier = Modifier.weight(1f))
            }

            PlayerOverlayIconButton(
                size = 28.dp,
                onClick = {
                    onInteract()
                    onToggleFullscreen()
                },
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.FullScreen.toImageVector(),
                    contentDescription = stringResource(Res.string.player_fullscreen),
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}
