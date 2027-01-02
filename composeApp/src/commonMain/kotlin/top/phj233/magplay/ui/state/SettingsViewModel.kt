package top.phj233.magplay.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.getString
import top.phj233.magplay.data.PlatformStorage
import top.phj233.magplay.data.SettingsRepository
import top.phj233.magplay.data.TrackerRepository
import top.phj233.magplay.generated.resources.Res
import top.phj233.magplay.generated.resources.vm_download_dir_migrate_failed
import top.phj233.magplay.generated.resources.vm_download_dir_restart_failed
import top.phj233.magplay.generated.resources.vm_download_dir_unchanged
import top.phj233.magplay.generated.resources.vm_download_dir_updated
import top.phj233.magplay.generated.resources.vm_engine_hot_reload_failed
import top.phj233.magplay.generated.resources.vm_engine_hot_reloaded
import top.phj233.magplay.generated.resources.vm_engine_reset
import top.phj233.magplay.generated.resources.vm_engine_restart_failed
import top.phj233.magplay.generated.resources.vm_engine_restarted
import top.phj233.magplay.generated.resources.vm_glass_reset
import top.phj233.magplay.generated.resources.vm_migrated_files
import top.phj233.magplay.generated.resources.vm_player_reset
import top.phj233.magplay.generated.resources.vm_tracker_added
import top.phj233.magplay.generated.resources.vm_tracker_added_none
import top.phj233.magplay.generated.resources.vm_tracker_fetching_best
import top.phj233.magplay.generated.resources.vm_tracker_import_failed
import top.phj233.magplay.generated.resources.vm_tracker_imported
import top.phj233.magplay.generated.resources.vm_tracker_importing_url
import top.phj233.magplay.generated.resources.vm_tracker_reset
import top.phj233.magplay.generated.resources.vm_tracker_sub_disabled
import top.phj233.magplay.generated.resources.vm_tracker_sub_enabled
import top.phj233.magplay.generated.resources.vm_tracker_sub_sync_failed
import top.phj233.magplay.generated.resources.vm_tracker_sub_synced
import top.phj233.magplay.generated.resources.vm_tracker_sub_syncing
import top.phj233.magplay.generated.resources.vm_tracker_sync_failed
import top.phj233.magplay.generated.resources.vm_tracker_synced
import top.phj233.magplay.i18n.AppLanguage
import top.phj233.magplay.model.*
import kotlin.time.Duration.Companion.milliseconds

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

    fun setLanguage(language: AppLanguage) = settingsRepository.update { it.copy(language = language) }

    fun setDownloadDir(path: String) {
        viewModelScope.launch(Dispatchers.Default) {
            val oldDir = settingsRepository.resolvedDownloadDir()
            val newDir = PlatformStorage.ensureMagPlayDir(path)
            if (oldDir != newDir) {
                val wasRunning = sessionController.isRunning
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
                        val base = if (count > 0) {
                            getString(Res.string.vm_migrated_files, count, newDir)
                        } else {
                            getString(Res.string.vm_download_dir_updated, newDir)
                        }
                        if (restartError != null) {
                            getString(Res.string.vm_download_dir_restart_failed, base, restartError)
                        } else {
                            base
                        }
                    },
                    onFailure = { err ->
                        getString(Res.string.vm_download_dir_migrate_failed, err.message.orEmpty())
                    },
                )
            } else {
                settingsRepository.update { it.copy(downloadDirectory = newDir) }
                _statusMessage.value = getString(Res.string.vm_download_dir_unchanged, newDir)
            }
        }
    }

    fun updateGlassConfig(transform: (GlassConfig) -> GlassConfig) {
        settingsRepository.update { it.copy(glassConfig = transform(it.glassConfig)) }
    }

    fun resetGlassConfig() {
        settingsRepository.update { it.copy(glassConfig = GlassConfig()) }
        viewModelScope.launch { _statusMessage.value = getString(Res.string.vm_glass_reset) }
    }

    fun updatePlayerConfig(transform: (PlayerConfig) -> PlayerConfig) {
        settingsRepository.update { it.copy(playerConfig = transform(it.playerConfig)) }
    }

    fun resetPlayerConfig() {
        settingsRepository.update { it.copy(playerConfig = PlayerConfig()) }
        viewModelScope.launch { _statusMessage.value = getString(Res.string.vm_player_reset) }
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
                    .onSuccess { _statusMessage.value = getString(Res.string.vm_engine_hot_reloaded) }
                    .onFailure { err ->
                        _statusMessage.value = getString(Res.string.vm_engine_hot_reload_failed, err.message.orEmpty())
                    }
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
        viewModelScope.launch { _statusMessage.value = getString(Res.string.vm_engine_reset) }
    }

    fun restartEngine() {
        hotReloadJob?.cancel()
        if (_isRestartingEngine.value) return
        viewModelScope.launch {
            _isRestartingEngine.value = true
            sessionController.restartWithCurrentConfig()
                .onSuccess { port -> _statusMessage.value = getString(Res.string.vm_engine_restarted, port) }
                .onFailure { err ->
                    _statusMessage.value = getString(Res.string.vm_engine_restart_failed, err.message.orEmpty())
                }
            _isRestartingEngine.value = false
        }
    }

    fun importTrackersFromUrl(url: String) {
        viewModelScope.launch {
            _statusMessage.value = getString(Res.string.vm_tracker_importing_url)
            trackerRepository.importFromUrl(url)
                .onSuccess { count -> _statusMessage.value = getString(Res.string.vm_tracker_imported, count) }
                .onFailure { err ->
                    _statusMessage.value = getString(Res.string.vm_tracker_import_failed, err.message.orEmpty())
                }
        }
    }

    fun exportTrackersText(): String = trackerRepository.exportText()

    fun setAutoDetectClipboard(enabled: Boolean) =
        settingsRepository.update { it.copy(autoDetectClipboard = enabled) }

    fun addTrackers(rawInput: String) {
        val added = trackerRepository.addTrackers(rawInput)
        viewModelScope.launch {
            _statusMessage.value = if (added > 0) {
                getString(Res.string.vm_tracker_added, added)
            } else {
                getString(Res.string.vm_tracker_added_none)
            }
        }
    }

    fun toggleTracker(url: String) = trackerRepository.toggle(url)

    fun removeTracker(url: String) = trackerRepository.remove(url)

    fun resetTrackers() {
        trackerRepository.resetDefaults()
        viewModelScope.launch { _statusMessage.value = getString(Res.string.vm_tracker_reset) }
    }

    fun fetchBestTrackers() {
        viewModelScope.launch {
            _statusMessage.value = getString(Res.string.vm_tracker_fetching_best)
            trackerRepository.fetchBestTrackers()
                .onSuccess { count ->
                    settingsRepository.update { it.copy(lastTrackerSyncMs = PlatformStorage.currentEpochMs()) }
                    _statusMessage.value = getString(Res.string.vm_tracker_synced, count)
                }
                .onFailure { err ->
                    _statusMessage.value = getString(Res.string.vm_tracker_sync_failed, err.message.orEmpty())
                }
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
            viewModelScope.launch {
                _statusMessage.value = getString(
                    if (enabled) Res.string.vm_tracker_sub_enabled else Res.string.vm_tracker_sub_disabled,
                )
            }
            return
        }
        viewModelScope.launch {
            _statusMessage.value = getString(Res.string.vm_tracker_sub_syncing)
            trackerRepository.importFromUrl(targetUrl)
                .onSuccess { count ->
                    settingsRepository.update { it.copy(lastTrackerSyncMs = PlatformStorage.currentEpochMs()) }
                    _statusMessage.value = getString(Res.string.vm_tracker_sub_synced, count)
                }
                .onFailure { err ->
                    _statusMessage.value = getString(Res.string.vm_tracker_sub_sync_failed, err.message.orEmpty())
                }
        }
    }

    /**
     * 与内置 MCP 服务双向同步当前设置快照并消费 MCP 下发的待办设置补丁。
     */
    suspend fun syncWithMcp() {
        val rawResponse = sessionController.syncAppSettings(
            McpSettingsCodec.encodeSnapshot(settingsRepository.settings.value, trackerRepository.trackers.value),
        ) ?: return
        val patches = McpSettingsCodec.parsePendingPatches(rawResponse) ?: return
        for (element in patches) {
            (element as? JsonObject)?.let(::applyExternalPatch)
        }
    }

    private fun applyExternalPatch(patch: JsonObject) {
        McpSettingsCodec.parseLanguage(patch)?.let(::setLanguage)
        McpSettingsCodec.parseThemeMode(patch)?.let(::setThemeMode)
        patch["auto_detect_clipboard"]?.jsonPrimitive?.booleanOrNull?.let(::setAutoDetectClipboard)
        patch["auto_update_trackers"]?.jsonPrimitive?.booleanOrNull?.let { enabled ->
            val subUrl = patch["tracker_subscription_url"]?.jsonPrimitive?.contentOrNull
                ?: settingsRepository.settings.value.trackerSubscriptionUrl
            updateTrackerSubscription(enabled = enabled, url = subUrl, syncNow = false)
        }
        patch["tracker_subscription_url"]?.jsonPrimitive?.contentOrNull?.let { url ->
            settingsRepository.update { it.copy(trackerSubscriptionUrl = url.trim()) }
        }
        (patch["glass_config"] as? JsonObject)?.let { g ->
            updateGlassConfig { McpSettingsCodec.patchGlass(it, g) }
        }
        (patch["player_config"] as? JsonObject)?.let { p ->
            updatePlayerConfig { McpSettingsCodec.patchPlayer(it, p) }
        }
        (patch["engine_config"] as? JsonObject)?.let { e ->
            val onlyLimits = e.keys.all { it == "download_limit_kbps" || it == "upload_limit_kbps" }
            updateEngineConfig(hotApplyLimits = onlyLimits) { McpSettingsCodec.patchEngine(it, e) }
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
