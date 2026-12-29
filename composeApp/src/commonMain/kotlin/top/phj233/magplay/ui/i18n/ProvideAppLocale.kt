package top.phj233.magplay.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import top.phj233.magplay.i18n.AppLanguage

/**
 * 为子树提供运行时语言环境，并在语言变更时强制重建资源查找上下文（无需重启 App）。
 */
@Composable
fun ProvideAppLocale(
    language: AppLanguage,
    content: @Composable () -> Unit,
) {
    val overrideTag = when (language) {
        AppLanguage.SYSTEM -> null
        AppLanguage.ZH_CN -> "zh"
        AppLanguage.EN -> "en"
    }
    CompositionLocalProvider(LocalAppLocale provides overrideTag) {
        key(overrideTag) {
            content()
        }
    }
}
