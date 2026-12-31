package com.pyincc.pet.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTurnLogTest {
    @Test fun linesShowTimeSinceMicTapAndSincePreviousStep() {
        val log = VoiceTurnLog()
        log.startTurn(1_000L, "Chạm Mic")
        log.add(1_250L, "Bắt đầu nghe")
        log.add(4_750L, "Pet nói")
        assertEquals(listOf("0ms  Chạm Mic", "250ms (+250ms)  Bắt đầu nghe", "3.8s (+3.5s)  Pet nói"), log.lines())
    }

    @Test fun keepsOnlyTheNewestLines() {
        val log = VoiceTurnLog(capacity = 3)
        log.startTurn(0L, "a")
        log.add(1L, "b"); log.add(2L, "c"); log.add(3L, "d")
        assertEquals(3, log.lines().size)
        assertTrue(log.lines().last().endsWith("d"))
        assertTrue(log.lines().first().endsWith("b"))
    }

    @Test fun longEventsAreCutAndFlattened() {
        val log = VoiceTurnLog()
        log.add(0L, "dòng\nmới " + "x".repeat(200))
        val line = log.lines().single()
        assertTrue('\n' !in line)
        assertTrue(line.length <= VoiceTurnLog.MAX_EVENT_CHARS + 10)
    }
}
