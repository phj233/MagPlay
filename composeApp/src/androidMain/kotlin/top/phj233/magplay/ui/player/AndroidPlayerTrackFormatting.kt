package top.phj233.magplay.ui.player

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import top.phj233.magplay.model.PlayerConfig
import java.util.Locale

internal data class PlayerSurfaceStrings(
    val languageTag: String,
    val audioTrackPrefix: String,
    val subtitleTrackPrefix: String,
    val langZhHans: String,
    val langZhHant: String,
    val langZh: String,
    val langJa: String,
    val langEn: String,
    val langKo: String,
    val errCodecTpl: String,
    val errRetryingTpl: String,
    val errFailedTpl: String,
)

/**
 * 针对 MKV 内嵌中文 ASS/SSA 与 SRT 字幕配置清晰的系统 CJK 回退字体、样式开关与控制栏避让距离。
 */
@OptIn(UnstableApi::class)
internal fun applySubtitleConfig(
    subtitleView: SubtitleView?,
    config: PlayerConfig,
    controlsVisible: Boolean,
) {
    val view = subtitleView ?: return
    val applyEmbedded = !config.subtitleIgnoreEmbeddedStyles
    view.setApplyEmbeddedStyles(applyEmbedded)
    view.setApplyEmbeddedFontSizes(applyEmbedded)

    val scale = (config.subtitleScalePercent.coerceIn(70, 160)) / 100f
    view.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * scale)

    val bgColor = if (config.subtitleShowBackground) {
        AndroidColor.argb(136, 0, 0, 0)
    } else {
        AndroidColor.TRANSPARENT
    }
    view.setStyle(
        CaptionStyleCompat(
            AndroidColor.WHITE,
            bgColor,
            AndroidColor.TRANSPARENT,
            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            AndroidColor.BLACK,
            Typeface.SANS_SERIF,
        ),
    )
    // 控制栏显示时抬高字幕位置，避免与底部进度条重叠
    view.setBottomPaddingFraction(if (controlsVisible) 0.16f else 0.06f)
}

internal fun buildTrackLabel(format: Format, type: Int, index: Int, strings: PlayerSurfaceStrings): String {
    val langName = formatLanguageName(format.language, strings)
    val explicitLabel = format.label?.trim()?.takeIf { it.isNotBlank() }
    val base = when {
        explicitLabel != null && langName.isNotBlank() && !explicitLabel.contains(langName, ignoreCase = true) ->
            "$explicitLabel ($langName)"
        explicitLabel != null -> explicitLabel
        langName.isNotBlank() -> langName
        type == C.TRACK_TYPE_AUDIO -> "${strings.audioTrackPrefix} ${index + 1}"
        else -> "${strings.subtitleTrackPrefix} ${index + 1}"
    }
    val fmt = formatMimeLabel(format.sampleMimeType)
    return if (fmt.isNotBlank()) "$base ($fmt)" else base
}

private fun formatLanguageName(raw: String?, strings: PlayerSurfaceStrings): String {
    val code = raw?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "und" } ?: return ""
    return when {
        code.startsWith("zh-hans") || code == "chs" || code == "chi" || code == "zho" || code == "sc" -> strings.langZhHans
        code.startsWith("zh-hant") || code == "cht" || code == "tc" -> strings.langZhHant
        code.startsWith("zh") -> strings.langZh
        code.startsWith("ja") || code == "jpn" -> strings.langJa
        code.startsWith("en") || code == "eng" -> strings.langEn
        code.startsWith("ko") || code == "kor" -> strings.langKo
        else -> Locale.forLanguageTag(strings.languageTag).let { displayLocale ->
            Locale.forLanguageTag(code).getDisplayLanguage(displayLocale)
                .takeIf { it.isNotBlank() } ?: code.uppercase()
        }
    }
}

internal fun formatMimeLabel(mime: String?): String = when (mime) {
    MimeTypes.TEXT_SSA -> "ASS/SSA"
    MimeTypes.APPLICATION_SUBRIP -> "SRT"
    MimeTypes.TEXT_VTT -> "WebVTT"
    MimeTypes.APPLICATION_PGS -> "PGS"
    MimeTypes.APPLICATION_VOBSUB -> "VobSub"
    MimeTypes.APPLICATION_TTML -> "TTML"
    MimeTypes.APPLICATION_DVBSUBS -> "DVB"
    MimeTypes.AUDIO_AAC -> "AAC"
    MimeTypes.AUDIO_OPUS -> "Opus"
    MimeTypes.AUDIO_FLAC -> "FLAC"
    MimeTypes.AUDIO_MPEG -> "MP3"
    MimeTypes.AUDIO_VORBIS -> "Vorbis"
    MimeTypes.AUDIO_AC3 -> "AC3"
    MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "EAC3"
    MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
    MimeTypes.AUDIO_TRUEHD -> "TrueHD"
    else -> mime?.substringAfter('/')?.uppercase().orEmpty()
}
