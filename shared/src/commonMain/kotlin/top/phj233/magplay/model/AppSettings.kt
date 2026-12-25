package top.phj233.magplay.model

import kotlinx.serialization.Serializable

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
    /** 0 = 纯透水晶, 1 = 超薄透明, 2 = 弹层玻璃, 3 = 对话框磨砂, 4 = 顶栏遮罩 */
    val presetIndex: Int = 0,
    /** 背景模糊半径（dp），默认低模糊以呈现 KernelSU / iOS 26 级清澈穿透感 */
    val blurRadiusDp: Float = 4f,
    /** 着色层不透明度乘数（0.0..1.0），越低穿透越明显，0 为纯物理折射无白雾 */
    val tintAlpha: Float = 0.14f,
    /** 玻璃表面与边缘高光整体透明度（0.35..1.0） */
    val surfaceAlpha: Float = 1f,
    /** 边缘高光描边：0 = 无, 1 = 细, 2 = 中, 3 = 粗 */
    val strokeIndex: Int = 2,
)

@Serializable
data class AppSettings(
    val downloadDirectory: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoDetectClipboard: Boolean = true,
    val enableDht: Boolean = true,
    val glassConfig: GlassConfig = GlassConfig(),
    val engineConfig: EnginePerformanceConfig = EnginePerformanceConfig(),
)
