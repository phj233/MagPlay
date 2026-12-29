package top.phj233.magplay.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.phj233.magplay.ui.components.GlassBadge
import top.phj233.magplay.ui.components.GlassGroup
import top.phj233.magplay.ui.theme.MagPlayPalette
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.about_platform_badge
import top.phj233.magplay.generated.resources.about_subtitle
import top.phj233.magplay.generated.resources.about_tap_to_copy_version

/**
 * 关于页顶部 Hero 品牌卡片：矢量徽标、名称、简介与可复制版本/平台/协议徽章。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutHeroSection(
    isDark: Boolean,
    accent: Color,
    versionLabel: String,
    onCopyVersion: () -> Unit,
) {
    GlassGroup(
        isDark = isDark,
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isDark) 0.24f else 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(500f, 80f),
                        radius = 720f,
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 26.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MagPlayLogoMark(isDark = isDark)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "MagPlay",
                        style = MiuixTheme.textStyles.title1.copy(fontWeight = FontWeight.Bold),
                        color = MiuixTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(Res.string.about_subtitle),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassBadge(
                        text = "$versionLabel (${stringResource(Res.string.about_tap_to_copy_version)})",
                        tint = accent,
                        onClick = onCopyVersion,
                    )
                    GlassBadge(
                        text = stringResource(Res.string.about_platform_badge),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        backgroundColor = MagPlayPalette.inputFill(isDark),
                    )
                    GlassBadge(
                        text = "MITNC-1.1",
                        tint = MagPlayPalette.success(isDark),
                    )
                }
            }
        }
    }
}

/**
 * 精致的 MagPlay 品牌玻璃徽标（圆角渐变底板 + 磁力与播放融合矢量图形）。
 */
@Composable
private fun MagPlayLogoMark(isDark: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A6CFF),
                        Color(0xFF28B8A8),
                        Color(0xFF6B5BFF),
                    ),
                ),
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (isDark) 0.34f else 0.55f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(42.dp)) {
            val w = size.width
            val h = size.height
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(w * 0.08f, h * 0.14f),
                size = Size(w * 0.84f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
                style = Stroke(width = w * 0.11f, cap = StrokeCap.Round),
            )
            val playPath = Path().apply {
                moveTo(w * 0.40f, h * 0.30f)
                lineTo(w * 0.70f, h * 0.50f)
                lineTo(w * 0.40f, h * 0.70f)
                close()
            }
            drawPath(path = playPath, color = Color.White)
            drawPath(
                path = playPath,
                color = Color.White,
                style = Stroke(width = w * 0.05f, join = StrokeJoin.Round),
            )
        }
    }
}
