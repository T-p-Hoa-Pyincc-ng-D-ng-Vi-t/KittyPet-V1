package com.pyincc.pet.security
import org.junit.Assert.*
import org.junit.Test
class DataBoundaryTest {
    @Test fun isolatedDomainsCannotCross() {
        val b=DataBoundary()
        assertFalse(b.canCross(DataDomain.AI_USAGE,DataDomain.PET_LIFE))
        assertFalse(b.canCross(DataDomain.PARTNER_METADATA,DataDomain.PET_LIFE))
        assertTrue(b.canCross(DataDomain.AI_USAGE,DataDomain.AI_USAGE))
    }
}
