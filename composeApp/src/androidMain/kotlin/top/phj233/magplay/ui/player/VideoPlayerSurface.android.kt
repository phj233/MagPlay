package top.phj233.magplay.ui.player

import android.graphics.Typeface
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.composeapp.R
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_track_prefix
import top.phj233.magplay.generated.resources.player_error_codec_unsupported
import top.phj233.magplay.generated.resources.player_error_playback_failed
import top.phj233.magplay.generated.resources.player_error_retrying
import top.phj233.magplay.generated.resources.player_lang_en
import top.phj233.magplay.generated.resources.player_lang_ja
import top.phj233.magplay.generated.resources.player_lang_ko
import top.phj233.magplay.generated.resources.player_lang_zh
import top.phj233.magplay.generated.resources.player_lang_zh_hans
import top.phj233.magplay.generated.resources.player_lang_zh_hant
import top.phj233.magplay.generated.resources.player_subtitle_track_prefix
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.PlayerConfig
import java.util.*
import kotlin.time.Duration.Companion.milliseconds
import android.graphics.Color as AndroidColor

private const val MAX_RETRY_ATTEMPTS = 12

private data class PlayerSurfaceStrings(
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

@OptIn(UnstableApi::class)
@Composable
actual fun VideoPlayerSurface(
    streamUrl: String,
    title: String,
    initialPositionMs: Long,
    playerConfig: PlayerConfig,
    controlsVisible: Boolean,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val currentOnControllerReady by rememberUpdatedState(onControllerReady)
    val currentConfig by rememberUpdatedState(playerConfig)
    val surfaceStrings by rememberUpdatedState(
        PlayerSurfaceStrings(
            languageTag = I18n.resolvedLanguage.value.tag,
            audioTrackPrefix = stringResource(Res.string.player_audio_track_prefix),
            subtitleTrackPrefix = stringResource(Res.string.player_subtitle_track_prefix),
            langZhHans = stringResource(Res.string.player_lang_zh_hans),
            langZhHant = stringResource(Res.string.player_lang_zh_hant),
            langZh = stringResource(Res.string.player_lang_zh),
            langJa = stringResource(Res.string.player_lang_ja),
            langEn = stringResource(Res.string.player_lang_en),
            langKo = stringResource(Res.string.player_lang_ko),
            errCodecTpl = stringResource(Res.string.player_error_codec_unsupported, "%1\$s"),
            errRetryingTpl = stringResource(Res.string.player_error_retrying, "%1\$d", "%2\$d"),
            errFailedTpl = stringResource(Res.string.player_error_playback_failed, "%1\$s"),
        ),
    )
    var retryCount by remember(streamUrl) { mutableIntStateOf(0) }
    var pendingRetry by remember(streamUrl) { mutableIntStateOf(0) }
    var lastError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var resizeMode by remember(streamUrl) { mutableStateOf(PlayerResizeMode.FIT) }
    var videoWidth by remember(streamUrl) { mutableIntStateOf(0) }
    var videoHeight by remember(streamUrl) { mutableIntStateOf(0) }
    var audioTracks by remember(streamUrl) { mutableStateOf<List<MediaTrackInfo>>(emptyList()) }
    var textTracks by remember(streamUrl) { mutableStateOf<List<MediaTrackInfo>>(emptyList()) }
    var isTextDisabled by remember(streamUrl) { mutableStateOf(false) }

    val thumbnailProvider = remember(streamUrl) { SeekThumbnailProvider(streamUrl) }
    DisposableEffect(thumbnailProvider) {
        onDispose { thumbnailProvider.release() }
    }

    val player = remember(streamUrl) {
        // 边下边播本地回环连接极快，缩短连接超时并放宽读取等待至 120s，
        // 避免大分片（4~8 MiB）在低速推进时被 30s 超时误杀并重建 MediaItem；
        // 同时降低起播/恢复缓冲门槛、保留 10s 回退缓冲并对齐最近关键帧以加速跳转
        val httpFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(5_000)
            .setReadTimeoutMs(120_000)
            .setAllowCrossProtocolRedirects(true)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_000, 1_500)
            // 保留 60s 回退缓冲，往回拖动/回看已播放内容直接命中内存缓冲不触发重缓冲
            .setBackBuffer(60_000, true)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setLoadControl(loadControl)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(streamUrl))
                if (initialPositionMs > 0L) {
                    seekTo(initialPositionMs)
                }
                playWhenReady = true
                prepare()
            }
    }

    fun refreshTracks(tracks: Tracks = player.currentTracks) {
        val nextAudio = mutableListOf<MediaTrackInfo>()
        val nextText = mutableListOf<MediaTrackInfo>()
        tracks.groups.forEachIndexed { groupIndex, group ->
            val type = group.type
            if (type != C.TRACK_TYPE_AUDIO && type != C.TRACK_TYPE_TEXT) return@forEachIndexed
            for (trackIndex in 0 until group.length) {
                val format = group.getTrackFormat(trackIndex)
                val info = MediaTrackInfo(
                    groupIndex = groupIndex,
                    trackIndex = trackIndex,
                    id = format.id ?: "$groupIndex:$trackIndex",
                    label = buildTrackLabel(
                        format,
                        type,
                        if (type == C.TRACK_TYPE_AUDIO) nextAudio.size else nextText.size,
                        surfaceStrings,
                    ),
                    language = format.language.orEmpty(),
                    formatLabel = formatMimeLabel(format.sampleMimeType),
                    isSelected = group.isTrackSelected(trackIndex),
                    isSupported = group.isTrackSupported(trackIndex),
                )
                if (type == C.TRACK_TYPE_AUDIO) {
                    nextAudio.add(info)
                } else {
                    nextText.add(info)
                }
            }
        }
        audioTracks = nextAudio
        textTracks = nextText
        isTextDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
    }

    fun emitSnapshot() {
        currentOnSnapshot(
            PlayerUiSnapshot(
                isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
                isBuffering = player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_IDLE,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                playbackSpeed = player.playbackParameters.speed,
                videoWidth = videoWidth,
                videoHeight = videoHeight,
                resizeMode = resizeMode,
                audioTracks = audioTracks,
                textTracks = textTracks,
                isTextTrackDisabled = isTextDisabled,
                errorMessage = lastError,
            ),
        )
    }

    val controller = remember(player, thumbnailProvider) {
        object : PlayerController {
            override fun togglePlayPause() {
                if (player.isPlaying) player.pause() else player.play()
                emitSnapshot()
            }

            override fun seekTo(positionMs: Long) {
                val max = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                // 跳转新时间点时立即清除旧位置的等待/重试状态，避免旧重试任务误重置播放位置
                retryCount = 0
                lastError = null
                player.seekTo(positionMs.coerceIn(0L, max))
                emitSnapshot()
            }

            override fun seekBy(deltaMs: Long) {
                seekTo(player.currentPosition + deltaMs)
            }

            override fun setSpeed(speed: Float) {
                player.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 4f))
                emitSnapshot()
            }

            override fun selectAudioTrack(track: MediaTrackInfo) {
                val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)))
                    .build()
                refreshTracks()
                emitSnapshot()
            }

            override fun selectTextTrack(track: MediaTrackInfo) {
                val group = player.currentTracks.groups.getOrNull(track.groupIndex) ?: return
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(track.trackIndex)))
                    .build()
                refreshTracks()
                emitSnapshot()
            }

            override fun disableTextTracks() {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                refreshTracks()
                emitSnapshot()
            }

            override fun setResizeMode(mode: PlayerResizeMode) {
                resizeMode = mode
                emitSnapshot()
            }

            override fun retry() {
                retryCount = 0
                lastError = null
                val targetPos = player.currentPosition.takeIf { it > 0L } ?: initialPositionMs
                player.setMediaItem(MediaItem.fromUri(streamUrl))
                if (targetPos > 0L) player.seekTo(targetPos)
                player.playWhenReady = true
                player.prepare()
                emitSnapshot()
            }

            override suspend fun loadPreviewFrame(positionMs: Long): ImageBitmap? {
                if (!currentConfig.enableSeekPreviewThumbnail) return null
                return thumbnailProvider.getFrame(positionMs)
            }
        }
    }

    // 首片或文件尾索引尚未拉取完成时退避重试，避免短暂报错后永久停留在黑屏
    LaunchedEffect(pendingRetry) {
        if (pendingRetry <= 0) return@LaunchedEffect
        val backoffMs = when {
            retryCount <= 2 -> 1_500L
            retryCount <= 5 -> 3_000L
            else -> 5_000L
        }
        delay(backoffMs.milliseconds)
        if (retryCount <= 0) return@LaunchedEffect
        val targetPos = player.currentPosition.takeIf { it > 0L } ?: initialPositionMs
        player.setMediaItem(MediaItem.fromUri(streamUrl))
        if (targetPos > 0L) player.seekTo(targetPos)
        player.playWhenReady = true
        player.prepare()
    }

    DisposableEffect(player) {
        currentOnControllerReady(controller)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    retryCount = 0
                    lastError = null
                    refreshTracks()
                }
                emitSnapshot()
            }

            override fun onTracksChanged(tracks: Tracks) {
                refreshTracks(tracks)
                emitSnapshot()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
                emitSnapshot()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = emitSnapshot()

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) = emitSnapshot()

            override fun onPlayerError(error: PlaybackException) {
                val isCodecError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                val s = surfaceStrings
                if (isCodecError) {
                    lastError = s.errCodecTpl.replace("%1\$s", error.errorCodeName)
                } else if (retryCount < MAX_RETRY_ATTEMPTS) {
                    retryCount++
                    pendingRetry++
                    lastError = s.errRetryingTpl
                        .replace("%1\$d", retryCount.toString())
                        .replace("%2\$d", MAX_RETRY_ATTEMPTS.toString())
                } else {
                    lastError = error.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: s.errFailedTpl.replace("%1\$s", error.errorCodeName)
                }
                emitSnapshot()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            currentOnControllerReady(null)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            emitSnapshot()
            delay(250.milliseconds)
        }
    }

    AndroidView(
        factory = { ctx ->
            // 使用 TextureView 确保视频帧在 Compose layerBackdrop 与圆角裁剪下正常合成
            val view = LayoutInflater.from(ctx)
                .inflate(R.layout.magplay_player_view, null, false) as PlayerView
            view.player = player
            applySubtitleConfig(view.subtitleView, playerConfig, controlsVisible)
            view
        },
        update = { view ->
            if (view.player != player) {
                view.player = player
            }
            val targetResize = when (resizeMode) {
                PlayerResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                PlayerResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                PlayerResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            if (view.resizeMode != targetResize) {
                view.resizeMode = targetResize
            }
            applySubtitleConfig(view.subtitleView, playerConfig, controlsVisible)
        },
        modifier = modifier,
    )
}

/**
 * 针对 MKV 内嵌中文 ASS/SSA 与 SRT 字幕配置清晰的系统 CJK 回退字体、样式开关与控制栏避让距离。
 */
@OptIn(UnstableApi::class)
private fun applySubtitleConfig(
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

private fun buildTrackLabel(format: Format, type: Int, index: Int, strings: PlayerSurfaceStrings): String {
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
        else -> {
            val displayLocale = Locale.forLanguageTag(strings.languageTag)
            Locale.forLanguageTag(code).getDisplayLanguage(displayLocale)
                .takeIf { it.isNotBlank() } ?: code.uppercase()
        }
    }
}

private fun formatMimeLabel(mime: String?): String = when (mime) {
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
