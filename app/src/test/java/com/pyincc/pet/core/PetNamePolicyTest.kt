package com.pyincc.pet.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PetNamePolicyTest {
    @Test fun blankNameFallsBackToDefaultForPetButFieldKeepsWhatUserTyped() {
        assertEquals("", PetNamePolicy.input(""))
        assertEquals(PetNamePolicy.DEFAULT_NAME, PetNamePolicy.effective(""))
        assertEquals(PetNamePolicy.DEFAULT_NAME, PetNamePolicy.effective("   "))
    }

    @Test fun nameIsTrimmedCollapsedAndCapped() {
        assertEquals("Miu Miu", PetNamePolicy.effective("  Miu   Miu "))
        assertEquals(PetNamePolicy.MAX_CHARS, PetNamePolicy.input("a".repeat(100)).length)
        assertEquals("Miu Miu", PetNamePolicy.effective("Miu\nMiu"))
    }
}
