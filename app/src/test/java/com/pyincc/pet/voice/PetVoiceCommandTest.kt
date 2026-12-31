package com.pyincc.pet.voice

import org.junit.Assert.*
import org.junit.Test

class PetVoiceCommandTest {
    @Test fun petAddressDoesNotOverrideSpecificAction() {
        assertEquals("REST", parsePetVoiceCommand("Pet ngủ đi")?.actionId)
        assertEquals("FEED", parsePetVoiceCommand("Pet cho ăn")?.actionId)
        assertEquals("PLAY", parsePetVoiceCommand("Pet chơi")?.actionId)
        assertEquals("WAKE", parsePetVoiceCommand("Pet thức dậy")?.actionId)
    }
    @Test fun incidentalSubstringsAreNotCommands() {
        assertNull(parsePetVoiceCommand("Chiếc khăn màu xanh"))
        assertNull(parsePetVoiceCommand("Tôi đang học marketing"))
    }
    @Test fun punctuationAndCaseAreNormalized() {
        assertEquals("REST", parsePetVoiceCommand("PET, NGỦ ĐI!")?.actionId)
        assertEquals("PET", parsePetVoiceCommand("vuốt ve")?.actionId)
    }
}
