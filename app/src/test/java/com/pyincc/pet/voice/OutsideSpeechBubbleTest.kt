package com.pyincc.pet.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chủ dự án 31/12/2026: "Text khi voice mới bắt đầu hiện ra, nói tới đâu xong thì text tự xóa" (ngoài Home). */
class OutsideSpeechBubbleTest {
    private val line = "Kitty ăn cá rồi, no căng bụng luôn"

    @Test fun nothingShowsBeforeTheVoiceStarts() {
        val s = OutsideSpeechBubble.show(line, started = false, done = false, rangeEnd = -1, sinceRequestMs = 800, sinceStartMs = 0)
        assertEquals("", s.text)
    }

    @Test fun textFollowsTheWordBeingSpoken() {
        val s = OutsideSpeechBubble.show(line, started = true, done = false, rangeEnd = 5, sinceRequestMs = 900, sinceStartMs = 300)
        assertEquals("Kitty", s.text)
        val later = OutsideSpeechBubble.show(line, started = true, done = false, rangeEnd = 14, sinceRequestMs = 1_900, sinceStartMs = 1_300)
        assertEquals("Kitty ăn cá rồi,", later.text)
    }

    @Test fun textClearsTwoSecondsAfterTheVoiceEnds() {
        val s = OutsideSpeechBubble.show(line, started = true, done = true, rangeEnd = 14, sinceRequestMs = 4_000, sinceStartMs = 3_000)
        assertEquals(line, s.text)
        assertEquals(2_000L, s.holdMs)
    }

    @Test fun lineThatCouldNotBeSpokenStaysLongerToRead() {
        val s = OutsideSpeechBubble.show(line, started = false, done = true, rangeEnd = -1, sinceRequestMs = 100, sinceStartMs = 0)
        assertEquals(line, s.text)
        assertTrue(s.holdMs > OutsideSpeechBubble.CLEAR_AFTER_SPOKEN_MS)
    }

    @Test fun phonesThatNeverReportStartStillRevealTheLine() {
        val early = OutsideSpeechBubble.show(line, started = false, done = false, rangeEnd = -1,
            sinceRequestMs = OutsideSpeechBubble.START_GRACE_MS - 1, sinceStartMs = 0)
        assertEquals("", early.text)
        val late = OutsideSpeechBubble.show(line, started = false, done = false, rangeEnd = -1,
            sinceRequestMs = OutsideSpeechBubble.START_GRACE_MS + 1_000, sinceStartMs = 0)
        assertTrue(late.text.isNotEmpty() && line.startsWith(late.text))
    }
}
