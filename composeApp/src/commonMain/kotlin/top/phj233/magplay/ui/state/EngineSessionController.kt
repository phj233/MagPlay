package top.phj233.magplay.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.engine.TorrentEngine
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.util.SessionPathUtils

/**
 * 负责按需启动、热更新限速与重启应用并发参数的内嵌 libtorrent 会话控制器。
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
        val downloadDir = settingsRepository.resolvedDownloadDir()
        // 启动前自愈因历史目录迁移残留的过期 output_folder，确保删文件与续传定位到新目录
        repairSessionPaths(downloadDir = downloadDir, oldDir = null)
        val cfg = settingsRepository.settings.value.engineConfig
        return engine.ensureStarted(
            downloadDir = downloadDir,
            trackers = trackerRepository.enabledUrls(),
            config = cfg,
        ).onSuccess {
            _appliedConfig.value = cfg
        }
    }

    fun rewriteSessionAfterMigration(oldDir: String, newDir: String) {
        repairSessionPaths(downloadDir = newDir, oldDir = oldDir)
    }

    private fun repairSessionPaths(downloadDir: String, oldDir: String?) {
        val sep = if (downloadDir.contains('\\') && !downloadDir.contains('/')) '\\' else '/'
        val sessionFile = "${downloadDir.trimEnd('/', '\\')}$sep.magplay_session${sep}session.json"
        val raw = PlatformStorage.readFileText(sessionFile) ?: return
        val updated = SessionPathUtils.rewriteSessionJsonOutputFolders(
            sessionJson = raw,
            newDownloadDir = downloadDir,
            oldDownloadDir = oldDir,
            shouldRewrite = { folder -> oldDir != null || !PlatformStorage.directoryExists(folder) },
        ) ?: return
        PlatformStorage.writeFileText(sessionFile, updated)
    }

    suspend fun applyRateLimits(config: EnginePerformanceConfig) {
        engine.updateRateLimits(config.downloadLimitKBps, config.uploadLimitKBps)
    }

    suspend fun activeTaskCount(): Int {
        if (!isRunning) return 0
        return engine.listTasks().getOrDefault(emptyList()).size
    }

    suspend fun reportPlayerState(stateJson: String) {
        engine.reportPlayerState(stateJson)
    }

    suspend fun syncAppSettings(settingsJson: String): String? =
        engine.syncAppSettings(settingsJson)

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
