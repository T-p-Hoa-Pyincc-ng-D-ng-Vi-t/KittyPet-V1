package com.pyincc.pet.render3d

/** Time advances only after local model readiness while the surface is foreground. */
internal class PetPresentationClock {
    private var elapsed = 0L
    private var last: Long? = null
    fun resume(nowNanos: Long) { if (last == null) last = nowNanos }
    fun pause() { last = null }
    fun tick(nowNanos: Long): Long {
        last?.let { previous ->
            elapsed += (nowNanos - previous).coerceAtLeast(0L)
            last = nowNanos
        }
        return elapsed
    }
}
