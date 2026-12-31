package com.pyincc.pet.petlife

import org.junit.Assert.assertEquals
import org.junit.Test

class PetSpeechLayerStateTest {
    @Test fun `store starts silent and repeated transitions are idempotent`() {
        val store = PetSpeechStateStore()
        assertEquals(MouthSpeechState.SILENT, store.state.value)

        store.startSpeaking()
        store.startSpeaking()
        assertEquals(MouthSpeechState.SPEAKING, store.state.value)

        store.stopSpeaking()
        store.stopSpeaking()
        assertEquals(MouthSpeechState.SILENT, store.state.value)
    }
}
