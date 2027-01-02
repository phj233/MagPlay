package top.phj233.magplay.ui.player

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.openani.mediamp.MediaStatus
import org.openani.mediamp.PlayerState
import org.openani.mediamp.features.AspectRatioMode
import org.openani.mediamp.features.Buffering
import org.openani.mediamp.features.FramePreview
import org.openani.mediamp.features.MediaMetadata
import org.openani.mediamp.features.PlaybackSpeed
import org.openani.mediamp.features.VideoAspectRatio
import org.openani.mediamp.metadata.AudioTrack
import org.openani.mediamp.metadata.SubtitleTrack
import org.openani.mediamp.mpv.MPVHandle
import org.openani.mediamp.mpv.MpvMediampPlayer
import org.openani.mediamp.mpv.MpvMediampPlayerFactory
import org.openani.mediamp.mpv.compose.MpvMediampPlayerSurface
import org.openani.mediamp.playUri
import org.openani.mediamp.togglePlayWhenReady
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_track_prefix
import top.phj233.magplay.generated.resources.player_error_playback_failed
import top.phj233.magplay.generated.resources.player_error_retrying
import top.phj233.magplay.generated.resources.player_subtitle_track_prefix
import top.phj233.magplay.model.PlayerConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.time.Duration.Companion.milliseconds

private const val MPV_MAX_RETRY_ATTEMPTS = 12

/**
 * 桌面端内嵌 libmpv 播放器（通过 MediaMP 零拷贝 GPU 纹理直入 Compose Skia Canvas，
 * 完整支持 Liquid Glass 覆层、手势、倍速、音轨/字幕切换、画面比例与缩略图预览）。
 */
@Composable
internal fun EmbeddedMpvPlayerSurface(
    streamUrl: String,
    initialPositionMs: Long,
    playerConfig: PlayerConfig,
    onSnapshot: (PlayerUiSnapshot) -> Unit,
    onControllerReady: (PlayerController?) -> Unit,
    onFallbackToExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val currentConfig by rememberUpdatedState(playerConfig)
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val currentOnControllerReady by rememberUpdatedState(onControllerReady)
    val currentOnFallback by rememberUpdatedState(onFallbackToExternal)
    val audioPrefix by rememberUpdatedState(stringResource(Res.string.player_audio_track_prefix))
    val subtitlePrefix by rememberUpdatedState(stringResource(Res.string.player_subtitle_track_prefix))
    val errRetryingTpl by rememberUpdatedState(stringResource(Res.string.player_error_retrying, "%1\$d", "%2\$d"))
    val errFailedTpl by rememberUpdatedState(stringResource(Res.string.player_error_playback_failed, "%1\$s"))

    val playerResult = remember {
        try {
            val created = MpvMediampPlayerFactory().create(
                context = Unit,
                parentCoroutineContext = scope.coroutineContext,
                configureOptions = { handle ->
                    handle.option("hwdec", "auto-safe")
                    handle.option("cache", "yes")
                    handle.option("demuxer-max-bytes", "64MiB")
                    handle.option("demuxer-max-back-bytes", "32MiB")
                    handle.option("network-timeout", "30")
                    handle.option("keep-open", "yes")
                    handle.option("sub-auto", "no")
                    applySubtitleOptions(handle, currentConfig)
                },
            )
            Result.success(created)
        } catch (err: Throwable) {
            Result.failure<MpvMediampPlayer>(err)
        }
    }

    val player = playerResult.getOrNull()
    if (player == null) {
        val reason = playerResult.exceptionOrNull()?.message ?: "libmpv init failed"
        LaunchedEffect(reason) {
            currentOnControllerReady(null)
            currentOnFallback(reason)
        }
        return
    }

    DisposableEffect(player) {
        onDispose {
            currentOnControllerReady(null)
            try {
                player.close()
            } catch (_: Throwable) {
            }
        }
    }

    // 字幕参数实时同步到活跃 MPVHandle
    LaunchedEffect(
        player,
        playerConfig.subtitleIgnoreEmbeddedStyles,
        playerConfig.subtitleScalePercent,
        playerConfig.subtitleShowBackground,
    ) {
        val handle = player.impl as? MPVHandle ?: return@LaunchedEffect
        handle.setPropertyString("sub-ass-override", if (playerConfig.subtitleIgnoreEmbeddedStyles) "force" else "yes")
        handle.setPropertyDouble("sub-scale", (playerConfig.subtitleScalePercent.coerceIn(70, 160) / 100.0))
        handle.setPropertyString("sub-back-color", if (playerConfig.subtitleShowBackground) "#80000000" else "#00000000")
    }

    val metadataFeature = remember(player) { player.features[MediaMetadata] }
    val speedFeature = remember(player) { player.features[PlaybackSpeed] }
    val aspectFeature = remember(player) { player.features[VideoAspectRatio] }
    val bufferingFeature = remember(player) { player.features[Buffering] }
    val previewFeature = remember(player) { player.features[FramePreview] }

    var retryCount by remember(streamUrl) { mutableIntStateOf(0) }
    var retryTrigger by remember(streamUrl) { mutableIntStateOf(0) }
    var lastError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var audioCandidates by remember(player) { mutableStateOf<List<AudioTrack>>(emptyList()) }
    var selectedAudio by remember(player) { mutableStateOf<AudioTrack?>(null) }
    var subCandidates by remember(player) { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var selectedSub by remember(player) { mutableStateOf<SubtitleTrack?>(null) }
    var bufferedPosMs by remember(player) { mutableLongStateOf(0L) }
    var currentSpeed by remember(player) { mutableFloatStateOf(1f) }
    var resizeMode by remember(player) { mutableStateOf(PlayerResizeMode.FIT) }

    val controller = remember(player, streamUrl) {
        object : PlayerController {
            override fun togglePlayPause() {
                player.togglePlayWhenReady()
            }

            override fun seekTo(positionMs: Long) {
                player.seekTo(positionMs.coerceAtLeast(0L))
            }

            override fun seekBy(deltaMs: Long) {
                player.skip(deltaMs)
            }

            override fun setSpeed(speed: Float) {
                val safe = speed.coerceIn(0.25f, 4f)
                speedFeature?.set(safe)
                currentSpeed = safe
            }

            override fun selectAudioTrack(track: MediaTrackInfo) {
                val target = audioCandidates.firstOrNull { it.id == track.id } ?: return
                metadataFeature?.audioTracks?.select(target)
            }

            override fun selectTextTrack(track: MediaTrackInfo) {
                val target = subCandidates.firstOrNull { it.id == track.id } ?: return
                metadataFeature?.subtitleTracks?.select(target)
            }

            override fun disableTextTracks() {
                metadataFeature?.subtitleTracks?.select(null)
            }

            override fun setResizeMode(mode: PlayerResizeMode) {
                resizeMode = mode
                val mapped = when (mode) {
                    PlayerResizeMode.FIT -> AspectRatioMode.FIT
                    PlayerResizeMode.FILL -> AspectRatioMode.STRETCH
                    PlayerResizeMode.ZOOM -> AspectRatioMode.CROP
                }
                aspectFeature?.setMode(mapped)
            }

            override fun retry() {
                retryCount = 0
                lastError = null
                retryTrigger++
            }

            override suspend fun loadPreviewFrame(positionMs: Long): ImageBitmap? {
                val feature = previewFeature ?: return null
                return try {
                    val frame = feature.getPreviewFrame(positionMs.coerceAtLeast(0L), 240, 135) ?: return null
                    withContext(Dispatchers.Default) {
                        argbPixelsToImageBitmap(frame.pixels, frame.width, frame.height)
                    }
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }

    LaunchedEffect(controller) {
        currentOnControllerReady(controller)
    }

    // 收集音轨、字幕、缓冲进度与倍速
    LaunchedEffect(metadataFeature) {
        metadataFeature?.audioTracks?.candidates?.collect { audioCandidates = it }
    }
    LaunchedEffect(metadataFeature) {
        metadataFeature?.audioTracks?.selected?.collect { selectedAudio = it }
    }
    LaunchedEffect(metadataFeature) {
        metadataFeature?.subtitleTracks?.candidates?.collect { subCandidates = it }
    }
    LaunchedEffect(metadataFeature) {
        metadataFeature?.subtitleTracks?.selected?.collect { selectedSub = it }
    }
    LaunchedEffect(bufferingFeature) {
        bufferingFeature?.bufferedPositionMillis?.collect { pos ->
            bufferedPosMs = if (pos > 0L) pos else 0L
        }
    }
    LaunchedEffect(speedFeature) {
        speedFeature?.valueFlow?.collect { currentSpeed = it }
    }

    // 加载流媒体并在首尾分片尚未落盘时按退避策略自动重试
    LaunchedEffect(player, streamUrl, retryTrigger) {
        val resumeAt = if (retryTrigger == 0) initialPositionMs else player.currentPositionMillis.value
        try {
            lastError = null
            player.playUri(
                uri = streamUrl,
                playWhenReady = true,
                startPositionMillis = resumeAt.coerceAtLeast(0L),
            )
            retryCount = 0
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            if (retryCount < MPV_MAX_RETRY_ATTEMPTS) {
                retryCount++
                lastError = errRetryingTpl
                    .replace("%1\$d", retryCount.toString())
                    .replace("%2\$d", MPV_MAX_RETRY_ATTEMPTS.toString())
                val backoffMs = (1_000L * retryCount).coerceAtMost(4_000L)
                delay(backoffMs.milliseconds)
                retryTrigger++
            } else {
                lastError = err.message?.takeIf { it.isNotBlank() }
                    ?: errFailedTpl.replace("%1\$s", err.javaClass.simpleName)
            }
        }
    }

    val audioTrackInfos = remember(audioCandidates, selectedAudio, audioPrefix) {
        audioCandidates.mapIndexed { idx, track ->
            MediaTrackInfo(
                groupIndex = 0,
                trackIndex = idx,
                id = track.id,
                label = track.name?.takeIf { it.isNotBlank() }
                    ?: track.labels.firstOrNull()?.value?.takeIf { it.isNotBlank() }
                    ?: "$audioPrefix ${idx + 1}",
                language = track.labels.firstOrNull()?.language.orEmpty(),
                formatLabel = "",
                isSelected = selectedAudio?.id == track.id,
                isSupported = true,
            )
        }
    }
    val textTrackInfos = remember(subCandidates, selectedSub, subtitlePrefix) {
        subCandidates.mapIndexed { idx, track ->
            MediaTrackInfo(
                groupIndex = 1,
                trackIndex = idx,
                id = track.id,
                label = track.labels.firstOrNull()?.value?.takeIf { it.isNotBlank() }
                    ?: track.language?.takeIf { it.isNotBlank() }
                    ?: "$subtitlePrefix ${idx + 1}",
                language = track.language.orEmpty(),
                formatLabel = "",
                isSelected = selectedSub?.id == track.id,
                isSupported = true,
            )
        }
    }
    val latestAudioTracks by rememberUpdatedState(audioTrackInfos)
    val latestTextTracks by rememberUpdatedState(textTrackInfos)

    // 定期汇总播放快照回传给小窗 / 全屏 Liquid Glass 控制层（轨道列表仅在变更时重建）
    LaunchedEffect(player) {
        while (isActive) {
            val st: PlayerState = player.state.value
            val props = player.mediaProperties.value
            val statusErr = (st.mediaStatus as? MediaStatus.Error)?.error?.message
            val isOpening = st.mediaStatus is MediaStatus.Opening
            if (st.mediaStatus is MediaStatus.Ready && !st.isBuffering && retryCount > 0) {
                retryCount = 0
                lastError = null
            }
            currentOnSnapshot(
                PlayerUiSnapshot(
                    isPlaying = st.playWhenReady && st.mediaStatus !is MediaStatus.Ended && st.mediaStatus !is MediaStatus.Error,
                    isBuffering = isOpening || st.isBuffering,
                    positionMs = player.currentPositionMillis.value.coerceAtLeast(0L),
                    durationMs = (props?.durationMillis ?: 0L).coerceAtLeast(0L),
                    bufferedPositionMs = bufferedPosMs,
                    playbackSpeed = currentSpeed,
                    videoWidth = (props?.videoWidth ?: 0).coerceAtLeast(0),
                    videoHeight = (props?.videoHeight ?: 0).coerceAtLeast(0),
                    resizeMode = resizeMode,
                    audioTracks = latestAudioTracks,
                    textTracks = latestTextTracks,
                    isTextTrackDisabled = selectedSub == null,
                    errorMessage = lastError ?: statusErr,
                ),
            )
            delay(250.milliseconds)
        }
    }

    MpvMediampPlayerSurface(
        player = player,
        modifier = modifier,
    )
}

private fun applySubtitleOptions(handle: MPVHandle, config: PlayerConfig) {
    handle.option("sub-ass-override", if (config.subtitleIgnoreEmbeddedStyles) "force" else "yes")
    handle.option("sub-scale", (config.subtitleScalePercent.coerceIn(70, 160) / 100.0).toString())
    handle.option("sub-back-color", if (config.subtitleShowBackground) "#80000000" else "#00000000")
}

private fun argbPixelsToImageBitmap(pixels: IntArray, width: Int, height: Int): ImageBitmap? {
    val count = width * height
    if (width <= 0 || height <= 0 || pixels.size < count) return null
    val bytes = ByteArray(count * 4)
    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels, 0, count)
    val bitmap = Bitmap()
    val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.UNPREMUL)
    if (!bitmap.allocPixels(info)) return null
    bitmap.installPixels(info, bytes, width * 4)
    return bitmap.asComposeImageBitmap()
}
