package com.pyincc.pet.ai

import com.pyincc.pet.core.CapabilityEntitlement
import com.pyincc.pet.petlife.PetAction

/**
 * Small local-first router. Device/Pet actions never depend on Provider credit.
 * Cloud routing is delegated to [AiCallCoordinator].
 */
enum class PetCapability {
    VOICE_INPUT,
    TEXT_INPUT,
    TEXT_TO_SPEECH,
    LOCAL_INTENT,
    LOCAL_KNOWLEDGE,
    PET_ACTION,
    PET_ANIMATION,
    CLOUD_AI,
}

enum class PetCapabilityRoute { LOCAL, PYINCC_GATEWAY, UNAVAILABLE }

data class PetCapabilityDecision(
    val route: PetCapabilityRoute,
    val action: PetAction? = null,
)

class PetCapabilityRouter {
    fun routeAction(action: PetAction): PetCapabilityDecision =
        PetCapabilityDecision(PetCapabilityRoute.LOCAL, action)

    fun routeAi(
        entitlement: CapabilityEntitlement?,
        localFreeSufficient: Boolean,
    ): PetCapabilityDecision {
        val decision = AiCallCoordinator().evaluate(entitlement, localFreeSufficient)
        return when (decision.route) {
            AiRoute.LOCAL_FREE -> PetCapabilityDecision(PetCapabilityRoute.LOCAL)
            AiRoute.PYINCC_GATEWAY -> PetCapabilityDecision(PetCapabilityRoute.PYINCC_GATEWAY)
            AiRoute.BLOCKED -> PetCapabilityDecision(PetCapabilityRoute.UNAVAILABLE)
        }
    }
}
