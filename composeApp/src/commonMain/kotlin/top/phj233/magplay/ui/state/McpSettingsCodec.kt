@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package top.phj233.magplay.ui.state

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import top.phj233.magplay.i18n.AppLanguage
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.AppSettings
import top.phj233.magplay.model.EnginePerformanceConfig
import top.phj233.magplay.model.GlassConfig
import top.phj233.magplay.model.PlayerConfig
import top.phj233.magplay.model.ThemeMode
import top.phj233.magplay.model.TrackerEntry

/**
 * 内置 MCP 服务设置快照与外部补丁编解码：
 * 直接复用 KMP `@Serializable` 模型与 SnakeCase 命名策略，避免手写重复字段序列化。
 */
internal object McpSettingsCodec {
    private val snakeJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    fun encodeSnapshot(s: AppSettings, trackers: List<TrackerEntry>): String = buildJsonObject {
        put("language", s.language.tag)
        put("resolved_language", I18n.resolvedLanguage.value.tag)
        put("theme_mode", s.themeMode.name.lowercase())
        put("auto_detect_clipboard", s.autoDetectClipboard)
        put("download_directory", s.downloadDirectory)
        put("auto_update_trackers", s.autoUpdateTrackers)
        put("tracker_subscription_url", s.trackerSubscriptionUrl)
        put("enabled_trackers", trackers.count { it.enabled })
        put("total_trackers", trackers.size)
        put("glass_config", snakeJson.encodeToJsonElement(s.glassConfig))
        put("player_config", snakeJson.encodeToJsonElement(s.playerConfig))
        // 仅修正 kotlinx SnakeCase 对缩略词（KBps / NatPmp）的默认拆分差异，其余字段完全复用模型
        val rawEngine = snakeJson.encodeToJsonElement(s.engineConfig).jsonObject
        put(
            "engine_config",
            buildJsonObject {
                rawEngine.forEach { (k, v) ->
                    when (k) {
                        "download_limit_k_bps" -> put("download_limit_kbps", v)
                        "upload_limit_k_bps" -> put("upload_limit_kbps", v)
                        "enable_nat_pmp" -> put("enable_natpmp", v)
                        else -> put(k, v)
                    }
                }
            },
        )
    }.toString()

    fun parsePendingPatches(rawResponse: String): JsonArray? = runCatching {
        snakeJson.parseToJsonElement(rawResponse).jsonObject["pending_patches"]?.jsonArray
    }.getOrNull()

    fun patchGlass(cur: GlassConfig, g: JsonObject): GlassConfig = cur.copy(
        presetIndex = g.intOpt("preset_index") ?: cur.presetIndex,
        blurRadiusDp = g.floatOpt("blur_radius_dp")?.coerceIn(0f, 48f) ?: cur.blurRadiusDp,
        tintAlpha = g.floatOpt("tint_alpha")?.coerceIn(0f, 1f) ?: cur.tintAlpha,
        surfaceAlpha = g.floatOpt("surface_alpha")?.coerceIn(0.35f, 1f) ?: cur.surfaceAlpha,
        strokeIndex = g.intOpt("stroke_index")?.coerceIn(0, 3) ?: cur.strokeIndex,
        navHeightDp = g.floatOpt("nav_height_dp")?.coerceIn(48f, 72f) ?: cur.navHeightDp,
        navHorizontalMarginDp = g.floatOpt("nav_horizontal_margin_dp")?.coerceIn(8f, 36f) ?: cur.navHorizontalMarginDp,
        navBottomMarginDp = g.floatOpt("nav_bottom_margin_dp")?.coerceIn(0f, 28f) ?: cur.navBottomMarginDp,
        navLensScale = g.floatOpt("nav_lens_scale")?.coerceIn(1.04f, 1.32f) ?: cur.navLensScale,
        navLensIor = g.floatOpt("nav_lens_ior")?.coerceIn(1.10f, 1.75f) ?: cur.navLensIor,
    )

    fun patchPlayer(cur: PlayerConfig, p: JsonObject): PlayerConfig = cur.copy(
        autoHideDelaySec = p.intOpt("auto_hide_delay_sec")?.coerceIn(2, 10) ?: cur.autoHideDelaySec,
        enableHorizontalSeekGesture = p.boolOpt("enable_horizontal_seek_gesture") ?: cur.enableHorizontalSeekGesture,
        horizontalSeekSecondsPerScreen = p.intOpt("horizontal_seek_seconds_per_screen")?.coerceIn(30, 300)
            ?: cur.horizontalSeekSecondsPerScreen,
        enableVerticalGestures = p.boolOpt("enable_vertical_gestures") ?: cur.enableVerticalGestures,
        doubleTapSeekSec = p.intOpt("double_tap_seek_sec")?.coerceIn(5, 30) ?: cur.doubleTapSeekSec,
        longPressSpeed = p.floatOpt("long_press_speed")?.coerceIn(1.5f, 3.0f) ?: cur.longPressSpeed,
        enableSeekPreviewThumbnail = p.boolOpt("enable_seek_preview_thumbnail") ?: cur.enableSeekPreviewThumbnail,
        subtitleIgnoreEmbeddedStyles = p.boolOpt("subtitle_ignore_embedded_styles") ?: cur.subtitleIgnoreEmbeddedStyles,
        subtitleScalePercent = p.intOpt("subtitle_scale_percent")?.coerceIn(70, 160) ?: cur.subtitleScalePercent,
        subtitleShowBackground = p.boolOpt("subtitle_show_background") ?: cur.subtitleShowBackground,
        desktopPreferExternalPlayer = p.boolOpt("desktop_prefer_external_player") ?: cur.desktopPreferExternalPlayer,
    )

    fun patchEngine(cur: EnginePerformanceConfig, e: JsonObject): EnginePerformanceConfig = cur.copy(
        peerLimit = e.intOpt("peer_limit")?.coerceIn(16, 256) ?: cur.peerLimit,
        maxRequestWindow = e.intOpt("max_request_window")?.coerceIn(16, 512) ?: cur.maxRequestWindow,
        blockingWorkerThreads = e.intOpt("blocking_worker_threads")?.coerceIn(0, 32) ?: cur.blockingWorkerThreads,
        concurrentInitLimit = e.intOpt("concurrent_init_limit")?.coerceIn(1, 16) ?: cur.concurrentInitLimit,
        downloadLimitKBps = e.intOpt("download_limit_kbps")?.coerceAtLeast(0) ?: cur.downloadLimitKBps,
        uploadLimitKBps = e.intOpt("upload_limit_kbps")?.coerceAtLeast(0) ?: cur.uploadLimitKBps,
        enableDht = e.boolOpt("enable_dht") ?: cur.enableDht,
        enableLsd = e.boolOpt("enable_lsd") ?: cur.enableLsd,
        enableUtp = e.boolOpt("enable_utp") ?: cur.enableUtp,
        enableUpnp = e.boolOpt("enable_upnp") ?: cur.enableUpnp,
        enableNatPmp = e.boolOpt("enable_natpmp") ?: cur.enableNatPmp,
        enableEncryption = e.boolOpt("enable_encryption") ?: cur.enableEncryption,
        enableWebtorrent = e.boolOpt("enable_webtorrent") ?: cur.enableWebtorrent,
        enableDhtAggressive = e.boolOpt("enable_dht_aggressive") ?: cur.enableDhtAggressive,
        enableAntiLeech = e.boolOpt("enable_anti_leech") ?: cur.enableAntiLeech,
        enableMcpServer = e.boolOpt("enable_mcp_server") ?: cur.enableMcpServer,
        ipv4Only = e.boolOpt("ipv4_only") ?: cur.ipv4Only,
        listenPort = e.intOpt("listen_port")?.let { if (it in 1024..65535) it else 0 } ?: cur.listenPort,
        connectTimeoutSec = e.intOpt("connect_timeout_sec")?.coerceIn(3, 20) ?: cur.connectTimeoutSec,
        clientPresetIndex = e.intOpt("client_preset_index")?.coerceIn(0, 5) ?: cur.clientPresetIndex,
        customClientName = e.strOpt("custom_client_name")?.trim() ?: cur.customClientName,
        blocklistUrl = e.strOpt("blocklist_url")?.trim() ?: cur.blocklistUrl,
        allowlistUrl = e.strOpt("allowlist_url")?.trim() ?: cur.allowlistUrl,
    )

    fun parseLanguage(patch: JsonObject): AppLanguage? =
        patch.strOpt("language")?.let(AppLanguage::fromTag)

    fun parseThemeMode(patch: JsonObject): ThemeMode? = when (patch.strOpt("theme_mode")?.lowercase()) {
        "light" -> ThemeMode.LIGHT
        "dark" -> ThemeMode.DARK
        "system" -> ThemeMode.SYSTEM
        else -> null
    }

    private fun JsonObject.intOpt(key: String): Int? = (get(key) as? JsonPrimitive)?.intOrNull
    private fun JsonObject.floatOpt(key: String): Float? = (get(key) as? JsonPrimitive)?.floatOrNull
    private fun JsonObject.boolOpt(key: String): Boolean? = (get(key) as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.strOpt(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
}
