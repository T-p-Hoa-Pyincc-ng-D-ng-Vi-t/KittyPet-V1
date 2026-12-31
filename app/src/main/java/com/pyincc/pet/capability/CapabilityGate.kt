package com.pyincc.pet.capability

import com.pyincc.pet.core.AiCapabilityState
import com.pyincc.pet.core.CapabilityEntitlement

sealed interface CapabilityDecision {
    data object Allowed : CapabilityDecision
    data class Blocked(val state: AiCapabilityState) : CapabilityDecision
}

class CapabilityGate {
    fun evaluate(entitlement: CapabilityEntitlement?): CapabilityDecision {
        if (entitlement == null || !entitlement.enabled) return CapabilityDecision.Blocked(AiCapabilityState.EXPIRED)
        return when (entitlement.state) {
            AiCapabilityState.FULL_CAPABILITY,
            AiCapabilityState.LIMITED_CAPABILITY,
            AiCapabilityState.QUOTA_WARNING -> CapabilityDecision.Allowed
            AiCapabilityState.QUOTA_EXHAUSTED -> if (entitlement.paidCreditFallbackEnabled) CapabilityDecision.Allowed else CapabilityDecision.Blocked(entitlement.state)
            AiCapabilityState.EXPIRED,
            AiCapabilityState.OFFLINE -> CapabilityDecision.Blocked(entitlement.state)
        }
    }
}
