package com.pyincc.pet.petlife

import com.pyincc.pet.core.PetId
import com.pyincc.pet.core.PetMode
import com.pyincc.pet.petlife.PetAiEvent
import com.pyincc.pet.petlife.PetAnimation
import com.pyincc.pet.petlife.PetExpression
import com.pyincc.pet.petlife.PetStoryTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PetInteractionServiceTest {
    private fun service(mode: PetMode = PetMode.HOME): Pair<PetLifeController, PetInteractionService> {
        val life = PetLifeController(PetDailyState(PetId("test-pet"), mode = mode))
        return life to PetInteractionService(life)
    }

    @Test
    fun tapPet_updatesRelationshipAndHappyReaction() {
        val (life, service) = service()
        val result = service.interact(PetAction.PET, nowMs = 10L)

        assertEquals(PetAnimation.HAPPY, result?.interaction?.animation)
        assertEquals(PetExpression.HAPPY, result?.interaction?.expression)
        assertEquals(PetAiEvent.PETTED, result?.interaction?.aiEvent)
        assertEquals(1, life.snapshot().relationship)
        assertEquals(10L, life.snapshot().lastInteractionAtMs)
    }

    @Test
    fun longPressTickle_updatesLifeAndUsesDelightedLocalReaction() {
        val (life, service) = service()
        val result = service.interact(PetAction.TICKLE, nowMs = 20L)

        assertEquals(PetAnimation.PLAYFUL, result?.interaction?.animation)
        assertEquals(PetExpression.DELIGHTED, result?.interaction?.expression)
        assertEquals(PetAiEvent.TEASED, result?.interaction?.aiEvent)
        assertEquals(99, life.snapshot().energy)
        assertEquals(1, life.snapshot().relationship)
    }

    @Test
    fun feed_play_wake_and_rest_useCanonicalActionPath() {
        val (life, service) = service()

        assertEquals(PetAiEvent.FED, service.interact(PetAction.FEED, 30L)?.interaction?.aiEvent)
        assertEquals(PetAnimation.EATING, service.interact(PetAction.FEED, 35L)?.interaction?.animation)
        assertEquals(PetAiEvent.PLAYED, service.interact(PetAction.PLAY, 40L)?.interaction?.aiEvent)
        assertEquals(PetAiEvent.WOKEN, service.interact(PetAction.WAKE, 50L)?.interaction?.aiEvent)
        assertEquals(PetAiEvent.PUT_TO_REST, service.interact(PetAction.REST, 60L)?.interaction?.aiEvent)
        assertEquals(PetAnimation.SLEEP, service.interact(PetAction.REST, 70L)?.interaction?.animation)
        assertTrue(life.snapshot().lastInteractionAtMs == 70L)
    }

    @Test
    fun storyTone_mapsToLocalReactionWithoutAI() {
        val (_, service) = service()

        val sad = service.reactToStory(PetStoryTone.SAD)
        val angry = service.reactToStory(PetStoryTone.ANGRY)

        assertEquals(PetExpression.SAD, sad?.expression)
        assertEquals(PetAnimation.LISTENING, sad?.animation)
        assertEquals(PetExpression.ANGRY, angry?.expression)
        assertEquals(PetAnimation.LISTENING, angry?.animation)
    }

    @Test
    fun offlinePetAcceptsExplicitWakeThroughCanonicalService() {
        val (life, service) = service(PetMode.OFF)
        val result = service.interact(PetAction.WAKE, 200L)
        assertEquals(PetMode.HOME, result?.state?.mode)
        assertEquals(PetMode.HOME, life.snapshot().mode)
    }

    @Test
    fun offState_rejectsActionAndStoryReaction() {
        val (_, service) = service(PetMode.OFF)

        assertNull(service.interact(PetAction.PET, 100L))
        assertNull(service.interact(PetAction.TICKLE, 100L))
        assertNull(service.reactToStory(PetStoryTone.SAD))
    }
}
