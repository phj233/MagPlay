package top.phj233.magplay.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.compositionLocalOf
import java.util.*

actual object LocalAppLocale {
    private val defaultLocale: Locale = Locale.getDefault()
    private val localAppLocale = compositionLocalOf { defaultLocale.toString() }

    actual val current: String
        @Composable get() = localAppLocale.current

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val newLocale = if (value.isNullOrBlank()) defaultLocale else Locale.forLanguageTag(value)
        if (Locale.getDefault() != newLocale) {
            Locale.setDefault(newLocale)
        }
        return localAppLocale.provides(newLocale.toLanguageTag())
    }
}
