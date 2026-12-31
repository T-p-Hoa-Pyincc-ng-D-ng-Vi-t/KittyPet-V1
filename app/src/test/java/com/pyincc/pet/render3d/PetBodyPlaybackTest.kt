package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.PetAnimation
import org.junit.Assert.*
import org.junit.Test

class PetBodyPlaybackTest {
    @Test fun sitPlaysTransitionOnceThenHoldsMatchingPose() {
        val player = PetBodyPlayback()
        assertEquals("Sit", player.select(PetAnimation.SITTING, 1, 0L).clip)
        assertEquals("Sit", player.select(PetAnimation.SITTING, 1, 1_800_000_000L).clip)
        assertEquals("SitIdle", player.select(PetAnimation.SITTING, 1, 1_880_000_000L).clip)
        assertTrue(player.isComplete(1_880_000_000L))
    }
    @Test fun lieThenStandUsesLieTransitionAndGetUp() {
        val player = PetBodyPlayback()
        assertEquals("LieOnBack", player.select(PetAnimation.LYING, 1, 0L).clip)
        assertEquals("LieOnBackIdle", player.select(PetAnimation.LYING, 1, 2_580_000_000L).clip)
        assertEquals("GetUp", player.select(PetAnimation.STANDING, 2, 3_000_000_000L).clip)
        assertEquals("Idle", player.select(PetAnimation.STANDING, 2, 5_580_000_000L).clip)
    }
    @Test fun wakeUsesTheSleepingPoseRatherThanTheLyingOnBackPose() {
        val player = PetBodyPlayback()
        player.select(PetAnimation.SLEEP, 1, 0L)
        assertEquals("Wake", player.select(PetAnimation.STANDING, 2, 1_000_000_000L).clip)
        assertFalse(player.isComplete(1_350_000_000L))
        assertTrue(player.isComplete(3_580_000_000L))
    }
    @Test fun goingToSleepLiesDownFirstThenHoldsTheSleepLoop() {
        val player = PetBodyPlayback()
        player.select(PetAnimation.IDLE, 1, 0L)
        assertEquals("SleepDown", player.select(PetAnimation.SLEEP, 2, 1_000_000_000L).clip)
        assertEquals("Sleep", player.select(PetAnimation.SLEEP, 2, 3_600_000_000L).clip)
        // Mở app đúng giờ ngủ: Pet đã nằm sẵn, không diễn lại cảnh nằm xuống.
        assertEquals("Sleep", PetBodyPlayback().select(PetAnimation.SLEEP, 1, 0L).clip)
    }
    @Test fun replayingAnActionGetsItsFullDurationAgain() {
        val player = PetBodyPlayback()
        player.select(PetAnimation.EATING, 1, 0L)
        assertTrue(player.isComplete(6_000_000_000L))
        player.select(PetAnimation.EATING, 2, 6_000_000_000L)
        assertFalse(player.isComplete(6_100_000_000L))
    }
    @Test fun finishedOneShotKeepsBreathingWhileLongSpeechFinishes() {
        val player = PetBodyPlayback()
        assertEquals("Eat", player.select(PetAnimation.EATING, 1, 0L).clip)
        assertEquals("Idle", player.select(PetAnimation.EATING, 1, 6_000_000_000L).clip)
        assertEquals("Eat", player.select(PetAnimation.EATING, 2, 6_100_000_000L).clip)
    }
    @Test fun thinkingCompletionUsesRenderedTimeEvenWhenNoIntroExists() {
        val player = PetBodyPlayback()
        player.select(PetAnimation.THINKING, 1, 10_000_000_000L)
        assertFalse(player.isComplete(14_999_000_000L))
        assertTrue(player.isComplete(15_000_000_000L))
    }
    @Test fun standingCanWalkOnlyAfterActionsAndInspectionFinish() {
        assertTrue(PetRoamPolicy.canWalk(true, false, PetAnimation.STANDING))
        assertFalse(PetRoamPolicy.canWalk(true, false, PetAnimation.STANDING, true))
        assertFalse(PetRoamPolicy.canWalk(true, true, PetAnimation.STANDING))
        assertFalse(PetRoamPolicy.canWalk(true, false, PetAnimation.SLEEP))
    }
}
