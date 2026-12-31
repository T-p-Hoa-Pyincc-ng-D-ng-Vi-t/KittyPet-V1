package com.pyincc.pet.petlife

import com.pyincc.pet.localization.UiLanguage
import com.pyincc.pet.render3d.PetAnimationPresentationPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.util.Random

/** Chủ dự án 21/12/2026: mở Home là Pet luôn chào một câu kèm động tác, câu đổi theo lần mở và theo buổi. */
class HomeGreetingPolicyTest {
    private val day = LocalDate.of(2026, 12, 21)

    @Test fun firstOpenOfTheDayUsesTheOwnersLine() {
        val (state, greeting) = HomeGreetingPolicy.next(day, LocalTime.of(9, 0), null, "Mimi", random = Random(1))
        assertEquals("Mimi, chào bạn! Hôm nay bạn muốn Mimi chơi cùng hay tâm sự, cho Mimi tới trường, hay đi dạo nào? Vui quá!", greeting.text)
        assertEquals(PetAnimation.PLAYFUL, greeting.animation)
        assertEquals(1, state.opensToday)
    }

    @Test fun laterOpensFollowTheTimeOfDayAndNeverRepeatTheLastLine() {
        var state = HomeGreetingPolicy.next(day, LocalTime.of(12, 0), null, "Mimi").first
        var last = state.lastLineId
        repeat(6) {
            val (next, greeting) = HomeGreetingPolicy.next(day, LocalTime.of(12, 30), state, "Mimi", random = Random(it.toLong()))
            assertNotEquals(last, greeting.id)
            if (next.opensToday < 4) assertTrue(greeting.id.startsWith("noon_"))
            state = next; last = greeting.id
        }
        val sleepy = HomeGreetingPolicy.next(day, LocalTime.of(12, 0), HomeGreetingState(day.toString(), 1, "noon_lunch"), "Mimi").second
        assertEquals("Lại tìm Mimi à? Trưa rồi, Mimi buồn ngủ quá, oaoa…", sleepy.text)
    }

    @Test fun aNewDayStartsAgainWithTheOwnersLine() {
        val yesterday = HomeGreetingState(day.minusDays(1).toString(), 7, "evening_wait")
        val (state, greeting) = HomeGreetingPolicy.next(day, LocalTime.of(20, 0), yesterday, "Mimi")
        assertEquals("first", greeting.id); assertEquals(1, state.opensToday)
    }

    @Test fun everyGreetingUsesAnActionThatChainsIntoTheOpeningGroup() {
        val times = listOf(7, 12, 15, 20).map { LocalTime.of(it, 0) }
        for (language in UiLanguage.entries) for (time in times) for (opens in 0..6) {
            val prev = if (opens == 0) null else HomeGreetingState(day.toString(), opens, null)
            val greeting = HomeGreetingPolicy.next(day, time, prev, "Mimi", language, Random(opens.toLong())).second
            assertTrue(greeting.id, PetAnimationPresentationPolicy.isTransientAction(greeting.animation))
            assertTrue(greeting.text.contains("Mimi"))
        }
    }

    @Test fun thinkingLeadOnlyWhenThePetDoesNotKnowOrExplainsAtLength() {
        val leads = (0L..30L).mapNotNull { PetThinkingLines.lead(false, "x", "Mimi", UiLanguage.VIETNAMESE, Random(it)) }.toSet()
        assertTrue("Chờ chút nào, Mimi đang kiểm tra thông tin đây, vội vã gì…" in leads)
        assertEquals(31, (0L..30L).count { PetThinkingLines.lead(false, "x", "Mimi", UiLanguage.VIETNAMESE, Random(it)) != null })
        assertEquals(null, PetThinkingLines.lead(true, "Meo meo!", "Mimi", UiLanguage.VIETNAMESE))
        val long = "a".repeat(PetThinkingLines.EXPLAIN_MIN_CHARS)
        assertTrue(PetThinkingLines.lead(true, long, "Mimi", UiLanguage.ENGLISH)!!.contains("Mimi"))
    }
}
