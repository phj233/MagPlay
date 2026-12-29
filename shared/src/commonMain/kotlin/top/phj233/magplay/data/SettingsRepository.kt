package top.phj233.magplay.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import top.phj233.magplay.i18n.I18n
import top.phj233.magplay.model.AppSettings

/**
 * 应用设置仓库，持久化下载目录、主题模式与剪贴板自动检测开关。
 */
class SettingsRepository(private val json: Json) {
    private val fileName = "settings.json"
    private val _settings = MutableStateFlow(load().also { I18n.apply(it.language) })
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        I18n.apply(next.language)
        PlatformStorage.writeText(fileName, json.encodeToString(next))
    }

    fun resolvedDownloadDir(): String =
        _settings.value.downloadDirectory.ifBlank { PlatformStorage.defaultDownloadDir() }

    private fun load(): AppSettings {
        val text = PlatformStorage.readText(fileName) ?: return AppSettings(
            downloadDirectory = PlatformStorage.defaultDownloadDir(),
        )
        return runCatching { json.decodeFromString<AppSettings>(text) }
            .getOrDefault(AppSettings(downloadDirectory = PlatformStorage.defaultDownloadDir()))
    }
}
