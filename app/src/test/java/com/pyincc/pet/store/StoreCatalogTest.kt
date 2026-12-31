package com.pyincc.pet.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoreCatalogTest {
    @Test
    fun aiPetIsTheStoreProductAndProviderIsNotExposed() {
        val pet = StoreProduct("fox-pro", "FOX", StoreProductType.AI_PET, 299_000, "pkg-fox")
        assertEquals(StoreProductType.AI_PET, pet.type)
        assertEquals("pkg-fox", pet.packageId)
    }

    @Test
    fun eggAndAccessoryRemainPresentationProducts() {
        assertEquals(StoreProductType.EGG, StoreProduct("egg", "Egg", StoreProductType.EGG, 100).type)
        assertEquals(StoreProductType.ACCESSORY, StoreProduct("hat", "Hat", StoreProductType.ACCESSORY, 20).type)
        assertNull(StoreProduct("hat", "Hat", StoreProductType.ACCESSORY, 20).packageId)
    }
}
