package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.DefaultTrackers
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.model.TrackerEntry

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val trackerRepository: TrackerRepository,
    private val sessionController: EngineSessionController,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val trackers: StateFlow<List<TrackerEntry>> = trackerRepository.trackers
    val appliedEngineConfig: StateFlow<EnginePerformanceConfig?> = sessionController.appliedConfig

    private val _isRestartingEngine = MutableStateFlow(false)
    val isRestartingEngine: StateFlow<Boolean> = _isRestartingEngine.asStateFlow()

    private var hotReloadJob: Job? = null

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        autoSyncTrackersIfDue()
    }

    fun setThemeMode(mode: ThemeMode) = settingsRepository.update { it.copy(themeMode = mode) }

    fun setDownloadDir(path: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val oldDir = settingsRepository.resolvedDownloadDir()
            val newDir = PlatformStorage.ensureMagPlayDir(path)
            if (oldDir != newDir) {
                val wasRunning = sessionController.isRunning
                // 迁移前先停止引擎以刷盘 session.json 并释放旧目录句柄
                if (wasRunning) {
                    sessionController.shutdown()
                }
                val migrated = PlatformStorage.migrateDirectory(oldDir, newDir)
                sessionController.rewriteSessionAfterMigration(oldDir, newDir)
                settingsRepository.update { it.copy(downloadDirectory = newDir) }
                val restartError = if (wasRunning) {
                    sessionController.ensureReady().exceptionOrNull()?.message
                } else {
                    null
                }
                _statusMessage.value = migrated.fold(
                    onSuccess = { count ->
                        val base = if (count > 0) "已迁移 $count 个文件到 $newDir" else "下载目录已更新：$newDir"
                        if (restartError != null) "$base（引擎重启失败：$restartError）" else base
                    },
                    onFailure = { err ->
                        "目录已切换，但迁移部分文件失败：${err.message}"
                    },
                )
            } else {
                settingsRepository.update { it.copy(downloadDirectory = newDir) }
                _statusMessage.value = "下载目录未变更：$newDir"
            }
        }
    }

    fun updateGlassConfig(transform: (GlassConfig) -> GlassConfig) {
        settingsRepository.update { it.copy(glassConfig = transform(it.glassConfig)) }
    }

    fun resetGlassConfig() {
        settingsRepository.update { it.copy(glassConfig = GlassConfig()) }
        _statusMessage.value = "已恢复推荐 Glass 参数"
    }

    fun updatePlayerConfig(transform: (PlayerConfig) -> PlayerConfig) {
        settingsRepository.update { it.copy(playerConfig = transform(it.playerConfig)) }
    }

    fun resetPlayerConfig() {
        settingsRepository.update { it.copy(playerConfig = PlayerConfig()) }
        _statusMessage.value = "已恢复默认播放与手势参数"
    }

    fun updateEngineConfig(
        hotApplyLimits: Boolean = false,
        transform: (EnginePerformanceConfig) -> EnginePerformanceConfig,
    ) {
        var nextConfig = settingsRepository.settings.value.engineConfig
        settingsRepository.update {
            nextConfig = transform(it.engineConfig)
            it.copy(engineConfig = nextConfig)
        }
        if (!sessionController.isRunning) return

        if (hotApplyLimits) {
            viewModelScope.launch {
                sessionController.applyRateLimits(nextConfig)
            }
            return
        }

        // libtorrent 并发拓扑参数不可原地修改：空队列时防抖自动热重载，有活跃任务时提示用户手动重启以免打断播放
        val applied = sessionController.appliedConfig.value
        if (applied != null && nextConfig.hasSameRuntimeTopology(applied)) {
            hotReloadJob?.cancel()
            return
        }
        hotReloadJob?.cancel()
        hotReloadJob = viewModelScope.launch {
            delay(500.milliseconds)
            if (sessionController.activeTaskCount() == 0 && !_isRestartingEngine.value) {
                _isRestartingEngine.value = true
                sessionController.restartWithCurrentConfig()
                    .onSuccess { _statusMessage.value = "已热更新并发参数" }
                    .onFailure { err -> _statusMessage.value = "热更新失败：${err.message}" }
                _isRestartingEngine.value = false
            }
        }
    }

    fun resetEngineConfig() {
        val defaults = EnginePerformanceConfig()
        settingsRepository.update { it.copy(engineConfig = defaults) }
        if (sessionController.isRunning) {
            viewModelScope.launch {
                sessionController.applyRateLimits(defaults)
                val applied = sessionController.appliedConfig.value
                if (applied != null && !defaults.hasSameRuntimeTopology(applied) && sessionController.activeTaskCount() == 0) {
                    restartEngine()
                }
            }
        }
        _statusMessage.value = "已恢复默认并发参数"
    }

    fun restartEngine() {
        hotReloadJob?.cancel()
        if (_isRestartingEngine.value) return
        viewModelScope.launch {
            _isRestartingEngine.value = true
            sessionController.restartWithCurrentConfig()
                .onSuccess { port -> _statusMessage.value = "引擎已重启并应用新并发参数（端口 $port）" }
                .onFailure { err -> _statusMessage.value = "重启引擎失败：${err.message}" }
            _isRestartingEngine.value = false
        }
    }

    fun importTrackersFromUrl(url: String) {
        viewModelScope.launch {
            _statusMessage.value = "正在从 URL 导入 TrackerList..."
            trackerRepository.importFromUrl(url)
                .onSuccess { count -> _statusMessage.value = "已导入并持久化 $count 个新 Tracker" }
                .onFailure { err -> _statusMessage.value = "导入失败: ${err.message}" }
        }
    }

    fun exportTrackersText(): String = trackerRepository.exportText()

    fun setAutoDetectClipboard(enabled: Boolean) =
        settingsRepository.update { it.copy(autoDetectClipboard = enabled) }

    fun addTrackers(rawInput: String) {
        val added = trackerRepository.addTrackers(rawInput)
        _statusMessage.value = if (added > 0) "已添加 $added 个 Tracker" else "未检测到新的有效 Tracker"
    }

    fun toggleTracker(url: String) = trackerRepository.toggle(url)

    fun removeTracker(url: String) = trackerRepository.remove(url)

    fun resetTrackers() {
        trackerRepository.resetDefaults()
        _statusMessage.value = "已恢复默认 Tracker 列表"
    }

    fun fetchBestTrackers() {
        viewModelScope.launch {
            _statusMessage.value = "正在拉取公共 Tracker 列表..."
            trackerRepository.fetchBestTrackers()
                .onSuccess { count ->
                    settingsRepository.update { it.copy(lastTrackerSyncMs = PlatformStorage.currentEpochMs()) }
                    _statusMessage.value = "已同步并新增 $count 个 Tracker"
                }
                .onFailure { err -> _statusMessage.value = "同步失败: ${err.message}" }
        }
    }

    /**
     * 更新公共 TrackerList 自动订阅开关与 URL，并按需立即执行一次同步。
     */
    fun updateTrackerSubscription(enabled: Boolean, url: String, syncNow: Boolean) {
        val targetUrl = url.trim().ifBlank { DefaultTrackers.BEST_TRACKERS_URL }
        settingsRepository.update {
            it.copy(
                autoUpdateTrackers = enabled,
                trackerSubscriptionUrl = targetUrl,
            )
        }
        if (!syncNow) {
            _statusMessage.value = if (enabled) "已开启 TrackerList 自动订阅更新" else "已关闭 TrackerList 自动订阅更新"
            return
        }
        viewModelScope.launch {
            _statusMessage.value = "正在同步订阅 TrackerList..."
            trackerRepository.importFromUrl(targetUrl)
                .onSuccess { count ->
                    settingsRepository.update { it.copy(lastTrackerSyncMs = PlatformStorage.currentEpochMs()) }
                    _statusMessage.value = "订阅同步完成，新增 $count 个 Tracker"
                }
                .onFailure { err -> _statusMessage.value = "订阅同步失败: ${err.message}" }
        }
    }

    private fun autoSyncTrackersIfDue() {
        val current = settingsRepository.settings.value
        if (!current.autoUpdateTrackers) return
        val now = PlatformStorage.currentEpochMs()
        if (now - current.lastTrackerSyncMs < AUTO_TRACKER_SYNC_INTERVAL_MS) return
        val targetUrl = current.trackerSubscriptionUrl.trim().ifBlank { DefaultTrackers.BEST_TRACKERS_URL }
        viewModelScope.launch(Dispatchers.Default) {
            trackerRepository.importFromUrl(targetUrl)
                .onSuccess {
                    settingsRepository.update { it.copy(lastTrackerSyncMs = PlatformStorage.currentEpochMs()) }
                }
        }
    }

    fun consumeMessage() {
        _statusMessage.value = null
    }

    private companion object {
        // 默认每 24 小时静默刷新一次公共 TrackerList 订阅
        const val AUTO_TRACKER_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
