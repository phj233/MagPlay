package top.phj233.magplay.ui.i18n

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

actual object LocalAppLocale {
    private val defaultLocale: Locale = Locale.getDefault()

    actual val current: String
        @Composable get() = Locale.getDefault().toString()

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val configuration = LocalConfiguration.current
        val newLocale = if (value.isNullOrBlank()) defaultLocale else Locale.forLanguageTag(value)
        Locale.setDefault(newLocale)
        val newConfig = Configuration(configuration).apply {
            setLocale(newLocale)
            setLayoutDirection(newLocale)
        }
        return LocalConfiguration.provides(newConfig)
    }
}
