package com.pyincc.pet.packagecatalog

import com.pyincc.pet.core.CapabilityEntitlement
import com.pyincc.pet.core.CapabilityId
import com.pyincc.pet.core.PackageId

data class CapabilityDefinition(val id: CapabilityId, val packageId: PackageId, val productSurface: String)

class PackageCatalog(private val definitions: List<CapabilityDefinition>) {
    fun definition(capability: CapabilityId): CapabilityDefinition? = definitions.firstOrNull { it.id == capability }
    fun entitlementMatches(entitlement: CapabilityEntitlement): Boolean =
        definition(entitlement.capability)?.packageId == entitlement.packageId
}
