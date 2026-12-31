package com.pyincc.pet.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceInteractionSessionTest {
    @Test
    fun `five minute timeout stops listening but keeps Voice enabled`() {
        val session = VoiceInteractionSession(timeoutMs = 5 * 60_000L)
        session.enable(nowMs = 0L)

        assertTrue(session.isEnabled())
        assertTrue(session.shouldStopListening(nowMs = 5 * 60_000L + 1L))
        assertTrue(session.isEnabled())
    }

    @Test
    fun `voice remains active while interactions refresh the five second window`() {
        val session = VoiceInteractionSession(timeoutMs = 5_000L)
        session.enable(nowMs = 0L)
        session.touch(nowMs = 4_999L)

        assertTrue(session.isActive(nowMs = 9_999L))
        assertFalse(session.isActive(nowMs = 10_001L))
    }

    @Test
    fun `voice off never becomes active from timeout polling`() {
        val session = VoiceInteractionSession(timeoutMs = 5_000L)
        session.disable()

        assertFalse(session.isActive(nowMs = 0L))
    }
}
