package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 同步播放页全屏状态：移动端切换横屏与沉浸式系统栏，离开页面时自动恢复。
 */
@Composable
expect fun PlayerFullscreenEffect(fullscreen: Boolean)
