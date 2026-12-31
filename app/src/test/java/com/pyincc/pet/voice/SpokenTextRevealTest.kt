package com.pyincc.pet.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTextRevealTest {
    private val line = "Hihi, Kitty thích được vuốt ve lắm."

    @Test fun `not speaking shows the whole line`() {
        assertEquals(line, SpokenTextReveal.visible(line, speaking = false, rangeEnd = 3, elapsedMs = 0))
    }

    @Test fun `word range from the engine reveals up to the end of that word`() {
        assertEquals("", SpokenTextReveal.visible(line, true, rangeEnd = 0, elapsedMs = 0))
        assertEquals("Hihi,", SpokenTextReveal.visible(line, true, rangeEnd = 5, elapsedMs = 0))
        assertEquals("Hihi, Kitty", SpokenTextReveal.visible(line, true, rangeEnd = 8, elapsedMs = 0))
        assertEquals(line, SpokenTextReveal.visible(line, true, rangeEnd = 99, elapsedMs = 0))
    }

    @Test fun `without word ranges the line grows with time and never cuts a word`() {
        val early = SpokenTextReveal.visible(line, true, rangeEnd = -1, elapsedMs = 500)
        val later = SpokenTextReveal.visible(line, true, rangeEnd = -1, elapsedMs = 2_000)
        assert(line.startsWith(early) && line.startsWith(later) && later.length > early.length)
        assert(early.isEmpty() || early.length == line.length || line[early.length] == ' ')
        assertEquals(line, SpokenTextReveal.visible(line, true, rangeEnd = -1, elapsedMs = 60_000))
    }
}
