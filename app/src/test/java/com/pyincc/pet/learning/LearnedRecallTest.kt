package com.pyincc.pet.learning

import com.pyincc.pet.voice.PetLocalDialogue
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnedRecallTest {
    private fun item(value: String) = LearnedItem(LearningKind.KNOWLEDGE, value, 1.0, LearningSource.INTERACTION, Instant.EPOCH)

    @Test fun titleInQuestionIsAStrongMatchIgnoringAccents() {
        val m = LearnedRecall().strongMatch("Pet ơi, mật khẩu wifi nhà mình là gì?", listOf(item("Mật khẩu wifi: abc123")))!!
        assertEquals("abc123", m.answer)
        assertTrue(m.strong)
        assertEquals("abc123", LearnedRecall().strongMatch("mat khau wifi", listOf(item("Mật khẩu wifi: abc123")))!!.answer)
    }

    @Test fun fuzzyMatchNeedsEnoughSharedWords() {
        val items = listOf(item("Lịch tập gym của tớ: thứ 2, 4, 6"))
        assertEquals("thứ 2, 4, 6", LearnedRecall().bestMatch("hôm nào tập gym nhỉ, lịch thế nào", items)!!.answer)
        assertNull(LearnedRecall().bestMatch("hôm nay trời đẹp", items))
        assertNull(LearnedRecall().bestMatch("gym", items))
    }

    @Test fun newestLessonWinsWhenTwoMatchEqually() {
        val items = listOf(item("Giờ ngủ: 22h"), item("Giờ ngủ: 21h"))
        assertEquals("21h", LearnedRecall().strongMatch("giờ ngủ của tớ", items)!!.answer)
    }

    @Test fun dialogueAnswersFromLearnedLessonsAndFallsBackHonestly() {
        val learned = mutableListOf<LearnedItem>()
        val d = PetLocalDialogue(petName = { "Miu" }, knowledge = { learned })
        assertNull(d.reply("mật khẩu wifi là gì"))
        learned += item("Mật khẩu wifi: abc123")
        assertEquals("Tớ đã học: abc123", d.reply("mật khẩu wifi là gì"))
        // Câu chào chung vẫn do bộ ý định cục bộ trả lời.
        assertTrue(d.reply("xin chào")!!.contains("Miu"))
    }

    @Test fun strongLessonOverridesGenericIntent() {
        val d = PetLocalDialogue(knowledge = { listOf(item("Giờ uống thuốc: 8h sáng")) })
        assertEquals("Tớ đã học: 8h sáng", d.reply("giờ uống thuốc là mấy giờ"))
    }
}
