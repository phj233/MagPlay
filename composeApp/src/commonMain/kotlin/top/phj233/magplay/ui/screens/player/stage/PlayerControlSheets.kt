package top.phj233.magplay.ui.screens.player.stage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.model.TorrentFileInfo
import top.phj233.magplay.ui.player.MediaTrackInfo
import top.phj233.magplay.ui.player.PlayerResizeMode
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.material.GlassMaterials
import org.jetbrains.compose.resources.stringResource
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.player_sheet_audio
import top.phj233.magplay.generated.resources.player_sheet_episodes
import top.phj233.magplay.generated.resources.player_sheet_settings
import top.phj233.magplay.generated.resources.player_sheet_speed
import top.phj233.magplay.generated.resources.player_sheet_subtitles

internal enum class PlayerSheetType {
    NONE,
    SUBTITLES,
    AUDIO,
    SPEED,
    EPISODES,
    SETTINGS,
}

/**
 * 播放器交互面板宿主：
 * - 全屏模式使用右侧滑入的轻量暗色毛玻璃侧边面板（左侧视频保持清晰可见）
 * - 小窗模式使用暗色玻璃底部弹层，统一保持视频沉浸配色，不随浅色主题突兀发白
 */
@Composable
internal fun PlayerControlSheetHost(
    activeSheet: PlayerSheetType,
    isFullscreen: Boolean,
    backdrop: Backdrop,
    textTracks: List<MediaTrackInfo>,
    isTextTrackDisabled: Boolean,
    audioTracks: List<MediaTrackInfo>,
    currentSpeed: Float,
    resizeMode: PlayerResizeMode,
    episodes: List<TorrentFileInfo>,
    currentFileIndex: Int,
    playerConfig: PlayerConfig,
    onDismiss: () -> Unit,
    onSelectSubtitle: (MediaTrackInfo?) -> Unit,
    onSelectAudio: (MediaTrackInfo) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectResizeMode: (PlayerResizeMode) -> Unit,
    onSelectEpisode: (TorrentFileInfo) -> Unit,
    onSwitchSheet: (PlayerSheetType) -> Unit,
    onUpdateConfig: ((PlayerConfig) -> PlayerConfig) -> Unit,
) {
    val panelTitle = when (activeSheet) {
        PlayerSheetType.SUBTITLES -> stringResource(Res.string.player_sheet_subtitles)
        PlayerSheetType.AUDIO -> stringResource(Res.string.player_sheet_audio)
        PlayerSheetType.SPEED -> stringResource(Res.string.player_sheet_speed)
        PlayerSheetType.EPISODES -> stringResource(Res.string.player_sheet_episodes)
        PlayerSheetType.SETTINGS -> stringResource(Res.string.player_sheet_settings)
        PlayerSheetType.NONE -> ""
    }

    val panelBody: @Composable () -> Unit = {
        when (activeSheet) {
            PlayerSheetType.SUBTITLES -> PlayerSubtitleContent(
                textTracks = textTracks,
                isTextTrackDisabled = isTextTrackDisabled,
                playerConfig = playerConfig,
                onSelectSubtitle = onSelectSubtitle,
                onUpdateConfig = onUpdateConfig,
                onDone = onDismiss,
            )
            PlayerSheetType.AUDIO -> PlayerAudioContent(
                audioTracks = audioTracks,
                onSelectAudio = onSelectAudio,
                onDone = onDismiss,
            )
            PlayerSheetType.SPEED -> PlayerSpeedContent(
                currentSpeed = currentSpeed,
                onSelectSpeed = onSelectSpeed,
                onDone = onDismiss,
            )
            PlayerSheetType.EPISODES -> PlayerEpisodesContent(
                episodes = episodes,
                currentFileIndex = currentFileIndex,
                onSelectEpisode = onSelectEpisode,
                onDone = onDismiss,
            )
            PlayerSheetType.SETTINGS -> PlayerSettingsContent(
                resizeMode = resizeMode,
                subtitleCount = textTracks.size,
                isTextTrackDisabled = isTextTrackDisabled,
                playerConfig = playerConfig,
                onSelectResizeMode = onSelectResizeMode,
                onOpenSubtitles = { onSwitchSheet(PlayerSheetType.SUBTITLES) },
                onUpdateConfig = onUpdateConfig,
            )
            PlayerSheetType.NONE -> Unit
        }
    }

    if (isFullscreen) {
        PlayerSidePanel(
            show = activeSheet != PlayerSheetType.NONE,
            title = panelTitle,
            onDismiss = onDismiss,
        ) {
            panelBody()
        }
    } else {
        GlassBottomSheet(
            show = activeSheet != PlayerSheetType.NONE,
            backdrop = backdrop,
            title = panelTitle,
            containerColor = PlayerPanelFill,
            material = GlassMaterials.popupViewGlass(isDark = true),
            onDismissRequest = onDismiss,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp),
            ) {
                panelBody()
            }
        }
    }
}
