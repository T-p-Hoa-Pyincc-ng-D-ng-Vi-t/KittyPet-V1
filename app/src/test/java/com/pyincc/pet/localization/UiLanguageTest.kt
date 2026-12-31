package com.pyincc.pet.localization

import org.junit.Assert.assertEquals
import org.junit.Test

class UiLanguageTest {
    @Test fun supportedLanguageTagsRoundTrip() {
        UiLanguage.entries.forEach { language ->
            assertEquals(language, UiLanguage.fromTag(language.tag))
        }
    }

    @Test fun missingOrUnknownSavedLanguageUsesVietnamese() {
        assertEquals(UiLanguage.VIETNAMESE, UiLanguage.fromTag(null))
        assertEquals(UiLanguage.VIETNAMESE, UiLanguage.fromTag("unknown"))
    }

    @Test fun eachDisplayLanguageHasOneExplicitAndroidSpeechLocale() {
        assertEquals("vi-VN", UiLanguage.VIETNAMESE.speechTag)
        assertEquals("en-US", UiLanguage.ENGLISH.speechTag)
        assertEquals("zh-CN", UiLanguage.CHINESE_SIMPLIFIED.speechTag)
    }
}
