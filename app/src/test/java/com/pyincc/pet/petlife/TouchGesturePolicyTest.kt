package com.pyincc.pet.petlife

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchGesturePolicyTest {
    @Test fun tapsNeverRepeatTheSameGestureBackToBack() {
        val policy = TouchGesturePolicy(Random(7))
        var last = policy.next()
        repeat(60) {
            val next = policy.next()
            assertNotEquals(last, next)
            last = next
        }
    }

    @Test fun tapsUseEveryHappyGesture() {
        val policy = TouchGesturePolicy(Random(11))
        val seen = (1..60).map { policy.next() }.toSet()
        assertEquals(TouchGesturePolicy.GESTURES.toSet(), seen)
    }

    @Test fun tapGesturesAreHappyActionsOnly() {
        assertTrue(PetAnimation.SLEEP !in TouchGesturePolicy.GESTURES)
        assertTrue(PetAnimation.ANGRY !in TouchGesturePolicy.GESTURES)
    }
}
