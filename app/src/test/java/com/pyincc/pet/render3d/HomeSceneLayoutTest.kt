package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSceneLayoutTest {
    @Test fun floorOriginProjectsToTheAuthoredRugAnchor() {
        val u = -HomeSceneLayout.left / (HomeSceneLayout.right - HomeSceneLayout.left)
        val v = HomeSceneLayout.top / (HomeSceneLayout.top - HomeSceneLayout.bottom)
        assertEquals(.50, u, .0001)
        assertEquals(.88, v, .0001)
    }

    @Test fun portraitFrustumMatchesAuthoredImageAspect() {
        assertEquals(HomeSceneLayout.ROOM_ASPECT.toDouble(),
            (HomeSceneLayout.right - HomeSceneLayout.left) /
                (HomeSceneLayout.top - HomeSceneLayout.bottom), .0001)
        assertEquals(0f, HomeSceneLayout.CAMERA_FACING_YAW, .0001f)
    }

    @Test fun inspectionAndWalkingRemainInsideRoomMargins() {
        val maxRadius = HomeSceneLayout.PET_SIZE_UNITS * PetInspectionPolicy.MAX_SCALE / 2f
        for (x in listOf(HomeSceneLayout.FLOOR_MIN_X, HomeSceneLayout.FLOOR_MAX_X)) {
            assertTrue(x - maxRadius > HomeSceneLayout.left)
            assertTrue(x + maxRadius < HomeSceneLayout.right)
        }
        assertTrue(HomeSceneLayout.PET_SIZE_UNITS / HomeSceneLayout.VIEW_SPAN >= .20f)
    }
    @Test fun tiltReframesUniformlyWithoutChangingUprightSize() {
        assertEquals(HomeSceneLayout.VIEW_SPAN, HomeSceneLayout.viewSpan(0f), .001f)
        assertEquals(HomeSceneLayout.viewSpan(25f), HomeSceneLayout.viewSpan(-25f), .001f)
        assertTrue(HomeSceneLayout.viewSpan(25f) > HomeSceneLayout.viewSpan(0f))
        assertEquals(HomeSceneLayout.VIEW_SPAN, HomeSceneLayout.viewSpan(Float.NaN), .001f)
    }

    @Test fun zoomRemainsBoundedAndKeepsTheSameFloorAnchor() {
        val normal = HomeSceneLayout.viewSpan(0f, 1f)
        val enlarged = HomeSceneLayout.viewSpan(0f, 1.5f)
        assertTrue(enlarged > normal)
        // Safety zoom-out must not entirely cancel the requested model enlargement.
        assertTrue(1.5f / enlarged > 1f / normal)
        assertEquals(HomeSceneLayout.viewSpan(0f, PetInspectionPolicy.MAX_SCALE),
            HomeSceneLayout.viewSpan(0f, 100f), .001f)
    }

    @Test fun smallPetNeverForcesTheCameraToMoveCloser() {
        assertEquals(HomeSceneLayout.VIEW_SPAN, HomeSceneLayout.viewSpan(0f, .85f), .001f)
        assertEquals(HomeSceneLayout.viewSpan(25f, 1.5f), HomeSceneLayout.viewSpan(-25f, 1.5f), .001f)
    }
}
