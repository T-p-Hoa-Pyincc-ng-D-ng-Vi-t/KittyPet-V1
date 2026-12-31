package com.pyincc.pet.petlife

import java.time.LocalTime
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeIdleActionsTest {
    @Test fun `idle actions never repeat the last two and never sleep or apologize`() {
        val actions = HomeIdleActions(Random(7))
        val seen = mutableListOf<PetAnimation>()
        repeat(60) { seen += actions.next() }
        seen.windowed(3).forEach { (a, b, c) -> assertTrue(c != a && c != b) }
        assertFalse(PetAnimation.SLEEP in seen)
        assertFalse(PetAnimation.APOLOGIZING in seen)
        assertTrue(seen.toSet().size >= 8)
    }

    @Test fun `delay stays between 18 and 35 seconds`() {
        val actions = HomeIdleActions(Random(3))
        repeat(50) { assertTrue(actions.delayMs() in 18_000L until 35_000L) }
    }

    @Test fun `idle action plays silently and keeps the original sleep deadline`() {
        val now = HomePetNow(1_000L, LocalTime.of(10, 0))
        val controller = HomePetBehaviorController({ "Kitty béo" }, null, Random(1))
        controller.enterHome(now)
        val eating = controller.interact(PetAnimation.EATING, now)
        val standing = controller.bodyActionFinished(eating.version, now.copy(epochMillis = 4_000L))
        val deadline = requireNotNull(standing.deadlineAtMs)

        val clap = controller.idleAction(PetAnimation.CLAPPING, now.copy(epochMillis = 30_000L))
        assertEquals(PetAnimation.CLAPPING, clap.animation)
        assertTrue(clap.actionInProgress)
        assertEquals(null, clap.speech)
        val back = controller.bodyActionFinished(clap.version, now.copy(epochMillis = 33_000L))
        assertEquals(PetAnimation.STANDING, back.animation)
        assertEquals(deadline, back.deadlineAtMs)

        val sit = controller.idleAction(PetAnimation.SITTING, now.copy(epochMillis = 60_000L))
        assertEquals(PetAnimation.SITTING, sit.animation)
        assertFalse(sit.actionInProgress)
        assertEquals(deadline, sit.deadlineAtMs)
        assertNotEquals(back.transitionToken, sit.transitionToken)
    }

    @Test fun `idle action is ignored while another action runs or after the deadline`() {
        val now = HomePetNow(1_000L, LocalTime.of(10, 0))
        val controller = HomePetBehaviorController({ "Kitty béo" }, null, Random(1))
        controller.enterHome(now)
        val eating = controller.interact(PetAnimation.EATING, now)
        assertEquals(eating, controller.idleAction(PetAnimation.CLAPPING, now.copy(epochMillis = 2_000L)))
        val standing = controller.bodyActionFinished(eating.version, now.copy(epochMillis = 4_000L))
        val late = now.copy(epochMillis = requireNotNull(standing.deadlineAtMs) + 1)
        assertEquals(standing, controller.idleAction(PetAnimation.CLAPPING, late))
    }
}
