package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.VolumeOff
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_brightness_label
import top.phj233.magplay.generated.resources.player_buffering
import top.phj233.magplay.generated.resources.player_retry_playback
import top.phj233.magplay.generated.resources.player_volume_label

/**
 * 播放器中央暗色通透玻璃瞬时提示胶囊（双击快进/快退、长按倍速、比例切换等）。
 */
@Composable
internal fun CenterGlassPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(PlayerPanelFill)
            .border(0.7.dp, PlayerGlassBorder, shape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
        )
    }
}

/**
 * 垂直滑动手势调节亮度或媒体音量的中央暗色通透玻璃指示卡片。
 */
@Composable
internal fun PlayerAdjustOverlay(
    isBrightness: Boolean,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    val icon = when {
        isBrightness -> MiuixIcons.Symbol.DisplayBrightness.toImageVector()
        fraction <= 0.01f -> MiuixIcons.Symbol.VolumeOff.toImageVector()
        else -> MiuixIcons.Symbol.VolumeUp.toImageVector()
    }
    val label = if (isBrightness) {
        stringResource(Res.string.player_brightness_label, (fraction * 100).roundToInt())
    } else {
        stringResource(Res.string.player_volume_label, (fraction * 100).roundToInt())
    }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .width(156.dp)
            .clip(shape)
            .background(PlayerPanelFill)
            .border(0.7.dp, PlayerGlassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
        }
        LinearProgressIndicator(
            progress = fraction,
            modifier = Modifier.fillMaxWidth().height(4.dp),
        )
    }
}

/**
 * 缓冲加载指示层（仅在缓冲等待时出现，与居中播放/暂停键互斥渲染以免重叠）。
 */
@Composable
internal fun PlayerBufferingOverlay(
    downSpeedText: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
    label: String = stringResource(Res.string.player_buffering, downSpeedText),
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color(0x9E0F131C))
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), shape)
            .padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 7.dp else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        InfiniteProgressIndicator(size = if (compact) 18.dp else 22.dp)
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
        )
    }
}

/**
 * 播放错误或编码不支持时的提示与手动重试浮层。
 */
@Composable
internal fun PlayerErrorOverlay(
    message: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .padding(horizontal = 24.dp)
            .clip(shape)
            .background(PlayerPanelFill)
            .border(0.7.dp, PlayerGlassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            style = MiuixTheme.textStyles.footnote1,
            color = Color.White,
        )
        if (showRetry) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MagPlayPalette.accent(isDark = true).copy(alpha = 0.88f))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(Res.string.player_retry_playback),
                    style = MiuixTheme.textStyles.footnote2.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
            }
        }
    }
}
