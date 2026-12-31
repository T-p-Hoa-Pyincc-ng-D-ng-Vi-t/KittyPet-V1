package com.pyincc.pet.ai

import com.pyincc.pet.core.*
import com.pyincc.pet.petlife.PetAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PetCapabilityRouterTest {
    private val router = PetCapabilityRouter()

    @Test
    fun petActionsAlwaysRemainLocal() {
        val decision = router.routeAction(PetAction.REST)
        assertEquals(PetCapabilityRoute.LOCAL, decision.route)
        assertEquals(PetAction.REST, decision.action)
    }

    @Test
    fun localCapabilityWinsBeforeProvider() {
        val entitlement = CapabilityEntitlement(
            CapabilityId("chat"), PackageId("pkg"), true, AiCapabilityState.FULL_CAPABILITY
        )
        assertEquals(PetCapabilityRoute.LOCAL, router.routeAi(entitlement, localFreeSufficient = true).route)
    }

    @Test
    fun exhaustedProviderDoesNotKillLocalPet() {
        val entitlement = CapabilityEntitlement(
            CapabilityId("chat"), PackageId("pkg"), true, AiCapabilityState.QUOTA_EXHAUSTED
        )
        val ai = router.routeAi(entitlement, localFreeSufficient = false)
        assertEquals(PetCapabilityRoute.UNAVAILABLE, ai.route)
        assertEquals(PetCapabilityRoute.LOCAL, router.routeAction(PetAction.PET).route)
        assertNull(ai.action)
    }
}
