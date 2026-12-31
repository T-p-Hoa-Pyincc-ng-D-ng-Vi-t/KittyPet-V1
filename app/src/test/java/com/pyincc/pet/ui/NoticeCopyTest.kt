package com.pyincc.pet.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeCopyTest {
    @Test
    fun `notice copy is trimmed and bounded to one compact line`() {
        val copy = compactNoticeCopy("  Voice đã tắt — microphone sẽ không tự bật lại  ")

        assertTrue(copy.length <= NOTICE_MAX_CHARS)
        assertEquals("Voice đã tắt — microphone…", copy)
    }

    @Test
    fun `short notice remains unchanged`() {
        assertEquals("Pet đã ăn", compactNoticeCopy("Pet đã ăn"))
    }
}
