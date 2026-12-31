package com.pyincc.pet.ui

import com.pyincc.pet.presence.PetPresence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeResponsivePolicyTest {
    @Test fun compactPhoneRetainsTheExistingControlDimensions() {
        val metrics = HomeResponsivePolicy.measure(320, 480)
        assertEquals(10, metrics.horizontalPaddingDp)
        assertEquals(8, metrics.topPaddingDp)
        assertEquals(50, metrics.micSizeDp)
        assertEquals(12, metrics.floatingBottomDp)
    }

    @Test fun regularPhoneRetainsTheExistingControlDimensions() {
        val metrics = HomeResponsivePolicy.measure(412, 820)
        assertEquals(12, metrics.horizontalPaddingDp)
        assertEquals(10, metrics.topPaddingDp)
        assertEquals(56, metrics.micSizeDp)
        assertEquals(18, metrics.floatingBottomDp)
    }

    @Test fun shortLandscapeWindowUsesCompactControls() {
        assertEquals(50, HomeResponsivePolicy.measure(820, 393).micSizeDp)
    }

    @Test
    fun overlaySizeTracksTheShortEdgeAndIsClamped() {
        assertEquals(240, PetOverlaySizing.sizePx(shortEdgePx = 320, density = 1f))
        assertEquals(540, PetOverlaySizing.sizePx(shortEdgePx = 720, density = 2f))
        assertEquals(900, PetOverlaySizing.sizePx(shortEdgePx = 2_400, density = 3f))
    }

    @Test
    fun noInAppSurfaceRendersASecondPetWhileOverlayOwnsIt() {
        assertTrue(InAppPetVisibility.shouldRender(PetPresence.HOME))
        assertFalse(InAppPetVisibility.shouldRender(PetPresence.OUTSIDE))
    }
}
