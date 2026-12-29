package top.phj233.magplay.i18n

import kotlinx.serialization.Serializable

/**
 * 应用界面语言选项。默认跟随系统语言；也可在设置中手动覆盖。
 */
@Serializable
enum class AppLanguage(val tag: String) {
    SYSTEM("system"),
    ZH_CN("zh-CN"),
    EN("en"),
    ;

    companion object {
        fun fromTag(raw: String?): AppLanguage? = when (raw?.trim()?.lowercase()) {
            "system", "auto" -> SYSTEM
            "zh", "zh-cn", "zh_cn", "zh-hans", "zh-sg", "zh-tw", "zh-hk", "zh-hant" -> ZH_CN
            "en", "en-us", "en_us", "en-gb", "en_gb" -> EN
            else -> null
        }

        /**
         * 将系统语言标签映射为应用内实际支持的语言；中文系映射为简体中文，其余统一回退英文。
         */
        fun fromSystemTag(tag: String): AppLanguage =
            if (tag.trim().lowercase().startsWith("zh")) ZH_CN else EN
    }
}
