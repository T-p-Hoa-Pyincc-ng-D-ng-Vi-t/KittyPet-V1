package com.pyincc.pet.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.pyincc.pet.localization.UiLanguage

class PetLocalDialogueTest {
    @org.junit.Test fun renamedPetIsUsedByDialogueAndFallback() {
        var name = "Miu"
        val d = PetLocalDialogue(petName = { name })
        org.junit.Assert.assertTrue(d.reply("pet tên gì")!!.contains("Miu"))
        name = "Bông"
        org.junit.Assert.assertTrue(d.fallback("xyz").contains("Bông"))
    }
    @org.junit.Test fun socialPhrasesSelectRealGestures() {
        val d = PetLocalDialogue()
        org.junit.Assert.assertEquals(com.pyincc.pet.petlife.PetAnimation.CLAPPING, d.gesture("vỗ tay"))
        org.junit.Assert.assertEquals(com.pyincc.pet.petlife.PetAnimation.APOLOGIZING, d.gesture("xin lỗi"))
        org.junit.Assert.assertEquals(com.pyincc.pet.petlife.PetAnimation.THANKING, d.gesture("cảm ơn"))
    }

    private val dialogue = PetLocalDialogue()

    @Test
    fun greetingWorksWithoutVietnameseAccents() {
        assertNotNull(dialogue.reply("xin chao Kitty beo"))
    }

    @Test
    fun greetingToleratesASmallTypingError() {
        assertNotNull(dialogue.reply("xin chaoo"))
    }

    @Test
    fun explainsPetOnAsOutsideHomeMode() {
        val reply = dialogue.reply("Pet ON là gì?").orEmpty()

        assertTrue(reply.contains("bên ngoài Home"))
    }

    @Test
    fun explainsVoiceOffAsTextChatMode() {
        val reply = dialogue.reply("Voice OFF dùng thế nào?").orEmpty()

        assertTrue(reply.contains("bàn phím"))
    }

    @Test
    fun supportsAppNavigationHelp() {
        assertTrue(dialogue.reply("Dạy pet thế nào?").orEmpty().contains("khi tớ nói"))
        assertTrue(dialogue.reply("Làm việc với pet được không?").orEmpty().contains("chưa giúp Sen làm việc"))
    }

    @Test
    fun supportsLocalTimeAndDateQuestions() {
        assertNotNull(dialogue.reply("mấy giờ rồi"))
        assertNotNull(dialogue.reply("hôm nay ngày mấy"))
    }

    @Test
    fun unknownQuestionStatesGatewayLimitAndSuggestsTopics() {
        val reply = dialogue.fallback("Giải thích vật lý lượng tử cho Sen")

        assertTrue(reply.contains("Kitty béo chưa biết"))
        assertTrue(!reply.contains("Gateway"))
        // 31/12/2026: Pet chỉ cách dạy bằng lời nói.
        assertTrue(reply.contains("khi tớ nói"))
        assertTrue(reply.length < 110)
    }

    @Test fun sleepHelpUsesTheApproved2100To0600Window() {
        val reply = dialogue.reply("Kitty béo ngủ lúc nào?").orEmpty()

        assertTrue(reply.contains("23:00"))
        assertTrue(reply.contains("06:00"))
    }

    @Test fun englishAndChineseVoiceIntentsUseTheSameLocalCatalogAsSettings() {
        var selected = UiLanguage.ENGLISH
        val words = mapOf(
            "dialogue.GREETING" to "Hello from {pet}",
            "dialogue.NAME" to "I am {pet}",
            "dialogue.UNKNOWN" to "{pet} does not know yet",
        )
        val pet = PetLocalDialogue(
            petName = { "Miu" }, language = { selected }, translate = { words[it] ?: it },
        )
        assertEquals("Hello from Miu", pet.reply("hello"))
        assertEquals("I am Miu", pet.reply("what is your name"))
        selected = UiLanguage.CHINESE_SIMPLIFIED
        assertEquals("Hello from Miu", pet.reply("你好"))
        assertEquals("I am Miu", pet.reply("你叫什么名字"))
        assertEquals("Miu does not know yet", pet.fallback("未知的问题"))
    }
}
