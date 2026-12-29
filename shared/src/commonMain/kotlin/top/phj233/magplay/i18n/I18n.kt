package top.phj233.magplay.i18n

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 全局语言状态与 `shared` 核心错误文案注入点。
 * UI 层直接使用 JetBrains 官方 `stringResource(Res.string.*)`，不维护额外 Kotlin 文案表。
 */
object I18n {
    private val _configuredLanguage = MutableStateFlow(AppLanguage.SYSTEM)
    val configuredLanguage: StateFlow<AppLanguage> = _configuredLanguage.asStateFlow()

    private val _resolvedLanguage = MutableStateFlow(resolve(AppLanguage.SYSTEM))
    val resolvedLanguage: StateFlow<AppLanguage> = _resolvedLanguage.asStateFlow()

    private val _core = MutableStateFlow(CoreStrings())
    val strings: CoreStrings
        get() = _core.value

    fun resolve(setting: AppLanguage, systemTag: String = systemLanguageTag()): AppLanguage =
        if (setting == AppLanguage.SYSTEM) AppLanguage.fromSystemTag(systemTag) else setting

    fun apply(setting: AppLanguage, systemTag: String = systemLanguageTag()) {
        val nextResolved = resolve(setting, systemTag)
        if (_configuredLanguage.value != setting) _configuredLanguage.value = setting
        if (_resolvedLanguage.value != nextResolved) _resolvedLanguage.value = nextResolved
    }

    fun setCoreStrings(loaded: CoreStrings) {
        _core.value = loaded
    }
}
