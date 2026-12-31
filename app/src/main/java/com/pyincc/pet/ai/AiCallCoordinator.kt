package com.pyincc.pet.ai

import com.pyincc.pet.capability.CapabilityDecision
import com.pyincc.pet.capability.CapabilityGate
import com.pyincc.pet.core.CapabilityEntitlement

/** One routing decision; provider billing semantics never live in the client. */
enum class AiRoute { LOCAL_FREE, PYINCC_GATEWAY, BLOCKED }

data class AiCallDecision(
    val allowed: Boolean,
    val route: AiRoute,
    val state: String,
)

class AiCallCoordinator(private val gate: CapabilityGate = CapabilityGate()) {
    fun evaluate(
        entitlement: CapabilityEntitlement?,
        localFreeSufficient: Boolean,
    ): AiCallDecision {
        if (localFreeSufficient) return AiCallDecision(true, AiRoute.LOCAL_FREE, "LOCAL_FREE")
        return when (val result = gate.evaluate(entitlement)) {
            CapabilityDecision.Allowed -> AiCallDecision(true, AiRoute.PYINCC_GATEWAY, entitlement?.state?.name ?: "UNKNOWN")
            is CapabilityDecision.Blocked -> AiCallDecision(false, AiRoute.BLOCKED, result.state.name)
        }
    }
}
