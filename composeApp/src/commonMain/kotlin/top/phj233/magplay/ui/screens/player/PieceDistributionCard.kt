package top.phj233.magplay.ui.screens.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import top.phj233.magplay.model.PieceMap
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_piece_map_count
import top.phj233.magplay.generated.resources.player_piece_map_legend
import top.phj233.magplay.generated.resources.player_piece_map_title

/**
 * 分片拥有占比与分布条：将上千个 BitTorrent Piece 聚合映射为连续热力条，直观展示顺序下载与尾部预取状态。
 */
@Composable
internal fun PieceDistributionCard(
    pieceMap: PieceMap,
    isDark: Boolean,
) {
    val accent = MagPlayPalette.accent(isDark)
    val haveColor = MagPlayPalette.success(isDark)
    val missingColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)
    val pct = ((pieceMap.ratio * 1000f).roundToInt() / 10f)

    GlassGroup(
        isDark = isDark,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.player_piece_map_title),
                    style = MiuixTheme.textStyles.body2.copy(fontWeight = FontWeight.SemiBold),
                    color = MiuixTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(Res.string.player_piece_map_count, pieceMap.completedPieces, pieceMap.totalPieces, pct),
                    style = MiuixTheme.textStyles.footnote1.copy(fontWeight = FontWeight.Medium),
                    color = accent,
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                drawRect(color = missingColor)
                val total = pieceMap.totalPieces
                val buckets = size.width.toInt().coerceIn(60, 260)
                val bucketW = size.width / buckets.toFloat()
                for (b in 0 until buckets) {
                    val start = (b.toLong() * total / buckets).toInt()
                    val end = (((b + 1).toLong() * total / buckets).toInt()).coerceAtLeast(start + 1).coerceAtMost(total)
                    var owned = 0
                    for (idx in start until end) {
                        if (pieceMap.hasPiece(idx)) owned++
                    }
                    if (owned > 0) {
                        val density = owned.toFloat() / (end - start).toFloat()
                        drawRect(
                            color = haveColor.copy(alpha = (0.35f + 0.65f * density).coerceIn(0f, 1f)),
                            topLeft = Offset(b * bucketW, 0f),
                            size = Size(bucketW + 0.6f, size.height),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "0%",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = stringResource(Res.string.player_piece_map_legend),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = "100%",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
