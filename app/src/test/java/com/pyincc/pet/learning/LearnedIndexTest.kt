package com.pyincc.pet.learning

import com.pyincc.pet.voice.PetLocalDialogue
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bước 4 (18/12/2026): chỉ mục bài đã học cho kết quả giống quét hết, nhưng nhanh khi có nhiều bài. */
class LearnedIndexTest {
    private fun item(value: String) = LearnedItem(LearningKind.KNOWLEDGE, value, 1.0, LearningSource.INTERACTION, Instant.EPOCH)

    private val lessons: List<LearnedItem> = buildList {
        repeat(3000) { add(item("Ghi chú số $it về món ${listOf("phở", "bún", "cơm", "cháo")[it % 4]}: nội dung $it")) }
        add(item("Mật khẩu wifi: abc123"))
        add(item("Lịch tập gym của tớ: thứ 2, 4, 6"))
        add(item("Pet: là bạn thân của Sen"))
        add(item("Giờ ngủ: 22h"))
        add(item("Giờ ngủ: 21h"))
    }

    @Test fun `index finds the same answer as scanning every lesson`() {
        val recall = LearnedRecall()
        val index = LearnedIndex(lessons)
        listOf("mật khẩu wifi là gì", "hôm nào tập gym nhỉ, lịch thế nào", "giờ ngủ của tớ", "pet là ai",
            "ghi chú số 1234 về món gì", "hôm nay trời đẹp", "gym", "").forEach { q ->
            assertEquals(q, recall.bestMatch(q, lessons)?.answer, recall.bestMatch(q, index.candidates(q))?.answer)
            assertEquals(q, recall.strongMatch(q, lessons)?.answer, recall.strongMatch(q, index.candidates(q))?.answer)
        }
    }

    @Test fun `index narrows thousands of lessons to the few that share a word`() {
        val index = LearnedIndex(lessons)
        assertTrue(index.candidates("mật khẩu wifi").size < 5)
    }

    @Test fun `Pet answers from taught lessons when there are many of them`() {
        val dialogue = PetLocalDialogue(knowledge = { lessons })
        assertEquals("Tớ đã học: abc123", dialogue.reply("mật khẩu wifi nhà mình là gì"))
        assertEquals("Tớ đã học: 21h", dialogue.reply("giờ ngủ của tớ là mấy giờ"))
        val started = System.nanoTime()
        repeat(200) { dialogue.reply("lịch tập gym thế nào") }
        assertTrue("200 câu hỏi phải xong dưới 2 giây", (System.nanoTime() - started) < 2_000_000_000L)
    }
}
