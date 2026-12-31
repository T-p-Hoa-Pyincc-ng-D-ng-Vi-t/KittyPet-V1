package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.PetAction
import com.pyincc.pet.petlife.*
import org.junit.Assert.assertEquals
import org.junit.Test

class PetInteractionEngineTest {
    private val engine = PetInteractionEngine()

    @Test
    fun petting_reactsImmediatelyWithoutNeedingAi() {
        val result = engine.interact(PetInteractionTarget.PET, PetAction.PET)
        assertEquals(PetAnimation.HAPPY, result.animation)
        assertEquals(PetExpression.HAPPY, result.expression)
        assertEquals(PetAiEvent.PETTED, result.aiEvent)
    }

    @Test
    fun teasing_usesPlayfulLocalReaction() {
        val result = engine.interact(PetInteractionTarget.PET, PetAction.TEASE)
        assertEquals(PetAnimation.PLAYFUL, result.animation)
        assertEquals(PetExpression.PLAYFUL, result.expression)
    }

    @Test
    fun everyCanonicalActionResolvesToALocalReaction() {
        PetAction.entries.forEach { action ->
            val result = engine.interact(PetInteractionTarget.PET, action)
            assertEquals(action, result.action)
            org.junit.Assert.assertNotNull(result.animation)
            org.junit.Assert.assertNotNull(result.expression)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun roomItselfIsNotAResolvedPetActionTarget() {
        engine.interact(PetInteractionTarget.ROOM, PetAction.PET)
    }
}
