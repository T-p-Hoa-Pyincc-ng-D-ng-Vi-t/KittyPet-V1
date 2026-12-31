package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Test

class PetPresentationClockTest {
    @Test fun loadingAndBackgroundTimeDoNotAdvancePlayback() {
        val clock = PetPresentationClock()
        assertEquals(0L, clock.tick(10_000_000_000L))
        clock.resume(10_000_000_000L)
        assertEquals(50_000_000L, clock.tick(10_050_000_000L))
        clock.pause()
        assertEquals(50_000_000L, clock.tick(70_000_000_000L))
        clock.resume(70_000_000_000L)
        assertEquals(100_000_000L, clock.tick(70_050_000_000L))
    }
    @Test fun repeatedResumeDoesNotDiscardAnActiveInterval() {
        val clock = PetPresentationClock()
        clock.resume(1_000_000_000L)
        clock.resume(1_010_000_000L)
        assertEquals(50_000_000L, clock.tick(1_050_000_000L))
    }
}
