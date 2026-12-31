package com.pyincc.pet.localization

/** Language choice is local to this Pet and never sent to a provider. */
enum class UiLanguage(val tag: String, val nativeName: String, val speechTag: String) {
    VIETNAMESE("vi", "Tiếng Việt", "vi-VN"),
    ENGLISH("en", "English", "en-US"),
    CHINESE_SIMPLIFIED("zh-Hans", "简体中文", "zh-CN");

    companion object {
        fun fromTag(tag: String?): UiLanguage = entries.firstOrNull { it.tag == tag } ?: VIETNAMESE

        /** Lần đầu mở app: dùng ngôn ngữ của máy (vi / zh / còn lại en), không bắt chọn hay tải gì. */
        fun fromDevice(locale: java.util.Locale = java.util.Locale.getDefault()): UiLanguage = when (locale.language) {
            "vi" -> VIETNAMESE
            "zh" -> if (locale.script == "Hant" || locale.country in setOf("TW", "HK", "MO")) ENGLISH else CHINESE_SIMPLIFIED
            else -> ENGLISH
        }
    }
}
