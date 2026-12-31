package com.pyincc.pet.petlife

import java.util.Random
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PetIdleAnimationPolicyTest {
    @Test fun `sleep window starts at 23 00 and ends at 06 00`() {
        assertTrue(PetIdleAnimationPolicy.isSleepWindow(LocalTime.of(23, 0)))
        assertTrue(PetIdleAnimationPolicy.isSleepWindow(LocalTime.of(23, 59)))
        assertTrue(PetIdleAnimationPolicy.isSleepWindow(LocalTime.of(5, 59)))
        assertTrue(!PetIdleAnimationPolicy.isSleepWindow(LocalTime.of(22, 59)))
        assertTrue(!PetIdleAnimationPolicy.isSleepWindow(LocalTime.of(6, 0)))

        assertEquals(PetAnimation.SLEEP, PetIdleAnimationPolicy.choose(LocalTime.of(23, 0), Random(1)))
        assertEquals(PetAnimation.SLEEP, PetIdleAnimationPolicy.choose(LocalTime.of(5, 59), Random(1)))
    }

    @Test fun `daytime idle chooses only supplied default activity clips`() {
        val allowed = setOf(
            PetAnimation.IDLE,
            PetAnimation.STANDING,
            PetAnimation.SITTING,
            PetAnimation.EATING,
            PetAnimation.THINKING,
        )
        repeat(40) {
            assertTrue(PetIdleAnimationPolicy.choose(LocalTime.NOON, Random(it.toLong())) in allowed)
        }
    }
}
