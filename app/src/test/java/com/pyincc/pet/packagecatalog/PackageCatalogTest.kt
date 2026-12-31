package com.pyincc.pet.packagecatalog
import com.pyincc.pet.core.*
import org.junit.Assert.*
import org.junit.Test
class PackageCatalogTest {
    @Test fun entitlementMustMatchOwningPackage() {
        val c = CapabilityId("pet.ai.advanced"); val p = PackageId("pet.pro")
        val catalog = PackageCatalog(listOf(CapabilityDefinition(c, p, "PET")))
        assertTrue(catalog.entitlementMatches(CapabilityEntitlement(c, p, true, AiCapabilityState.FULL_CAPABILITY)))
        assertFalse(catalog.entitlementMatches(CapabilityEntitlement(c, PackageId("other"), true, AiCapabilityState.FULL_CAPABILITY)))
    }
}
