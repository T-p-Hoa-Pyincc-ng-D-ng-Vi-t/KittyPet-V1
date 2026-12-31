package com.pyincc.pet.entitlement

import com.pyincc.pet.core.*
import org.junit.Assert.*
import org.junit.Test

class EntitlementStoreTest {
    @Test fun replacementIsAtomicAtDomainLevel() {
        val store = InMemoryEntitlementStore(listOf(CapabilityEntitlement(CapabilityId("chat"), PackageId("p1"), true, AiCapabilityState.FULL_CAPABILITY)))
        store.replace(listOf(CapabilityEntitlement(CapabilityId("coding"), PackageId("p2"), true, AiCapabilityState.FULL_CAPABILITY)))
        assertNull(store.get(CapabilityId("chat")))
        assertNotNull(store.get(CapabilityId("coding")))
    }
}
