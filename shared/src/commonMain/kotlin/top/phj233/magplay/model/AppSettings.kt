package top.phj233.magplay.model

import kotlinx.serialization.Serializable
import top.phj233.magplay.i18n.AppLanguage

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/**
 * 用户可自定义的 Liquid Glass 材质参数（对齐 miuix-glass / GlassMaterial）。
 */
@Serializable
data class GlassConfig(
    /** 0 = 纯透水晶, 1 = 超薄玻璃 (puredThinGlass), 2 = 柔雾磨砂 (popupViewGlass) */
    val presetIndex: Int = 0,
    /** 背景模糊半径（dp），默认低模糊以呈现 KernelSU / iOS 26 级清澈穿透感 */
    val blurRadiusDp: Float = 4f,
    /** 着色层不透明度乘数（0.0..1.0），越低穿透越明显，0 为纯物理折射无白雾 */
    val tintAlpha: Float = 0.14f,
    /** 玻璃表面与边缘高光整体透明度（0.35..1.0） */
    val surfaceAlpha: Float = 1f,
    /** 边缘高光描边：0 = 无, 1 = 细, 2 = 中, 3 = 粗 */
    val strokeIndex: Int = 2,
    /** 底部悬浮导航栏高度（dp，48..72） */
    val navHeightDp: Float = 54f,
    /** 底部悬浮导航栏左右外边距（dp，8..36） */
    val navHorizontalMarginDp: Float = 20f,
    /** 底部悬浮导航栏底部外边距（dp，0..28） */
    val navBottomMarginDp: Float = 10f,
    /** 长按/拖动透明玻璃透镜胶囊纵向浮起放大倍率（1.04..1.32） */
    val navLensScale: Float = 1.18f,
    /** 长按/拖动透明玻璃透镜胶囊折射率（1.10..1.75） */
    val navLensIor: Float = 1.48f,
)

@Serializable
data class AppSettings(
    val downloadDirectory: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val autoDetectClipboard: Boolean = true,
    val enableDht: Boolean = true,
    /** 是否按周期在后台自动拉取订阅的公共 TrackerList */
    val autoUpdateTrackers: Boolean = false,
    /** 自动订阅更新的 TrackerList URL（留空使用内置 best.txt） */
    val trackerSubscriptionUrl: String = DefaultTrackers.BEST_TRACKERS_URL,
    /** 上次成功同步 TrackerList 的时间戳（毫秒） */
    val lastTrackerSyncMs: Long = 0L,
    val glassConfig: GlassConfig = GlassConfig(),
    val engineConfig: EnginePerformanceConfig = EnginePerformanceConfig(),
    val playerConfig: PlayerConfig = PlayerConfig(),
)
