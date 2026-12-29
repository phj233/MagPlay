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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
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
import top.phj233.magplay.i18n.I18n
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
        val snapshot = buildSettingsSnapshotJson()
        val rawResponse = sessionController.syncAppSettings(snapshot) ?: return
        val patches = runCatching {
            mcpJson.parseToJsonElement(rawResponse).jsonObject["pending_patches"]?.jsonArray
        }.getOrNull() ?: return
        if (patches.isEmpty()) return
        for (element in patches) {
            val obj = element as? JsonObject ?: continue
            applyExternalPatch(obj)
        }
    }

    private fun buildSettingsSnapshotJson(): String {
        val s = settingsRepository.settings.value
        val t = trackerRepository.trackers.value
        val resolvedLang = I18n.resolvedLanguage.value
        return buildJsonObject {
            put("language", s.language.tag)
            put("resolved_language", resolvedLang.tag)
            put("theme_mode", s.themeMode.name.lowercase())
            put("auto_detect_clipboard", s.autoDetectClipboard)
            put("download_directory", s.downloadDirectory)
            put("auto_update_trackers", s.autoUpdateTrackers)
            put("tracker_subscription_url", s.trackerSubscriptionUrl)
            put("enabled_trackers", t.count { it.enabled })
            put("total_trackers", t.size)
            put(
                "glass_config",
                buildJsonObject {
                    put("preset_index", s.glassConfig.presetIndex)
                    put("blur_radius_dp", s.glassConfig.blurRadiusDp)
                    put("tint_alpha", s.glassConfig.tintAlpha)
                    put("surface_alpha", s.glassConfig.surfaceAlpha)
                    put("stroke_index", s.glassConfig.strokeIndex)
                    put("nav_height_dp", s.glassConfig.navHeightDp)
                    put("nav_horizontal_margin_dp", s.glassConfig.navHorizontalMarginDp)
                    put("nav_bottom_margin_dp", s.glassConfig.navBottomMarginDp)
                    put("nav_lens_scale", s.glassConfig.navLensScale)
                    put("nav_lens_ior", s.glassConfig.navLensIor)
                },
            )
            put(
                "player_config",
                buildJsonObject {
                    put("auto_hide_delay_sec", s.playerConfig.autoHideDelaySec)
                    put("enable_horizontal_seek_gesture", s.playerConfig.enableHorizontalSeekGesture)
                    put("horizontal_seek_seconds_per_screen", s.playerConfig.horizontalSeekSecondsPerScreen)
                    put("enable_vertical_gestures", s.playerConfig.enableVerticalGestures)
                    put("double_tap_seek_sec", s.playerConfig.doubleTapSeekSec)
                    put("long_press_speed", s.playerConfig.longPressSpeed)
                    put("enable_seek_preview_thumbnail", s.playerConfig.enableSeekPreviewThumbnail)
                    put("subtitle_ignore_embedded_styles", s.playerConfig.subtitleIgnoreEmbeddedStyles)
                    put("subtitle_scale_percent", s.playerConfig.subtitleScalePercent)
                    put("subtitle_show_background", s.playerConfig.subtitleShowBackground)
                },
            )
            put(
                "engine_config",
                buildJsonObject {
                    put("preset_index", s.engineConfig.presetIndex)
                    put("peer_limit", s.engineConfig.peerLimit)
                    put("max_request_window", s.engineConfig.maxRequestWindow)
                    put("blocking_worker_threads", s.engineConfig.blockingWorkerThreads)
                    put("concurrent_init_limit", s.engineConfig.concurrentInitLimit)
                    put("download_limit_kbps", s.engineConfig.downloadLimitKBps)
                    put("upload_limit_kbps", s.engineConfig.uploadLimitKBps)
                    put("enable_dht", s.engineConfig.enableDht)
                    put("enable_dht_aggressive", s.engineConfig.enableDhtAggressive)
                    put("enable_lsd", s.engineConfig.enableLsd)
                    put("enable_utp", s.engineConfig.enableUtp)
                    put("enable_upnp", s.engineConfig.enableUpnp)
                    put("enable_natpmp", s.engineConfig.enableNatPmp)
                    put("enable_encryption", s.engineConfig.enableEncryption)
                    put("enable_webtorrent", s.engineConfig.enableWebtorrent)
                    put("enable_anti_leech", s.engineConfig.enableAntiLeech)
                    put("enable_mcp_server", s.engineConfig.enableMcpServer)
                    put("ipv4_only", s.engineConfig.ipv4Only)
                    put("listen_port", s.engineConfig.listenPort)
                    put("connect_timeout_sec", s.engineConfig.connectTimeoutSec)
                    put("client_preset_index", s.engineConfig.clientPresetIndex)
                    put("custom_client_name", s.engineConfig.customClientName)
                    put("blocklist_url", s.engineConfig.blocklistUrl)
                    put("allowlist_url", s.engineConfig.allowlistUrl)
                },
            )
        }.toString()
    }

    private fun applyExternalPatch(patch: JsonObject) {
        patch["language"]?.jsonPrimitive?.contentOrNull?.let { raw ->
            AppLanguage.fromTag(raw)?.let(::setLanguage)
        }
        patch["theme_mode"]?.jsonPrimitive?.contentOrNull?.lowercase()?.let { raw ->
            val mode = when (raw) {
                "light" -> ThemeMode.LIGHT
                "dark" -> ThemeMode.DARK
                "system" -> ThemeMode.SYSTEM
                else -> null
            }
            if (mode != null) setThemeMode(mode)
        }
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
            updateGlassConfig { cur ->
                cur.copy(
                    presetIndex = g["preset_index"]?.jsonPrimitive?.intOrNull ?: cur.presetIndex,
                    blurRadiusDp = g["blur_radius_dp"]?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 48f) ?: cur.blurRadiusDp,
                    tintAlpha = g["tint_alpha"]?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 1f) ?: cur.tintAlpha,
                    surfaceAlpha = g["surface_alpha"]?.jsonPrimitive?.floatOrNull?.coerceIn(0.35f, 1f) ?: cur.surfaceAlpha,
                    strokeIndex = g["stroke_index"]?.jsonPrimitive?.intOrNull?.coerceIn(0, 3) ?: cur.strokeIndex,
                    navHeightDp = g["nav_height_dp"]?.jsonPrimitive?.floatOrNull?.coerceIn(48f, 72f) ?: cur.navHeightDp,
                    navHorizontalMarginDp = g["nav_horizontal_margin_dp"]?.jsonPrimitive?.floatOrNull?.coerceIn(8f, 36f)
                        ?: cur.navHorizontalMarginDp,
                    navBottomMarginDp = g["nav_bottom_margin_dp"]?.jsonPrimitive?.floatOrNull?.coerceIn(0f, 28f)
                        ?: cur.navBottomMarginDp,
                    navLensScale = g["nav_lens_scale"]?.jsonPrimitive?.floatOrNull?.coerceIn(1.04f, 1.32f)
                        ?: cur.navLensScale,
                    navLensIor = g["nav_lens_ior"]?.jsonPrimitive?.floatOrNull?.coerceIn(1.10f, 1.75f)
                        ?: cur.navLensIor,
                )
            }
        }
        (patch["player_config"] as? JsonObject)?.let { p ->
            updatePlayerConfig { cur ->
                cur.copy(
                    autoHideDelaySec = p["auto_hide_delay_sec"]?.jsonPrimitive?.intOrNull?.coerceIn(2, 10)
                        ?: cur.autoHideDelaySec,
                    enableHorizontalSeekGesture = p["enable_horizontal_seek_gesture"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.enableHorizontalSeekGesture,
                    horizontalSeekSecondsPerScreen = p["horizontal_seek_seconds_per_screen"]?.jsonPrimitive?.intOrNull?.coerceIn(30, 300)
                        ?: cur.horizontalSeekSecondsPerScreen,
                    enableVerticalGestures = p["enable_vertical_gestures"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.enableVerticalGestures,
                    doubleTapSeekSec = p["double_tap_seek_sec"]?.jsonPrimitive?.intOrNull?.coerceIn(5, 30)
                        ?: cur.doubleTapSeekSec,
                    longPressSpeed = p["long_press_speed"]?.jsonPrimitive?.floatOrNull?.coerceIn(1.5f, 3.0f)
                        ?: cur.longPressSpeed,
                    enableSeekPreviewThumbnail = p["enable_seek_preview_thumbnail"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.enableSeekPreviewThumbnail,
                    subtitleIgnoreEmbeddedStyles = p["subtitle_ignore_embedded_styles"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.subtitleIgnoreEmbeddedStyles,
                    subtitleScalePercent = p["subtitle_scale_percent"]?.jsonPrimitive?.intOrNull?.coerceIn(70, 160)
                        ?: cur.subtitleScalePercent,
                    subtitleShowBackground = p["subtitle_show_background"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.subtitleShowBackground,
                )
            }
        }
        (patch["engine_config"] as? JsonObject)?.let { e ->
            val onlyLimits = e.keys.all { it == "download_limit_kbps" || it == "upload_limit_kbps" }
            updateEngineConfig(hotApplyLimits = onlyLimits) { cur ->
                cur.copy(
                    peerLimit = e["peer_limit"]?.jsonPrimitive?.intOrNull?.coerceIn(16, 256) ?: cur.peerLimit,
                    maxRequestWindow = e["max_request_window"]?.jsonPrimitive?.intOrNull?.coerceIn(16, 512)
                        ?: cur.maxRequestWindow,
                    blockingWorkerThreads = e["blocking_worker_threads"]?.jsonPrimitive?.intOrNull?.coerceIn(0, 32)
                        ?: cur.blockingWorkerThreads,
                    concurrentInitLimit = e["concurrent_init_limit"]?.jsonPrimitive?.intOrNull?.coerceIn(1, 16)
                        ?: cur.concurrentInitLimit,
                    downloadLimitKBps = e["download_limit_kbps"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(0)
                        ?: cur.downloadLimitKBps,
                    uploadLimitKBps = e["upload_limit_kbps"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(0)
                        ?: cur.uploadLimitKBps,
                    enableDht = e["enable_dht"]?.jsonPrimitive?.booleanOrNull ?: cur.enableDht,
                    enableLsd = e["enable_lsd"]?.jsonPrimitive?.booleanOrNull ?: cur.enableLsd,
                    enableUtp = e["enable_utp"]?.jsonPrimitive?.booleanOrNull ?: cur.enableUtp,
                    enableUpnp = e["enable_upnp"]?.jsonPrimitive?.booleanOrNull ?: cur.enableUpnp,
                    enableNatPmp = e["enable_natpmp"]?.jsonPrimitive?.booleanOrNull ?: cur.enableNatPmp,
                    enableEncryption = e["enable_encryption"]?.jsonPrimitive?.booleanOrNull ?: cur.enableEncryption,
                    enableWebtorrent = e["enable_webtorrent"]?.jsonPrimitive?.booleanOrNull ?: cur.enableWebtorrent,
                    enableDhtAggressive = e["enable_dht_aggressive"]?.jsonPrimitive?.booleanOrNull
                        ?: cur.enableDhtAggressive,
                    enableAntiLeech = e["enable_anti_leech"]?.jsonPrimitive?.booleanOrNull ?: cur.enableAntiLeech,
                    enableMcpServer = e["enable_mcp_server"]?.jsonPrimitive?.booleanOrNull ?: cur.enableMcpServer,
                    ipv4Only = e["ipv4_only"]?.jsonPrimitive?.booleanOrNull ?: cur.ipv4Only,
                    listenPort = e["listen_port"]?.jsonPrimitive?.intOrNull?.let { if (it in 1024..65535) it else 0 }
                        ?: cur.listenPort,
                    connectTimeoutSec = e["connect_timeout_sec"]?.jsonPrimitive?.intOrNull?.coerceIn(3, 20)
                        ?: cur.connectTimeoutSec,
                    clientPresetIndex = e["client_preset_index"]?.jsonPrimitive?.intOrNull?.coerceIn(0, 5)
                        ?: cur.clientPresetIndex,
                    customClientName = e["custom_client_name"]?.jsonPrimitive?.contentOrNull?.trim()
                        ?: cur.customClientName,
                    blocklistUrl = e["blocklist_url"]?.jsonPrimitive?.contentOrNull?.trim() ?: cur.blocklistUrl,
                    allowlistUrl = e["allowlist_url"]?.jsonPrimitive?.contentOrNull?.trim() ?: cur.allowlistUrl,
                )
            }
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
        val mcpJson = Json { ignoreUnknownKeys = true }
        // 默认每 24 小时静默刷新一次公共 TrackerList 订阅
        const val AUTO_TRACKER_SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
