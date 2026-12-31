package com.pyincc.pet.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartialTranscriptPolicyTest {
    @Test fun `empty or one letter is not a sentence`() {
        assertFalse(PartialTranscriptPolicy.usable(""))
        assertFalse(PartialTranscriptPolicy.usable("   "))
        assertFalse(PartialTranscriptPolicy.usable(" à "))
    }

    @Test fun `short words heard before android gives up are used`() {
        assertTrue(PartialTranscriptPolicy.usable("hi"))
        assertTrue(PartialTranscriptPolicy.usable("xin chào Pet"))
    }
}
