package com.pyincc.pet.localization

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceLanguageTest {
    @Test fun firstLaunchFollowsThePhoneLanguage() {
        assertEquals(UiLanguage.VIETNAMESE, UiLanguage.fromDevice(Locale.forLanguageTag("vi-VN")))
        assertEquals(UiLanguage.CHINESE_SIMPLIFIED, UiLanguage.fromDevice(Locale.forLanguageTag("zh-CN")))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromDevice(Locale.forLanguageTag("en-GB")))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromDevice(Locale.forLanguageTag("th-TH")))
        assertEquals(UiLanguage.ENGLISH, UiLanguage.fromDevice(Locale.forLanguageTag("zh-TW")))
    }
}
