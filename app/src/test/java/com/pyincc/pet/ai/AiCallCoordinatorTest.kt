package com.pyincc.pet.ai

import com.pyincc.pet.core.*
import org.junit.Assert.*
import org.junit.Test

class AiCallCoordinatorTest {
    @Test fun localFreeWinsWhenSufficient() {
        val e = CapabilityEntitlement(CapabilityId("chat"), PackageId("p1"), true, AiCapabilityState.FULL_CAPABILITY)
        val d = AiCallCoordinator().evaluate(e, localFreeSufficient = true)
        assertEquals(AiRoute.LOCAL_FREE, d.route)
        assertTrue(d.allowed)
    }

    @Test fun paidCapabilityRoutesThroughPyinccGateway() {
        val e = CapabilityEntitlement(CapabilityId("chat"), PackageId("p1"), true, AiCapabilityState.FULL_CAPABILITY)
        val d = AiCallCoordinator().evaluate(e, localFreeSufficient = false)
        assertEquals(AiRoute.PYINCC_GATEWAY, d.route)
        assertTrue(d.allowed)
    }

    @Test fun quotaExhaustedIsBlocked() {
        val e = CapabilityEntitlement(CapabilityId("chat"), PackageId("p1"), true, AiCapabilityState.QUOTA_EXHAUSTED)
        val d = AiCallCoordinator().evaluate(e, localFreeSufficient = false)
        assertEquals(AiRoute.BLOCKED, d.route)
        assertFalse(d.allowed)
    }
}
