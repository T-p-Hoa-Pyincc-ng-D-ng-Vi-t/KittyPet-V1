package com.pyincc.pet.capability

import com.pyincc.pet.core.*
import org.junit.Assert.*
import org.junit.Test

class CapabilityGateTest {
    private val gate = CapabilityGate()
    @Test fun expiredEntitlementIsNotSilentlyAllowed() {
        val result = gate.evaluate(CapabilityEntitlement(CapabilityId("coding"), PackageId("p2"), true, AiCapabilityState.EXPIRED))
        assertEquals(CapabilityDecision.Blocked(AiCapabilityState.EXPIRED), result)
    }
    @Test fun fullCapabilityIsAllowed() {
        val result = gate.evaluate(CapabilityEntitlement(CapabilityId("chat"), PackageId("p1"), true, AiCapabilityState.FULL_CAPABILITY))
        assertEquals(CapabilityDecision.Allowed, result)
    }
}
