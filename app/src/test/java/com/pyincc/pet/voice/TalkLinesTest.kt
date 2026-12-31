package com.pyincc.pet.voice

import com.pyincc.pet.voice.TalkLines.Speaker.PET
import com.pyincc.pet.voice.TalkLines.Speaker.USER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TalkLinesTest {
    @Test fun `keeps only one history line and one current line`() {
        var log = emptyList<TalkLines.Line>()
        log = TalkLines.push(log, USER, "xin chào")
        log = TalkLines.push(log, PET, "Chào Sen")
        log = TalkLines.push(log, USER, "đi chơi không")
        assertEquals(2, log.size)
        assertEquals(TalkLines.Line(PET, "Chào Sen"), TalkLines.history(log))
        assertEquals(TalkLines.Line(USER, "đi chơi không"), TalkLines.current(log))
    }

    @Test fun `partial mic text replaces the user line instead of becoming history`() {
        var log = TalkLines.push(emptyList(), PET, "Meo")
        log = TalkLines.push(log, USER, "xin")
        log = TalkLines.push(log, USER, "xin chào")
        assertEquals(TalkLines.Line(PET, "Meo"), TalkLines.history(log))
        assertEquals(TalkLines.Line(USER, "xin chào"), TalkLines.current(log))
    }

    @Test fun `blank text and a repeated Pet line change nothing`() {
        val log = TalkLines.push(emptyList(), PET, "Meo")
        assertEquals(log, TalkLines.push(log, USER, "  "))
        assertEquals(log, TalkLines.push(log, PET, "Meo"))
        assertNull(TalkLines.history(log))
    }

    @Test fun `two different Pet lines in a row push the first into history`() {
        var log = TalkLines.push(emptyList(), PET, "Meo")
        log = TalkLines.push(log, PET, "Gãi tai đi")
        assertEquals(TalkLines.Line(PET, "Meo"), TalkLines.history(log))
        assertEquals(TalkLines.Line(PET, "Gãi tai đi"), TalkLines.current(log))
    }
}
