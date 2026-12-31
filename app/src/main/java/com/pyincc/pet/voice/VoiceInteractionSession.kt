package com.pyincc.pet.voice

/** Tracks explicit Voice ON/OFF and expires listening only after inactivity. */
class VoiceInteractionSession(private val timeoutMs: Long = 5 * 60_000L) {
    private var enabled = false
    private var lastInteractionMs = Long.MIN_VALUE

    fun enable(nowMs: Long) {
        enabled = true
        lastInteractionMs = nowMs
    }

    fun disable() {
        enabled = false
        lastInteractionMs = Long.MIN_VALUE
    }

    fun touch(nowMs: Long) {
        if (enabled) lastInteractionMs = nowMs
    }

    fun isEnabled(): Boolean = enabled

    fun shouldStopListening(nowMs: Long): Boolean = enabled && !isActive(nowMs)

    fun isActive(nowMs: Long): Boolean = enabled && nowMs - lastInteractionMs <= timeoutMs
}
