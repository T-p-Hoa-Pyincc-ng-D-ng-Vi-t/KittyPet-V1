package com.pyincc.pet.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 01/01/2027 Version 1 bước V5. Chủ dự án 31/12: "Ram 3Gb 1 pet 1 background mặc định và 1 background khách có sẵn
 * trong Store"; "Store chỉ có một background, và phụ kiện"; 01/01 chọn "Phòng ngủ xanh bạc hà".
 */
class StoreOfferTest {
    @Test fun `3 GB store has the Tet room by default and the mint bedroom`() {
        val offer = StoreOffer.of(StoreTier.RAM_3GB)
        assertEquals(listOf("TET", "BED_MINT"), offer.rooms)
        assertEquals("TET", offer.defaultRoom)
        assertTrue(offer.offersRoom("BED_MINT"))
        assertFalse(offer.offersRoom("KITTY"))
        assertFalse(offer.offersRoom(null))
    }

    @Test fun `3 GB store has only the orange cat and accessories`() {
        val offer = StoreOffer.of(StoreTier.RAM_3GB)
        assertEquals(listOf("pet1:original"), offer.pets)
        assertFalse(offer.showPetPicker)
        assertFalse(offer.offersPet("kitty:original"))
        assertTrue(offer.accessories)
        assertFalse(offer.room3d)
    }

    @Test fun `6 GB store has two more rooms and the pink cat`() {
        // 01/01/2027: "Bản 6GB có 2 phòng bất kỳ trong Store.và có pet hồng".
        val offer = StoreOffer.of(StoreTier.RAM_6GB)
        assertEquals("TET", offer.defaultRoom)
        assertEquals(3, offer.rooms.size)
        assertEquals(listOf("pet1:original", "kitty:original"), offer.pets)
        assertEquals("pet1:original", offer.defaultPet)
        assertTrue(offer.showPetPicker)
        assertTrue(offer.accessories)
        assertTrue(offer.room3d)
        assertTrue("KITTY" in offer.rooms)
    }

    @Test fun `store pages are room, decor, accessories and the build picks its tier`() {
        assertEquals(listOf("Phòng", "Trang trí", "Phụ kiện"), StoreOffer.Page.values().map { it.title })
        assertEquals(StoreTier.RAM_6GB, StoreOffer.tierOf("RAM_6GB"))
        assertEquals(StoreTier.RAM_3GB, StoreOffer.tierOf("RAM_3GB"))
        assertEquals(StoreTier.RAM_3GB, StoreOffer.tierOf(null))
        assertEquals(StoreTier.RAM_3GB, StoreOffer.tierOf("other"))
        assertEquals(StoreOffer.of(StoreTier.RAM_6GB), StoreOffer.forBuild("RAM_6GB"))
    }
}
