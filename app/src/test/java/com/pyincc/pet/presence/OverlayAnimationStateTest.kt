package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayAnimationStateTest {
    @Test
    fun everyRandomSelectionStartsANewRendererRequest() {
        val initial = OverlayAnimationState(PetAnimation.IDLE, version = 4)

        val next = initial.next(PetAnimation.EATING)

        assertEquals(PetAnimation.EATING, next.animation)
        assertEquals(5, next.version)
    }

    @Test
    fun repeatedSemanticAnimationStillGetsANewRequestVersion() {
        val initial = OverlayAnimationState(PetAnimation.HAPPY, version = 9)

        assertEquals(10, initial.next(PetAnimation.HAPPY).version)
    }
}
