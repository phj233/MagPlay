package top.phj233.magplay.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

actual object LocalAppLocale {
    private const val LANG_KEY = "AppleLanguages"
    private val defaultLanguage: String =
        (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
    private val localAppLocale = staticCompositionLocalOf { defaultLanguage }

    actual val current: String
        @Composable get() = localAppLocale.current

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val target = value?.takeIf { it.isNotBlank() } ?: defaultLanguage
        if (value.isNullOrBlank()) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LANG_KEY)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(listOf(value), forKey = LANG_KEY)
        }
        return localAppLocale.provides(target)
    }
}
