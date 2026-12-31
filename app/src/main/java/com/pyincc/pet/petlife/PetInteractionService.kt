package com.pyincc.pet.petlife

import com.pyincc.pet.core.PetMode

/** Canonical local action path: validate/mutate Pet Life first, then resolve the visual reaction. */
class PetInteractionService(
    private val life: PetLifeController,
    private val engine: PetInteractionEngine = PetInteractionEngine(),
) {
    fun reactToStory(tone: PetStoryTone): PetStoryReaction? {
        if (life.snapshot().mode == PetMode.OFF) return null
        return engine.reactToStory(tone)
    }

    fun interact(action: PetAction, nowMs: Long = System.currentTimeMillis()): PetInteractionOutcome? {
        val before = life.snapshot()
        if (before.mode == PetMode.OFF && action != PetAction.WAKE) return null

        val state = life.applyInteraction(action, nowMs)
        val result = engine.interact(PetInteractionTarget.PET, action)
        return PetInteractionOutcome(result, state)
    }
}

data class PetInteractionOutcome(
    val interaction: PetInteractionResult,
    val state: PetDailyState,
)
