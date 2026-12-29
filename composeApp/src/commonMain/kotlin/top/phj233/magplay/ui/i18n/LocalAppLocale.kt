package top.phj233.magplay.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/**
 * 跨平台运行时语言覆盖（对齐 JetBrains Compose Multiplatform 官方 `LocalAppLocale` 模式）。
 * 传入 null 时跟随系统语言；传入 BCP-47 标签（如 "zh" / "en"）时即时覆盖 `Res.string.*` 环境。
 */
expect object LocalAppLocale {
    val current: String
        @Composable get

    @Composable
    infix fun provides(value: String?): ProvidedValue<*>
}
