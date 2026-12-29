@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package top.phj233.magplay.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.cinterop.useContents
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource
import platform.AVFoundation.AVLayerVideoGravityResize
import platform.AVFoundation.AVLayerVideoGravityResizeAspect
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaCharacteristicAudible
import platform.AVFoundation.AVMediaCharacteristicLegible
import platform.AVFoundation.AVMediaSelectionGroup
import platform.AVFoundation.AVMediaSelectionOption
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVPlayerItemStatusReadyToPlay
import platform.AVFoundation.AVPlayerStatusFailed
import platform.AVFoundation.AVPlayerTimeControlStatusPlaying
import platform.AVFoundation.AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate
import platform.AVFoundation.CMTimeRangeValue
import platform.AVFoundation.asset
import platform.AVFoundation.currentItem
import platform.AVFoundation.currentTime
import platform.AVFoundation.duration
import platform.AVFoundation.error
import platform.AVFoundation.loadedTimeRanges
import platform.AVFoundation.mediaSelectionGroupForMediaCharacteristic
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.presentationSize
import platform.AVFoundation.rate
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVFoundation.selectMediaOption
import platform.AVFoundation.selectedMediaOptionInMediaSelectionGroup
import platform.AVFoundation.status
import platform.AVFoundation.timeControlStatus
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeGetSeconds
import platform.CoreMedia.CMTimeMake
import platform.Foundation.NSURL
import platform.Foundation.NSValue
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_audio_track_prefix
import top.phj233.magplay.generated.resources.player_error_playback_failed
import top.phj233.magplay.generated.resources.player_error_retrying
import top.phj233.magplay.generated.resources.player_subtitle_track_prefix
import top.phj233.magplay.model.PlayerConfig

private const val MAX_RETRY_ATTEMPTS = 12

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
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val currentOnControllerReady by rememberUpdatedState(onControllerReady)
    val audioPrefix by rememberUpdatedState(stringResource(Res.string.player_audio_track_prefix))
    val subtitlePrefix by rememberUpdatedState(stringResource(Res.string.player_subtitle_track_prefix))
    val errRetryingTpl by rememberUpdatedState(stringResource(Res.string.player_error_retrying, "%1\$d", "%2\$d"))
    val errFailedTpl by rememberUpdatedState(stringResource(Res.string.player_error_playback_failed, "%1\$s"))
    var retryCount by remember(streamUrl) { mutableIntStateOf(0) }
    var pendingRetry by remember(streamUrl) { mutableIntStateOf(0) }
    var lastError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var resizeMode by remember(streamUrl) { mutableStateOf(PlayerResizeMode.FIT) }
    var preferredSpeed by remember(streamUrl) { mutableFloatStateOf(1f) }
    var isUserPaused by remember(streamUrl) { mutableStateOf(false) }

    val viewController = remember(streamUrl) {
        val url = NSURL.URLWithString(streamUrl)
        val item = url?.let { AVPlayerItem(uRL = it) }
        val player = item?.let { AVPlayer(playerItem = it) }
        if (initialPositionMs > 0L) {
            player?.seekToTime(CMTimeMake(value = initialPositionMs, timescale = 1000))
        }
        AVPlayerViewController().apply {
            this.player = player
            // 统一交由 Compose Liquid Glass 覆盖层控制，避免与原生控件重叠
            showsPlaybackControls = false
            videoGravity = AVLayerVideoGravityResizeAspect
            player?.play()
        }
    }

    fun readBufferedPositionMs(item: AVPlayerItem?): Long {
        val ranges = item?.loadedTimeRanges ?: return 0L
        var maxEndSec = 0.0
        for (entry in ranges) {
            val value = entry as? NSValue ?: continue
            val endSec = value.CMTimeRangeValue.useContents {
                val startSec = if (start.timescale > 0) start.value.toDouble() / start.timescale.toDouble() else 0.0
                val durSec = if (duration.timescale > 0) duration.value.toDouble() / duration.timescale.toDouble() else 0.0
                startSec + durSec
            }
            if (endSec.isFinite() && endSec > maxEndSec) {
                maxEndSec = endSec
            }
        }
        return (maxEndSec * 1000.0).toLong().coerceAtLeast(0L)
    }

    fun readSelectionTracks(
        item: AVPlayerItem?,
        characteristic: String?,
        fallbackPrefix: String,
    ): Pair<List<MediaTrackInfo>, Boolean> {
        val key = characteristic ?: return emptyList<MediaTrackInfo>() to false
        val group = item?.asset?.mediaSelectionGroupForMediaCharacteristic(key)
            ?: return emptyList<MediaTrackInfo>() to false
        val selectedOption = item.selectedMediaOptionInMediaSelectionGroup(group)
        val tracks = group.options.mapIndexedNotNull { index, raw ->
            val option = raw as? AVMediaSelectionOption ?: return@mapIndexedNotNull null
            val lang = option.extendedLanguageTag.orEmpty()
            val label = option.displayName.takeIf { it.isNotBlank() } ?: "$fallbackPrefix ${index + 1}"
            MediaTrackInfo(
                groupIndex = if (key == AVMediaCharacteristicAudible) 0 else 1,
                trackIndex = index,
                id = "$key:$index:$lang",
                label = label,
                language = lang,
                formatLabel = option.mediaType.orEmpty(),
                isSelected = option == selectedOption,
                isSupported = true,
            )
        }
        return tracks to (selectedOption == null && group.allowsEmptySelection)
    }

    fun emitSnapshot() {
        val player = viewController.player
        val item = player?.currentItem
        val posSec = player?.currentTime()?.let { CMTimeGetSeconds(it) } ?: 0.0
        val durSec = item?.duration?.let { CMTimeGetSeconds(it) } ?: 0.0
        val (videoWidth, videoHeight) = item?.presentationSize?.useContents {
            width.toInt().coerceAtLeast(0) to height.toInt().coerceAtLeast(0)
        } ?: (0 to 0)

        val (audioTracks, _) = readSelectionTracks(item, AVMediaCharacteristicAudible, audioPrefix)
        val (textTracks, isTextDisabled) = readSelectionTracks(item, AVMediaCharacteristicLegible, subtitlePrefix)

        val status = item?.status
        val isFailed = status == AVPlayerItemStatusFailed || player?.status == AVPlayerStatusFailed
        if (status == AVPlayerItemStatusReadyToPlay && retryCount > 0) {
            retryCount = 0
            lastError = null
        } else if (isFailed && lastError == null) {
            val detail = item?.error?.localizedDescription ?: player?.error?.localizedDescription
            if (retryCount < MAX_RETRY_ATTEMPTS) {
                retryCount++
                pendingRetry++
                lastError = errRetryingTpl
                    .replace("%1\$d", retryCount.toString())
                    .replace("%2\$d", MAX_RETRY_ATTEMPTS.toString())
            } else {
                lastError = detail?.takeIf { it.isNotBlank() } ?: errFailedTpl.replace("%1\$s", "AVPlayer")
            }
        }

        val timeStatus = player?.timeControlStatus
        val isPlaying = player != null && !isUserPaused &&
            (timeStatus == AVPlayerTimeControlStatusPlaying ||
                timeStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate)
        val isBuffering = player == null ||
            (status != AVPlayerItemStatusReadyToPlay && !isFailed) ||
            timeStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate

        currentOnSnapshot(
            PlayerUiSnapshot(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                positionMs = if (posSec.isFinite() && posSec > 0.0) (posSec * 1000.0).toLong() else 0L,
                durationMs = if (durSec.isFinite() && durSec > 0.0) (durSec * 1000.0).toLong() else 0L,
                bufferedPositionMs = readBufferedPositionMs(item),
                playbackSpeed = preferredSpeed,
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

    fun selectMediaTrack(characteristic: String?, trackIndex: Int?) {
        val key = characteristic ?: return
        val item = viewController.player?.currentItem ?: return
        val group: AVMediaSelectionGroup = item.asset.mediaSelectionGroupForMediaCharacteristic(key) ?: return
        val option = trackIndex?.let { group.options.getOrNull(it) as? AVMediaSelectionOption }
        if (option != null || group.allowsEmptySelection) {
            item.selectMediaOption(option, group)
            emitSnapshot()
        }
    }

    fun rebuildItemAndPlay(targetPosMs: Long) {
        val player = viewController.player ?: return
        val url = NSURL.URLWithString(streamUrl) ?: return
        val nextItem = AVPlayerItem(uRL = url)
        player.replaceCurrentItemWithPlayerItem(nextItem)
        if (targetPosMs > 0L) {
            player.seekToTime(CMTimeMake(value = targetPosMs, timescale = 1000))
        }
        isUserPaused = false
        player.play()
        if (preferredSpeed != 1f) {
            player.rate = preferredSpeed
        }
    }

    val controller = remember(viewController, streamUrl) {
        object : PlayerController {
            override fun togglePlayPause() {
                val player = viewController.player ?: return
                if (player.timeControlStatus == AVPlayerTimeControlStatusPlaying ||
                    (!isUserPaused && player.timeControlStatus == AVPlayerTimeControlStatusWaitingToPlayAtSpecifiedRate)
                ) {
                    isUserPaused = true
                    player.pause()
                } else {
                    isUserPaused = false
                    player.play()
                    if (preferredSpeed != 1f) {
                        player.rate = preferredSpeed
                    }
                }
                emitSnapshot()
            }

            override fun seekTo(positionMs: Long) {
                val player = viewController.player ?: return
                val durSec = player.currentItem?.duration?.let { CMTimeGetSeconds(it) } ?: 0.0
                val maxMs = if (durSec.isFinite() && durSec > 0.0) (durSec * 1000.0).toLong() else Long.MAX_VALUE
                retryCount = 0
                lastError = null
                player.seekToTime(CMTimeMake(value = positionMs.coerceIn(0L, maxMs), timescale = 1000))
                emitSnapshot()
            }

            override fun seekBy(deltaMs: Long) {
                val currentSec = viewController.player?.currentTime()?.let { CMTimeGetSeconds(it) } ?: 0.0
                val currentMs = if (currentSec.isFinite() && currentSec > 0.0) (currentSec * 1000.0).toLong() else 0L
                seekTo(currentMs + deltaMs)
            }

            override fun setSpeed(speed: Float) {
                preferredSpeed = speed.coerceIn(0.25f, 4f)
                val player = viewController.player
                if (player != null && !isUserPaused && player.timeControlStatus == AVPlayerTimeControlStatusPlaying) {
                    player.rate = preferredSpeed
                }
                emitSnapshot()
            }

            override fun selectAudioTrack(track: MediaTrackInfo) {
                selectMediaTrack(AVMediaCharacteristicAudible, track.trackIndex)
            }

            override fun selectTextTrack(track: MediaTrackInfo) {
                selectMediaTrack(AVMediaCharacteristicLegible, track.trackIndex)
            }

            override fun disableTextTracks() {
                selectMediaTrack(AVMediaCharacteristicLegible, null)
            }

            override fun setResizeMode(mode: PlayerResizeMode) {
                resizeMode = mode
                viewController.videoGravity = when (mode) {
                    PlayerResizeMode.FIT -> AVLayerVideoGravityResizeAspect
                    PlayerResizeMode.ZOOM -> AVLayerVideoGravityResizeAspectFill
                    PlayerResizeMode.FILL -> AVLayerVideoGravityResize
                }
                emitSnapshot()
            }

            override fun retry() {
                val currentSec = viewController.player?.currentTime()?.let { CMTimeGetSeconds(it) } ?: 0.0
                val targetPosMs = if (currentSec.isFinite() && currentSec > 0.0) {
                    (currentSec * 1000.0).toLong()
                } else {
                    initialPositionMs
                }
                retryCount = 0
                lastError = null
                rebuildItemAndPlay(targetPosMs)
                emitSnapshot()
            }
        }
    }

    LaunchedEffect(pendingRetry) {
        if (pendingRetry <= 0) return@LaunchedEffect
        val backoffMs = when {
            retryCount <= 2 -> 1_500L
            retryCount <= 5 -> 3_000L
            else -> 5_000L
        }
        delay(backoffMs.milliseconds)
        if (retryCount <= 0) return@LaunchedEffect
        val currentSec = viewController.player?.currentTime()?.let { CMTimeGetSeconds(it) } ?: 0.0
        val targetPosMs = if (currentSec.isFinite() && currentSec > 0.0) {
            (currentSec * 1000.0).toLong()
        } else {
            initialPositionMs
        }
        rebuildItemAndPlay(targetPosMs)
    }

    DisposableEffect(viewController) {
        currentOnControllerReady(controller)
        onDispose {
            currentOnControllerReady(null)
            viewController.player?.pause()
            viewController.player?.replaceCurrentItemWithPlayerItem(null)
            viewController.player = null
        }
    }

    LaunchedEffect(viewController) {
        while (isActive) {
            emitSnapshot()
            delay(250.milliseconds)
        }
    }

    UIKitView(
        factory = { viewController.view },
        update = {
            val targetGravity = when (resizeMode) {
                PlayerResizeMode.FIT -> AVLayerVideoGravityResizeAspect
                PlayerResizeMode.ZOOM -> AVLayerVideoGravityResizeAspectFill
                PlayerResizeMode.FILL -> AVLayerVideoGravityResize
            }
            if (viewController.videoGravity != targetGravity) {
                viewController.videoGravity = targetGravity
            }
        },
        modifier = modifier,
    )
}
