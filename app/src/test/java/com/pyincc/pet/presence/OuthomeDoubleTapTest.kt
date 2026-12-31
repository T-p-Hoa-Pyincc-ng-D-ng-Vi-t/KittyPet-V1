package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation
import java.util.Random
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chủ dự án 31/12/2026: "chạm vào pet 2 lần pet sẽ tự khởi động action ngẫu nhiên" (ngoài Home). */
class OuthomeDoubleTapTest {
    @Test fun secondTapWithinTheWindowIsADoubleTap() {
        val d = OuthomeDoubleTap()
        assertFalse(d.onTap(1_000))
        assertTrue(d.onTap(1_000 + OuthomeDoubleTap.WINDOW_MS))
    }

    @Test fun slowSecondTapIsAnOrdinaryTap() {
        val d = OuthomeDoubleTap()
        assertFalse(d.onTap(1_000))
        assertFalse(d.onTap(1_000 + OuthomeDoubleTap.WINDOW_MS + 1))
    }

    @Test fun thirdTapStartsOver() {
        val d = OuthomeDoubleTap()
        assertFalse(d.onTap(1_000))
        assertTrue(d.onTap(1_200))
        assertFalse(d.onTap(1_400))
        assertTrue(d.onTap(1_600))
    }

    @Test fun randomActionIsVisibleAndNeverTheSameTwiceInARow() {
        val d = OuthomeDoubleTap(Random(5))
        var last = d.pick()
        val seen = mutableSetOf(last)
        repeat(200) {
            val next = d.pick()
            assertNotEquals(last, next)
            assertTrue(next in OuthomeDoubleTap.ACTIONS)
            assertFalse(next == PetAnimation.STANDING || next == PetAnimation.SITTING || next == PetAnimation.LYING)
            seen += next
            last = next
        }
        assertTrue("đủ nhiều động tác: $seen", seen.size >= 6)
    }
}
