package top.phj233.magplay.i18n

import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier
import platform.Foundation.preferredLanguages

actual fun systemLanguageTag(): String {
    val preferred = NSLocale.preferredLanguages.firstOrNull() as? String
    if (!preferred.isNullOrBlank()) return preferred
    return NSLocale.currentLocale.localeIdentifier
}
