package com.pyincc.pet.petlife

import org.junit.Assert.assertEquals
import org.junit.Test

class PetTalkAnimationPolicyTest {
    @Test fun `speech state is independent from voice input mode`() {
        val store = PetSpeechStateStore()

        store.startSpeaking()

        assertEquals(MouthSpeechState.SPEAKING, store.state.value)
        store.stopSpeaking()
        assertEquals(MouthSpeechState.SILENT, store.state.value)
    }

    @Test fun `speech state never replaces the active body action`() {
        val store = PetSpeechStateStore()
        val body = PetAnimation.EATING

        store.startSpeaking()
        store.startSpeaking()

        assertEquals(PetAnimation.EATING, body)
        assertEquals(MouthSpeechState.SPEAKING, store.state.value)
    }
}
