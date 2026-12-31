package com.pyincc.pet.render3d

import kotlin.math.*
import kotlin.random.Random

/** Bounded floor wandering, not a NavMesh. Main/render-thread owned. */
internal class FloorMotion(private val random: Random = Random.Default) {
    var x = 0f; private set
    var z = 0f; private set
    var heading = 0f; private set
    var moving = false; private set
    private var targetX = 0f
    private var targetZ = 0f
    private var waitSeconds = 0f

    fun pause(seconds: Float = 3f) {
        moving = false
        targetX = x
        targetZ = z
        waitSeconds = seconds.coerceAtLeast(0f)
    }

    fun update(seconds: Float, enabled: Boolean) {
        if (!enabled) { pause(); return }
        if (!seconds.isFinite() || seconds <= 0f) return
        // Honor ordinary slow frames; discard long suspension gaps without teleporting.
        val dt = if (seconds > .25f) 1f / 30f else seconds
        if (waitSeconds > 0f) { waitSeconds -= dt; return }
        if (!moving) {
            // Reject tiny destinations that look like shuffling in place.
            var found = false
            repeat(8) {
                if (!found) {
                    targetX = HomeSceneLayout.FLOOR_MIN_X + random.nextFloat() *
                        (HomeSceneLayout.FLOOR_MAX_X - HomeSceneLayout.FLOOR_MIN_X)
                    targetZ = HomeSceneLayout.FLOOR_MIN_Z + random.nextFloat() *
                        (HomeSceneLayout.FLOOR_MAX_Z - HomeSceneLayout.FLOOR_MIN_Z)
                    found = hypot(targetX - x, targetZ - z) >= .22f
                }
            }
            if (!found) {
                targetX = if (x <= 0f) HomeSceneLayout.FLOOR_MAX_X else HomeSceneLayout.FLOOR_MIN_X
                targetZ = if (z <= 0f) HomeSceneLayout.FLOOR_MAX_Z else HomeSceneLayout.FLOOR_MIN_Z
            }
            moving = true
        }
        val dx = targetX - x
        val dz = targetZ - z
        val distance = hypot(dx, dz)
        val step = .18f * dt
        if (distance <= step) {
            x = targetX; z = targetZ
            pause(4f + random.nextFloat() * 4f)
            return
        }
        val desired = Math.toDegrees(atan2(dx, dz).toDouble()).toFloat()
        val angle = (desired - heading + 540f) % 360f - 180f
        heading += angle.coerceIn(-180f * dt, 180f * dt)
        x = (x + dx / distance * step).coerceIn(
            HomeSceneLayout.FLOOR_MIN_X, HomeSceneLayout.FLOOR_MAX_X)
        z = (z + dz / distance * step).coerceIn(
            HomeSceneLayout.FLOOR_MIN_Z, HomeSceneLayout.FLOOR_MAX_Z)
    }
}
