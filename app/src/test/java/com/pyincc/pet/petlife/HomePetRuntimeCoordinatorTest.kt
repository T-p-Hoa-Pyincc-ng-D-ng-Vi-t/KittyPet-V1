package com.pyincc.pet.petlife

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePetRuntimeCoordinatorTest {
    @Test fun `runtime advances only for a mounted foreground Home with Pet at Home`() {
        assertTrue(HomePetRuntimeGate.isActive(true, true, true, true))
        assertFalse(HomePetRuntimeGate.isActive(false, true, true, true))
        assertFalse(HomePetRuntimeGate.isActive(true, false, true, true))
        assertFalse(HomePetRuntimeGate.isActive(true, true, false, true))
        assertFalse(HomePetRuntimeGate.isActive(true, true, true, false))
    }
}
