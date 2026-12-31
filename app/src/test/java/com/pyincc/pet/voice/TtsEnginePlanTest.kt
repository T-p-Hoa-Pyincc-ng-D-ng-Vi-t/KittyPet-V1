package com.pyincc.pet.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TtsEnginePlanTest {
    private val samsung = "com.samsung.SMT"

    @Test fun samsungDefaultWithoutVietnameseFallsBackToGoogle() {
        assertEquals(TtsEnginePlan.GOOGLE_TTS,
            TtsEnginePlan.next(samsung, listOf(samsung, TtsEnginePlan.GOOGLE_TTS), tried = setOf(samsung)))
    }

    @Test fun stopsWhenEveryEngineWasTried() {
        assertNull(TtsEnginePlan.next(samsung, listOf(samsung, TtsEnginePlan.GOOGLE_TTS),
            tried = setOf(samsung, TtsEnginePlan.GOOGLE_TTS)))
        assertNull(TtsEnginePlan.next(samsung, listOf(samsung), tried = setOf(samsung)))
    }

    @Test fun otherEnginesAreTriedAfterGoogle() {
        assertEquals("org.other.tts",
            TtsEnginePlan.next(samsung, listOf(samsung, "org.other.tts", TtsEnginePlan.GOOGLE_TTS),
                tried = setOf(samsung, TtsEnginePlan.GOOGLE_TTS)))
    }
}
