package top.phj233.magplay.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine

/**
 * 负责按需启动并共享内嵌 librqbit 引擎会话状态。
 */
class EngineSessionController(
    private val engine: TorrentEngine,
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository,
) {
    private val _engineError = MutableStateFlow<String?>(null)
    val engineError: StateFlow<String?> = _engineError.asStateFlow()

    suspend fun ensureReady(): Result<Int> {
        val result = engine.ensureStarted(
            downloadDir = settingsRepository.resolvedDownloadDir(),
            trackers = trackerRepository.enabledUrls(),
        )
        _engineError.value = result.exceptionOrNull()?.message
        return result
    }

    suspend fun shutdown() {
        engine.stop()
    }
}
