package top.phj233.magplay.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.EnginePerformanceConfig

/**
 * 负责按需启动、热更新限速与重启应用并发参数的内嵌 librqbit 会话控制器。
 */
class EngineSessionController(
    private val engine: TorrentEngine,
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository,
) {
    private val _appliedConfig = MutableStateFlow<EnginePerformanceConfig?>(null)
    val appliedConfig: StateFlow<EnginePerformanceConfig?> = _appliedConfig.asStateFlow()

    val isRunning: Boolean
        get() = engine.streamBaseUrl != null

    suspend fun ensureReady(): Result<Int> {
        val cfg = settingsRepository.settings.value.engineConfig
        return engine.ensureStarted(
            downloadDir = settingsRepository.resolvedDownloadDir(),
            trackers = trackerRepository.enabledUrls(),
            config = cfg,
        ).onSuccess {
            _appliedConfig.value = cfg
        }
    }

    suspend fun applyRateLimits(config: EnginePerformanceConfig) {
        engine.updateRateLimits(config.downloadLimitKBps, config.uploadLimitKBps)
    }

    suspend fun activeTaskCount(): Int {
        if (!isRunning) return 0
        return engine.listTasks().getOrDefault(emptyList()).size
    }

    suspend fun restartWithCurrentConfig(): Result<Int> {
        engine.stop()
        _appliedConfig.value = null
        return ensureReady()
    }

    suspend fun shutdown() {
        engine.stop()
        _appliedConfig.value = null
    }
}
