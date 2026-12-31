package com.pyincc.pet.voice
import org.junit.Assert.*
import org.junit.Test
class PetDialogueRegressionTest {
    @Test fun repliesToMicrophoneCheck() {
        assertNotNull(PetLocalDialogue().reply("alo alo"))
        assertNotNull(PetLocalDialogue().reply("Alo, alo!"))
    }
    @Test fun noFalseGreetingMatch() { assertNull(PetLocalDialogue().reply("aloha")) }
    @Test fun unsupportedLaunchIsExplainedHonestly() {
        val reply = PetLocalDialogue().reply("mở google")
        assertNotNull(reply)
        assertTrue(reply!!.contains("chưa"))
        assertFalse(reply.contains("đã mở"))
    }
    @Test fun unknownTextStillGetsAnHonestLocalFallbackWithoutAnApi() {
        val reply = PetLocalDialogue().fallback("kể cho Sen nghe một chuyện bất kỳ")
        assertTrue(reply.isNotBlank())
        assertTrue(reply.contains("chưa hiểu") || reply.contains("Sen"))
    }
    // 14/12/2026: chủ dự án hỏi tên Pet thì Pet trả lời "chưa hiểu".
    @Test fun nameQuestionsInEverydayWordsAreUnderstood() {
        val pet = PetLocalDialogue(petName = { "Kitty béo" })
        listOf("Bạn tên là gì?", "em tên gì", "bạn là ai vậy", "tên của bạn là gì").forEach {
            assertTrue(it, pet.reply(it).orEmpty().contains("Kitty béo"))
        }
    }
    @Test fun newEverydayQuestionsGetAnAnswer() {
        val pet = PetLocalDialogue()
        listOf("bạn mấy tuổi", "bạn thích gì", "kể chuyện cười đi", "giỏi quá", "chán quá",
            "chúc ngủ ngon", "meo meo", "nhảy đi", "hát đi", "bạn biết làm gì").forEach {
            assertNotNull(it, pet.reply(it))
        }
    }
    // 31/12/2026 (ảnh thử UAT-1 trên máy thật): "ăn chưa", "mày biết hát" Pet trả lời chưa biết.
    @Test fun everydayFoodAndSingQuestionsFromThePhoneTestGetAnAnswer() {
        val pet = PetLocalDialogue(petName = { "Kitty béo" })
        listOf("ăn chưa", "Kitty ăn cơm chưa", "đói không", "mày biết hát", "biết hát không", "hát được không", "biết nhảy không").forEach {
            assertNotNull(it, pet.reply(it))
        }
        val ate = pet.reply("ăn chưa").orEmpty()
        assertTrue(ate, ate.contains("ăn") && ate.contains("Sen"))
    }
    @Test fun shortNewPhrasesDoNotMatchByGuessing() {
        assertNull(PetLocalDialogue().reply("tắt đi"))
        assertNull(PetLocalDialogue().reply("kéo đi"))
    }
}
