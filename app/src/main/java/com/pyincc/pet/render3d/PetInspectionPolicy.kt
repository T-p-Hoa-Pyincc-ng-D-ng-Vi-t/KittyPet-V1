package com.pyincc.pet.render3d

/** Pure angle math for direct two-axis inspection of the HomePet model. */
internal object PetInspectionPolicy {
    const val MAX_PITCH = 25f
    const val MIN_SCALE = .85f
    const val MAX_SCALE = 1.5f

    fun addDrag(yawDegrees: Float, dragPx: Float, viewportWidthPx: Float): Float {
        if (viewportWidthPx <= 0f || !viewportWidthPx.isFinite() || !dragPx.isFinite()) return normalize(yawDegrees)
        val dragDegrees = dragPx / viewportWidthPx * 360f
        return normalize(yawDegrees + dragDegrees)
    }

    fun addPitch(pitchDegrees: Float, dragPx: Float, viewportHeightPx: Float): Float {
        val current = if (pitchDegrees.isFinite()) pitchDegrees.coerceIn(-MAX_PITCH, MAX_PITCH) else 0f
        if (viewportHeightPx <= 0f || !viewportHeightPx.isFinite() || !dragPx.isFinite()) return current
        return (current + dragPx / viewportHeightPx * 180f).coerceIn(-MAX_PITCH, MAX_PITCH)
    }

    fun resolveYaw(
        motionYawDegrees: Float,
        inspectionYawDegrees: Float,
        inspectionActive: Boolean,
    ): Float = normalize(if (inspectionActive) inspectionYawDegrees else motionYawDegrees)

    fun addScale(current: Float, factor: Float): Float {
        val safeCurrent = if (current.isFinite() && current > 0f) current else 1f
        if (!factor.isFinite() || factor <= 0f) return safeCurrent.coerceIn(MIN_SCALE, MAX_SCALE)
        return (safeCurrent * factor).coerceIn(MIN_SCALE, MAX_SCALE)
    }

    fun canStart(allowInspection: Boolean, petHit: Boolean, presented: Boolean): Boolean =
        allowInspection && petHit && presented

    fun shouldTap(petHit: Boolean, manipulated: Boolean, presented: Boolean): Boolean =
        petHit && !manipulated && presented

    private fun normalize(degrees: Float): Float {
        if (!degrees.isFinite()) return 0f
        return ((degrees + 180f) % 360f + 360f) % 360f - 180f
    }
}

/** A touch ending releases capture, never the orientation selected by the user. */
internal class PetInspectionState {
    var active = false
        private set
    var orientationHeld = false
        private set
    var yaw = 0f
        private set
    var pitch = 0f
        private set

    val blocksRoaming: Boolean get() = active || orientationHeld

    fun beginGesture() { active = true }

    fun drag(currentYaw: Float, dx: Float, dy: Float, width: Float, height: Float) {
        if (!orientationHeld) yaw = PetInspectionPolicy.addDrag(currentYaw, 0f, width)
        active = true
        orientationHeld = true
        yaw = PetInspectionPolicy.addDrag(yaw, dx, width)
        pitch = PetInspectionPolicy.addPitch(pitch, dy, height)
    }

    fun endGesture() { active = false }

    /** An explicit Pet tap returns control to its normal behavior. */
    fun resumeBehavior() {
        active = false
        orientationHeld = false
        yaw = 0f
        pitch = 0f
    }

    fun displayedYaw(behaviorYaw: Float): Float = PetInspectionPolicy.resolveYaw(
        behaviorYaw, yaw, inspectionActive = orientationHeld,
    )
}
