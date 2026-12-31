package com.pyincc.pet.voice

import com.pyincc.pet.localization.UiLanguage
import com.pyincc.pet.privacy.PrivacyBoundary
import org.junit.Assert.*
import org.junit.Test

class VoiceActionRegistryTest {
    @Test fun voiceActionsRespectSelectedLanguageAndNegation() {
        assertEquals("PLAY", parsePetVoiceCommand("play with me", UiLanguage.ENGLISH)?.actionId)
        assertNull(parsePetVoiceCommand("do not play with me", UiLanguage.ENGLISH))
        assertEquals("PLAY", parsePetVoiceCommand("一起玩吧", UiLanguage.CHINESE_SIMPLIFIED)?.actionId)
        assertNull(parsePetVoiceCommand("不要一起玩", UiLanguage.CHINESE_SIMPLIFIED))
        assertNull(parsePetVoiceCommand("一起玩吧", UiLanguage.ENGLISH))
    }
    @Test fun onlyRegisteredStructuredActionsExecute() {
        var called = false
        val registry = VoiceActionRegistry(PrivacyBoundary())
        registry.register("SET_REMINDER") { called = true; true }
        assertTrue(registry.execute(VoiceIntent("SET_REMINDER", mapOf("text" to "drink water"))))
        assertTrue(called)
        assertFalse(registry.execute(VoiceIntent("UNKNOWN")))
    }
}
