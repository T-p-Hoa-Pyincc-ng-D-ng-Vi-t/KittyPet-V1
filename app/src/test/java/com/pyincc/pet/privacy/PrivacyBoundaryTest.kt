package com.pyincc.pet.privacy

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class PrivacyBoundaryTest {
    private val boundary = PrivacyBoundary()
    @Test fun forbiddenSourcesStayBlockedByDefault() {
        assertTrue(boundary.isForbiddenByDefault("MESSENGER"))
        assertTrue(boundary.isForbiddenByDefault("location_history"))
        assertFalse(boundary.isForbiddenByDefault("PET_HOME"))
    }
}
