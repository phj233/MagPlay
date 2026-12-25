package top.phj233.magplay.ui.platform

import androidx.compose.runtime.Composable

/**
 * 同步系统状态栏与导航栏图标明暗外观，保证深色/浅色模式对比度。
 */
@Composable
expect fun SystemBarsAppearance(isDark: Boolean)
