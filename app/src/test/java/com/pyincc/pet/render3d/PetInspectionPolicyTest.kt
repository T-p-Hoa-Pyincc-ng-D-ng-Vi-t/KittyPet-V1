package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetInspectionPolicyTest {
    @Test
    fun oneViewportDragRotatesExactlyOneTurn() {
        assertEquals(
            45f,
            PetInspectionPolicy.addDrag(yawDegrees = 45f, dragPx = 360f, viewportWidthPx = 360f),
            0.001f,
        )
    }

    @Test
    fun rotationWrapsAcrossBothAngleBoundaries() {
        assertEquals(
            -170f,
            PetInspectionPolicy.addDrag(yawDegrees = 170f, dragPx = 20f, viewportWidthPx = 360f),
            0.001f,
        )
        assertEquals(
            170f,
            PetInspectionPolicy.addDrag(yawDegrees = -170f, dragPx = -20f, viewportWidthPx = 360f),
            0.001f,
        )
    }

    @Test
    fun dragSensitivityTracksViewportWidth() {
        val phone = PetInspectionPolicy.addDrag(0f, dragPx = 90f, viewportWidthPx = 360f)
        val tablet = PetInspectionPolicy.addDrag(0f, dragPx = 180f, viewportWidthPx = 720f)

        assertEquals(phone, tablet, 0.001f)
        assertEquals(90f, phone, 0.001f)
    }

    @Test
    fun invalidViewportDoesNotCreateInvalidRotation() {
        assertEquals(30f, PetInspectionPolicy.addDrag(30f, 50f, 0f), 0.001f)
    }

    @Test
    fun activeInspectionYawWinsOverRandomWalkHeading() {
        assertEquals(
            -135f,
            PetInspectionPolicy.resolveYaw(
                motionYawDegrees = 45f,
                inspectionYawDegrees = -135f,
                inspectionActive = true,
            ),
            0.001f,
        )
        assertEquals(
            45f,
            PetInspectionPolicy.resolveYaw(
                motionYawDegrees = 45f,
                inspectionYawDegrees = -135f,
                inspectionActive = false,
            ),
            0.001f,
        )
    }

    @Test
    fun pinchScaleIsClampedToTheApprovedInspectionRange() {
        assertEquals(.85f, PetInspectionPolicy.addScale(1f, .1f), .001f)
        assertEquals(1.5f, PetInspectionPolicy.addScale(1f, 9f), .001f)
        assertEquals(1.1f, PetInspectionPolicy.addScale(1f, 1.1f), .001f)
    }

    @Test
    fun invalidPinchFactorsKeepTheCurrentScale() {
        assertEquals(1f, PetInspectionPolicy.addScale(1f, 0f), .001f)
        assertEquals(1f, PetInspectionPolicy.addScale(1f, Float.NaN), .001f)
    }

    @Test
    fun inspectionStartsOnlyFromAVisiblePetHit() {
        assertTrue(PetInspectionPolicy.canStart(allowInspection = true, petHit = true, presented = true))
        assertFalse(PetInspectionPolicy.canStart(allowInspection = true, petHit = false, presented = true))
        assertFalse(PetInspectionPolicy.canStart(allowInspection = false, petHit = true, presented = true))
        assertFalse(PetInspectionPolicy.canStart(allowInspection = true, petHit = true, presented = false))
    }

    @Test
    fun dragOrPinchSuppressesTheTapReaction() {
        assertTrue(PetInspectionPolicy.shouldTap(petHit = true, manipulated = false, presented = true))
        assertFalse(PetInspectionPolicy.shouldTap(petHit = true, manipulated = true, presented = true))
    }
    @Test fun verticalDragUsesViewportHeightAndLimitsTilt() {
        assertEquals(18f, PetInspectionPolicy.addPitch(0f, 40f, 400f), .001f)
        assertEquals(18f, PetInspectionPolicy.addPitch(0f, 80f, 800f), .001f)
        assertEquals(25f, PetInspectionPolicy.addPitch(0f, 400f, 400f), .001f)
        assertEquals(-25f, PetInspectionPolicy.addPitch(0f, -400f, 400f), .001f)
    }

    @Test fun invalidDragKeepsTheSelectedAngles() {
        assertEquals(12f, PetInspectionPolicy.addPitch(12f, Float.NaN, 400f), .001f)
        assertEquals(12f, PetInspectionPolicy.addPitch(12f, 50f, 0f), .001f)
        assertEquals(30f, PetInspectionPolicy.addDrag(30f, Float.POSITIVE_INFINITY, 400f), .001f)
    }

    @Test fun releaseOrCancelDoesNotRestoreBehaviorAngles() {
        val inspection = PetInspectionState()
        inspection.drag(45f, 90f, 40f, 360f, 400f)
        inspection.endGesture()
        assertFalse(inspection.active)
        assertTrue(inspection.orientationHeld)
        assertTrue(inspection.blocksRoaming)
        assertEquals(135f, inspection.displayedYaw(-90f), .001f)
        assertEquals(18f, inspection.pitch, .001f)
        // A subsequent touch continues the retained angles, independent of behavior.
        inspection.drag(-90f, 10f, -20f, 360f, 400f)
        inspection.endGesture()
        assertEquals(145f, inspection.displayedYaw(0f), .001f)
        assertEquals(9f, inspection.pitch, .001f)
    }

    @Test fun pinchReleaseKeepsAnExistingOrientation() {
        val inspection = PetInspectionState()
        inspection.drag(0f, 45f, 20f, 360f, 400f)
        inspection.endGesture()
        inspection.beginGesture()
        inspection.endGesture()
        assertEquals(45f, inspection.displayedYaw(170f), .001f)
        assertEquals(9f, inspection.pitch, .001f)
    }

    @Test fun explicitTapReturnsOrientationControlToBehavior() {
        val inspection = PetInspectionState()
        inspection.drag(0f, 45f, 20f, 360f, 400f)
        inspection.endGesture()
        inspection.resumeBehavior()
        assertFalse(inspection.orientationHeld)
        assertFalse(inspection.blocksRoaming)
        assertEquals(-90f, inspection.displayedYaw(-90f), .001f)
        assertEquals(0f, inspection.pitch, .001f)
    }

}
