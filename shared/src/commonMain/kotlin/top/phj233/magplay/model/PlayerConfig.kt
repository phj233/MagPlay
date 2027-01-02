package top.phj233.magplay.model

import kotlinx.serialization.Serializable

/**
 * 播放器交互、手势与字幕显示自定义参数（持久化保存，即时生效）。
 */
@Serializable
data class PlayerConfig(
    /** 播放中无操作自动隐藏控制层的延迟秒数（2..10） */
    val autoHideDelaySec: Int = 4,
    /** 是否启用水平滑动屏幕调整播放进度 */
    val enableHorizontalSeekGesture: Boolean = true,
    /** 水平滑满整个播放区域宽度对应的跳转秒数（30..300） */
    val horizontalSeekSecondsPerScreen: Int = 90,
    /** 是否启用左侧垂直滑动调亮度、右侧垂直滑动调音量 */
    val enableVerticalGestures: Boolean = true,
    /** 双击播放画面左右区域快退/快进秒数（5..30） */
    val doubleTapSeekSec: Int = 10,
    /** 长按画面时的临时倍速（1.5..3.0） */
    val longPressSpeed: Float = 2.0f,
    /** 拖动进度条或横滑时是否在进度条上方提取并展示视频缩略图预览 */
    val enableSeekPreviewThumbnail: Boolean = true,
    /** 忽略内嵌 ASS/SSA 字幕中的异常字体名与字号样式，确保中文在系统字体下清晰显示 */
    val subtitleIgnoreEmbeddedStyles: Boolean = true,
    /** 字幕字号缩放百分比（70..160） */
    val subtitleScalePercent: Int = 100,
    /** 是否为字幕添加半透明暗色底衬以提升亮画面对比度 */
    val subtitleShowBackground: Boolean = true,
    /** 桌面端是否默认使用外部播放器打开流媒体（false = 内嵌 libmpv，true = 外置播放器） */
    val desktopPreferExternalPlayer: Boolean = false,
) {
    companion object {
        val longPressSpeedOptions = listOf(1.5f, 2.0f, 2.5f, 3.0f)
        val longPressSpeedLabels = listOf("1.5x", "2.0x", "2.5x", "3.0x")
        val playbackSpeedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)
    }
}
