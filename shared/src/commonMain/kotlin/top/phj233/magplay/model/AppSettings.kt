package top.phj233.magplay.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
data class AppSettings(
    val downloadDirectory: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoDetectClipboard: Boolean = true,
    val enableDht: Boolean = true,
)
