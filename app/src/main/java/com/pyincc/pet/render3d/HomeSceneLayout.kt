package com.pyincc.pet.render3d

/** Coordinates in the portrait authored room image, shared by backdrop and camera. */
internal object HomeSceneLayout {
    const val ROOM_ASPECT = .5625f
    const val RUG_X = .50f
    const val RUG_Y = .88f
    const val VIEW_SPAN = 5.6f
    const val INSPECTION_FRAMING_EXTRA = 1.8f
    const val ZOOM_SAFETY_EXTRA = 3f
    const val CAMERA_X = 0f
    const val CAMERA_Y = 1.2f
    const val CAMERA_Z = 3.2f
    const val CAMERA_FACING_YAW = 0f
    const val LOOK_AT_Y = 0f
    const val PET_SIZE_UNITS = 1.12f
    const val FLOOR_MIN_X = -.22f
    const val FLOOR_MAX_X = .22f
    const val FLOOR_MIN_Z = -.12f
    const val FLOOR_MAX_Z = .12f

    /** A single frustum for every body clip. Only user zoom/tilt can change it. */
    fun viewSpan(pitchDegrees: Float, inspectionScale: Float = 1f): Float {
        val pitch = if (pitchDegrees.isFinite()) kotlin.math.abs(pitchDegrees) else 0f
        val zoom = if (inspectionScale.isFinite()) inspectionScale else 1f
        return VIEW_SPAN +
            (pitch / PetInspectionPolicy.MAX_PITCH).coerceIn(0f, 1f) * INSPECTION_FRAMING_EXTRA +
            (zoom.coerceIn(PetInspectionPolicy.MIN_SCALE, PetInspectionPolicy.MAX_SCALE) - 1f)
                .coerceAtLeast(0f) * ZOOM_SAFETY_EXTRA
    }

    val left: Double get() = (-VIEW_SPAN * ROOM_ASPECT * RUG_X).toDouble()
    val right: Double get() = (VIEW_SPAN * ROOM_ASPECT * (1f - RUG_X)).toDouble()
    val bottom: Double get() = (-VIEW_SPAN * (1f - RUG_Y)).toDouble()
    val top: Double get() = (VIEW_SPAN * RUG_Y).toDouble()
}
