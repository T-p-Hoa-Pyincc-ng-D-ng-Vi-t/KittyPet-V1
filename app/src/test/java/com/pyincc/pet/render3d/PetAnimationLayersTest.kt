package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.MouthSpeechState
import com.pyincc.pet.petlife.PetAnimation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetAnimationLayersTest {
    @Test
    fun everyBodyAnimationCanSpeakWithoutAnAllowlist() {
        PetAnimation.entries.forEach { animation ->
            val body = PetAnimationPresentationPolicy.forAnimation(animation)
            val layers = PetAnimationLayerPolicy.layers(body, speaking = true)

            assertEquals(body, layers.body)
            assertEquals(MouthSpeechState.SPEAKING, layers.mouth)
        }
    }

    @Test fun speechOwnsTheJawEvenDuringEatingOrLaughing() {
        listOf(PetAnimation.EATING, PetAnimation.HAPPY, PetAnimation.SLEEP).forEach {
            val body = PetAnimationPresentationPolicy.forAnimation(it)
            assertEquals("MouthTalk", PetAnimationLayerPolicy.jaw(
                PetAnimationLayerPolicy.layers(body, true)).clip)
        }
    }

    @Test fun endingSpeechReturnsToTheMatchingActionJaw() {
        val eating = PetAnimationPresentationPolicy.forAnimation(PetAnimation.EATING)
        val laughing = PetAnimationPresentationPolicy.forAnimation(PetAnimation.HAPPY)
        assertEquals("EatJaw", PetAnimationLayerPolicy.jaw(PetAnimationLayerPolicy.layers(eating, false)).clip)
        assertEquals("LaughJaw", PetAnimationLayerPolicy.jaw(PetAnimationLayerPolicy.layers(laughing, false)).clip)
        assertEquals("JawRest", PetAnimationLayerPolicy.jaw(
            PetAnimationLayerPolicy.layers(PetAnimationPresentationPolicy.defaultBody, false)).clip)
    }

    @Test
    fun greetingHelloNeverEnablesAutonomousWalkSubstitution() {
        assertFalse(PetRoamPolicy.canWalk(roam = true, inspectionActive = false, PetAnimation.PLAYFUL))
        assertTrue(PetRoamPolicy.canWalk(roam = true, inspectionActive = false, PetAnimation.IDLE))
    }
}
