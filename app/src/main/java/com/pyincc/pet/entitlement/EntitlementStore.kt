package com.pyincc.pet.entitlement

import com.pyincc.pet.core.CapabilityEntitlement
import com.pyincc.pet.core.CapabilityId
import com.pyincc.pet.core.AiCapabilityState
import java.time.Instant

interface EntitlementStore {
    fun get(capabilityId: CapabilityId): CapabilityEntitlement?
    fun replace(entitlements: List<CapabilityEntitlement>)
}

class InMemoryEntitlementStore(initial: List<CapabilityEntitlement> = emptyList()) : EntitlementStore {
    private val values = linkedMapOf<CapabilityId, CapabilityEntitlement>()
    init { replace(initial) }
    override fun get(capabilityId: CapabilityId): CapabilityEntitlement? = values[capabilityId]
    override fun replace(entitlements: List<CapabilityEntitlement>) {
        values.clear()
        entitlements.forEach { values[it.capability] = it }
    }
    fun all(): List<CapabilityEntitlement> = values.values.toList()
}

data class EntitlementSnapshot(
    val capabilityId: CapabilityId,
    val state: AiCapabilityState,
    val checkedAt: Instant,
)
