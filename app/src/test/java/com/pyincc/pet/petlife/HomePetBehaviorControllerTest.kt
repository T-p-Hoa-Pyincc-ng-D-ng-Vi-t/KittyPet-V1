package com.pyincc.pet.petlife

import java.time.LocalTime
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePetBehaviorControllerTest {
    private val daytime = HomePetNow(1_000L, LocalTime.of(10, 0))

    // Chủ dự án 21/12/2026 (thay hàng chờ 14/12): chạm lúc Pet đang làm động tác thì Pet phản ứng ngay, không xếp hàng.
    // Chỉ chạm dồn quá sát (dưới TOUCH_SPAM_GAP_MS) bị bỏ qua.
    @Test fun `a touch interrupts the running action at once and only too-close spam taps are dropped`() {
        val c = controller()
        c.enterHome(daytime)
        val first = c.interact(PetAnimation.EATING, daytime, "Ăn", audible = true)
        val spam = c.interact(PetAnimation.CLAPPING, daytime.copy(epochMillis = 1_100L), "Vỗ tay", audible = true)
        assertEquals(first, spam)

        val clap = c.interact(PetAnimation.CLAPPING, daytime.copy(epochMillis = 1_000L + HomePetBehaviorController.TOUCH_SPAM_GAP_MS), "Vỗ tay", audible = true)
        assertEquals(PetAnimation.CLAPPING, clap.animation)
        assertEquals("Vỗ tay", clap.speech?.text)
        assertTrue(clap.version > first.version)

        // Câu cũ báo xong muộn không làm gì động tác mới.
        assertEquals(clap, c.speechFinished(requireNotNull(first.speech).token, daytime.copy(epochMillis = 2_000L)))
        val afterBody = c.bodyActionFinished(clap.version, daytime.copy(epochMillis = 4_000L))
        val done = c.speechFinished(requireNotNull(afterBody.speech).token, daytime.copy(epochMillis = 4_500L))
        assertEquals(PetAnimation.STANDING, done.animation)
        assertFalse(done.actionInProgress)
    }

    @Test fun `daytime entry renders stand before the first approved routine`() {
        val controller = controller()

        val entered = controller.enterHome(daytime)
        assertEquals(HomePetPhase.ACTIVE, entered.phase)
        assertEquals(PetAnimation.STANDING, entered.animation)
        assertNull(entered.speech)

        val routine = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = true)
        assertTrue(routine.animation in APPROVED_ROUTINE_ANIMATIONS)
        // 21/12/2026: mở Home là Pet luôn chào; lần đầu trong ngày dùng câu chủ dự án đưa, kèm động tác chào.
        assertEquals(HomePetSpeechPurpose.GREETING, routine.speech?.purpose)
        assertTrue(routine.speech?.audible == true)
        assertTrue(routine.speech!!.text.startsWith("Kitty béo, chào bạn!"))
        assertEquals(PetAnimation.PLAYFUL, routine.animation)
    }

    @Test fun `sleep-window entry stays asleep until a real interaction wakes through stand`() {
        val controller = controller()
        val sleeping = controller.enterHome(HomePetNow(5_000L, LocalTime.of(23, 0)))
        assertEquals(HomePetPhase.SCHEDULED_SLEEP, sleeping.phase)
        assertEquals(PetAnimation.SLEEP, sleeping.animation)

        val waking = controller.interact(
            animation = PetAnimation.HAPPY,
            now = HomePetNow(5_100L, LocalTime.of(23, 1)),
            text = "Kitty béo tỉnh rồi",
            audible = true,
        )
        assertEquals(PetAnimation.STANDING, waking.animation)
        assertNull(waking.speech)

        val action = controller.bodyActionFinished(waking.version, HomePetNow(5_400L, LocalTime.of(23, 1)))
        assertEquals(PetAnimation.HAPPY, action.animation)
        assertEquals("Kitty béo tỉnh rồi", action.speech?.text)
    }

    @Test fun `completed action is held and arms exactly three minutes of home inactivity`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val routine = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = true)

        controller.speechFinished(requireNotNull(routine.speech).token, daytime.copy(epochMillis = 2_000L))
        val held = finishOpening(controller, controller.state, daytime.copy(epochMillis = 2_500L))

        assertEquals(PetAnimation.STANDING, held.animation)
        assertEquals(2_500L + HomePetBehaviorController.INACTIVITY_MS, held.deadlineAtMs)
        assertNull(held.speech)
    }

    @Test fun `eating completion releases one-shot and returns to standing`() {
        val controller = controller()
        controller.enterHome(daytime)
        val eating = controller.interact(PetAnimation.EATING, daytime, audible = false)
        val done = controller.bodyActionFinished(eating.version, daytime.copy(epochMillis = 4_000L))
        assertEquals(PetAnimation.STANDING, done.animation)
        assertFalse(done.actionInProgress)
        assertTrue(done.version > eating.version)
        assertEquals(done, controller.bodyActionFinished(eating.version, daytime.copy(epochMillis = 5_000L)))
    }
    @Test fun `inactivity runs one final routine then bedtime speech then sleep`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val first = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        val held = finishOpening(controller, first, daytime.copy(epochMillis = 2_000L))

        val finalRoutine = controller.inactivityElapsed(
            held.transitionToken,
            HomePetNow(requireNotNull(held.deadlineAtMs), LocalTime.of(10, 3)),
            voiceEnabled = false,
        )
        assertEquals(HomePetPhase.INACTIVITY_ROUTINE, finalRoutine.phase)
        assertTrue(finalRoutine.animation in APPROVED_ROUTINE_ANIMATIONS)

        val bedtime = controller.bodyActionFinished(finalRoutine.version, HomePetNow(183_500L, LocalTime.of(10, 3)))
        assertEquals(HomePetPhase.BEDTIME_SPEECH, bedtime.phase)
        assertEquals("Kitty béo buồn ngủ rồi, ngủ một chút nhé. Chạm là tớ dậy ngay.", bedtime.speech?.text)
        assertFalse(requireNotNull(bedtime.speech).audible)

        val asleep = controller.speechFinished(requireNotNull(bedtime.speech).token, HomePetNow(184_000L, LocalTime.of(10, 3)))
        assertEquals(HomePetPhase.INACTIVITY_SLEEP, asleep.phase)
        assertEquals(PetAnimation.SLEEP, asleep.animation)
    }

    @Test fun `interaction invalidates an old inactivity token`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val first = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        val held = finishOpening(controller, first, daytime.copy(epochMillis = 2_000L))
        val oldToken = held.transitionToken

        controller.interact(PetAnimation.PLAYFUL, daytime.copy(epochMillis = 3_000L), "Chơi nào", audible = false)
        val unchanged = controller.inactivityElapsed(oldToken, daytime.copy(epochMillis = 182_000L), voiceEnabled = false)

        assertEquals(PetAnimation.PLAYFUL, unchanged.animation)
        assertEquals(HomePetPhase.ACTIVE, unchanged.phase)
    }

    @Test fun `interaction invalidates stale bedtime speech completion`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val first = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        val held = finishOpening(controller, first, daytime.copy(epochMillis = 2_000L))
        val finalRoutine = controller.inactivityElapsed(
            held.transitionToken,
            HomePetNow(requireNotNull(held.deadlineAtMs), LocalTime.of(10, 3)),
            voiceEnabled = true,
        )
        val bodyDone = controller.bodyActionFinished(finalRoutine.version, HomePetNow(183_500L, LocalTime.of(10, 3)))
        assertEquals(HomePetPhase.INACTIVITY_ROUTINE, bodyDone.phase)
        val bedtime = controller.speechFinished(
            requireNotNull(bodyDone.speech).token,
            HomePetNow(183_700L, LocalTime.of(10, 3)),
        )
        assertEquals(HomePetPhase.BEDTIME_SPEECH, bedtime.phase)
        val staleSpeechToken = requireNotNull(bedtime.speech).token

        controller.interact(PetAnimation.PLAYFUL, daytime.copy(epochMillis = 184_000L), "Chơi nào", audible = true)
        val unchanged = controller.speechFinished(staleSpeechToken, daytime.copy(epochMillis = 184_500L))

        assertEquals(HomePetPhase.ACTIVE, unchanged.phase)
        assertEquals(PetAnimation.PLAYFUL, unchanged.animation)
        assertEquals("Chơi nào", unchanged.speech?.text)
    }

    @Test fun `extra tap while waking keeps the first queued interaction`() {
        val controller = controller()
        controller.enterHome(HomePetNow(5_000L, LocalTime.of(23, 0)))
        val waking = controller.interact(
            PetAnimation.HAPPY,
            HomePetNow(5_100L, LocalTime.of(23, 1)),
            "Cũ",
            audible = true,
        )

        val spam = controller.interact(
            PetAnimation.EATING,
            HomePetNow(5_200L, LocalTime.of(23, 1)),
            "Mới",
            audible = true,
        )
        val completed = controller.bodyActionFinished(spam.version, HomePetNow(8_200L, LocalTime.of(23, 1)))

        assertEquals(PetAnimation.HAPPY, completed.animation)
        assertEquals("Cũ", completed.speech?.text)
        assertEquals(waking, spam)
    }

    @Test fun `user interaction deadline is measured from interaction not animation completion`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val opening = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        // Cho bộ mở phòng chạy xong trước để đo hạn 5 phút từ lúc chạm.
        finishOpening(controller, opening, daytime.copy(epochMillis = 1_500L))

        val action = controller.interact(
            PetAnimation.EATING,
            daytime.copy(epochMillis = 2_000L),
            audible = false,
        )
        assertEquals(PetAnimation.EATING, action.animation)
        val held = controller.bodyActionFinished(action.version, daytime.copy(epochMillis = 5_000L))

        assertEquals(PetAnimation.STANDING, held.animation)
        assertEquals(2_000L + HomePetBehaviorController.INACTIVITY_MS, held.deadlineAtMs)
    }

    @Test fun `wake through stand keeps deadline anchored to the original interaction`() {
        val controller = controller()
        controller.enterHome(HomePetNow(5_000L, LocalTime.of(23, 0)))
        val waking = controller.interact(
            PetAnimation.HAPPY,
            HomePetNow(5_100L, LocalTime.of(23, 1)),
            audible = false,
        )
        val action = controller.bodyActionFinished(waking.version, HomePetNow(5_400L, LocalTime.of(23, 1)))
        val held = controller.bodyActionFinished(action.version, HomePetNow(7_400L, LocalTime.of(23, 1)))

        assertEquals(5_100L + HomePetBehaviorController.INACTIVITY_MS, held.deadlineAtMs)
    }

    @Test fun `duplicate completion callback cannot move an armed deadline`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val action = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        val first = finishOpening(controller, action, daytime.copy(epochMillis = 5_000L))

        val duplicate = controller.bodyActionFinished(action.version, daytime.copy(epochMillis = 9_000L))

        assertEquals(first, duplicate)
        assertEquals(5_000L + HomePetBehaviorController.INACTIVITY_MS, duplicate.deadlineAtMs)
    }

    @Test fun `leaving home disables scheduler and stale scene callbacks`() {
        val controller = controller()
        val entered = controller.enterHome(daytime)
        val inactive = controller.leaveHome()
        assertEquals(HomePetPhase.INACTIVE, inactive.phase)

        val stale = controller.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 2_000L), voiceEnabled = true)
        assertEquals(HomePetPhase.INACTIVE, stale.phase)
        assertEquals(PetAnimation.STANDING, stale.animation)
    }

    @Test fun `opening the room plays one of four action groups then stands and never repeats the last group`() {
        // Chủ dự án 10/12/2026: mở phòng chạy ngẫu nhiên 1 trong 4 bộ động tác (dùng chung với Outhome).
        assertEquals(4, PetActionGroups.OPENING.size)
        val c = controller()
        var previous: Int? = null
        repeat(12) { round ->
            val t = 10_000L * (round + 1)
            val entered = c.enterHome(daytime.copy(epochMillis = t))
            var s = c.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = t + 100), voiceEnabled = false)
            val group = PetActionGroups.OPENING[requireNotNull(c.lastOpeningGroup)]
            if (previous != null) assertTrue(c.lastOpeningGroup != previous)
            previous = c.lastOpeningGroup
            val played = mutableListOf(s.animation)
            var guard = 0
            while (s.actionInProgress && guard++ < 10) {
                s.speech?.let { s = c.speechFinished(it.token, daytime.copy(epochMillis = t + 200)) }
                s = c.bodyActionFinished(s.version, daytime.copy(epochMillis = t + 300))
                if (s.actionInProgress) played += s.animation
            }
            assertTrue("bộ $group phải chạy hết, đã chạy $played", played.containsAll(group))
            assertEquals(PetAnimation.STANDING, s.animation)
            assertFalse(s.actionInProgress)
        }
    }

    @Test fun `a touch during the opening group interrupts it at once`() {
        val c = controller()
        val entered = c.enterHome(daytime)
        c.homeSceneReady(entered.sessionToken, daytime.copy(epochMillis = 1_100L), voiceEnabled = false)
        var s = c.interact(PetAnimation.HAPPY, daytime.copy(epochMillis = 1_200L), "Vui quá")
        assertEquals(PetAnimation.HAPPY, s.animation)
        assertEquals("Vui quá", s.speech?.text)
        val spoken = mutableListOf<String>()
        var guard = 0
        while (s.actionInProgress && guard++ < 10) {
            s.speech?.let { spoken += it.text; s = c.speechFinished(it.token, daytime.copy(epochMillis = 4_000L)) }
            if (s.actionInProgress) s = c.bodyActionFinished(s.version, daytime.copy(epochMillis = 4_000L))
            s.speech?.let { spoken += it.text }
        }
        assertTrue("câu khi chạm phải được nói: $spoken", "Vui quá" in spoken)
        assertEquals(PetAnimation.STANDING, s.animation)
        assertFalse(s.actionInProgress)
    }

    /** Mở phòng chạy cả bộ động tác (PetActionGroups); chạy hết bộ để về đứng và đặt hạn 5 phút. */
    private fun finishOpening(c: HomePetBehaviorController, start: HomePetBehaviorState, now: HomePetNow): HomePetBehaviorState {
        var s = start
        var guard = 0
        while (s.actionInProgress && guard++ < 10) {
            s.speech?.let { s = c.speechFinished(it.token, now) }
            if (s.actionInProgress) s = c.bodyActionFinished(s.version, now)
        }
        return s
    }

    private fun controller() = HomePetBehaviorController(
        petName = { "Kitty béo" },
        // Scheduling tests intentionally start with a known transient greeting.
        // Random order itself is exercised by HomePetRoutinePolicyTest.
        initialRoutineState = HomePetRoutineState(0L, HomePetRoutineId.entries.toList(), 0),
        random = Random(4),
    )

    private companion object {
        val APPROVED_ROUTINE_ANIMATIONS = setOf(
            PetAnimation.PLAYFUL,
            PetAnimation.THINKING,
            PetAnimation.ANGRY,
            PetAnimation.EATING,
            PetAnimation.SITTING, PetAnimation.LYING, PetAnimation.HAPPY,
            PetAnimation.CLAPPING, PetAnimation.APOLOGIZING, PetAnimation.THANKING,
        )
    }
}
