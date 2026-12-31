package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.PetAnimation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PetAnimationPresentationTest {
    @Test fun `one shot completion never precedes adjusted GLB duration`() {
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.PLAYFUL) >= 2_435L)
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.EATING) >= 2_858L)
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.HAPPY) >= 1_914L)
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.ANGRY) >= 2_143L)
    }

    @Test
    fun stationaryPetFacesFront() {
        assertEquals(HomeSceneLayout.CAMERA_FACING_YAW, PetOrientationPolicy.yaw(moving = false, heading = 137f))
    }

    @Test
    fun walkingPetFacesMovementHeading() {
        assertEquals(137f, PetOrientationPolicy.yaw(moving = true, heading = 137f))
    }

    @Test
    fun initialYawMatchesTheActiveCamera() {
        assertEquals(HomeSceneLayout.CAMERA_FACING_YAW, PetOrientationPolicy.initialYaw(roam = true))
        assertEquals(0f, PetOrientationPolicy.initialYaw(roam = false))
    }

    @Test
    fun listeningKeepsTheApprovedStandingBodyPose() {
        val presentation = PetAnimationPresentationPolicy.forAnimation(PetAnimation.LISTENING)

        assertEquals("Idle", presentation.clip)
        assertTrue(presentation.loop)
        assertNull(presentation.durationMs)
    }

    @Test
    fun defaultBodyPoseIsStanding() {
        assertEquals("Idle", PetAnimationPresentationPolicy.defaultBody.clip)
    }

    @Test
    fun eatRepeatsFasterForFiveSecondsAndRemainsBounded() {
        val presentation = PetAnimationPresentationPolicy.forAnimation(PetAnimation.EATING)

        assertEquals("Eat", presentation.clip)
        assertTrue(presentation.loop)
        assertTrue(requireNotNull(presentation.durationMs) >= 2_858L)
        assertTrue(presentation.speed > 1f)
    }

    @Test
    fun sleepKeepsTheSlowLoop() {
        val presentation = PetAnimationPresentationPolicy.forAnimation(PetAnimation.SLEEP)

        assertEquals("Sleep", presentation.clip)
        assertTrue(presentation.loop)
        assertEquals(.65f, presentation.speed)
    }

    @Test
    fun loopedBodyActionsStillHaveABoundedControllerCompletionTime() {
        assertEquals(5_000L, PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.THINKING))
        assertEquals(2_580L, PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.STANDING))
        assertTrue(PetAnimationPresentationPolicy.completionDelayMs(PetAnimation.EATING) >= 2_858L)
    }

    @Test
    fun everySemanticAnimationMapsToARealCaseSensitiveClip() {
        val available = setOf(
            "Idle", "Hello", "Walk", "Sit", "Stand", "RaiseHand", "Laugh",
            "Eat", "SitIdle", "Sleep", "LieOnBack", "LieOnBackIdle", "GetUp", "Wake", "Think", "ThinkChin", "Clap", "Apologize", "ThankYou", "Ballet", "WalkBackForth",
            // 22/12/2026 (bản iPhone Demo), đưa vào Android 26/12/2026: clip cảm xúc mới trong model.glb.
            "Angry", "Cry", "Dance",
        )

        PetAnimation.entries.forEach { animation ->
            assertTrue(
                "${animation.name} must map to a real GLB clip",
                PetAnimationPresentationPolicy.forAnimation(animation).clip in available,
            )
        }
    }
}
