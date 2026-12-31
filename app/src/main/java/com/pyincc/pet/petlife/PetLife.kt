package com.pyincc.pet.petlife

import com.pyincc.pet.core.PetId
import com.pyincc.pet.core.PetMode

/** Local-first Pet life state. Server metadata must not become the source of truth for this state. */
data class PetDailyState(
    val petId: PetId,
    val mode: PetMode = PetMode.HOME,
    val energy: Int = 100,
    val relationship: Int = 0,
    val lastInteractionAtMs: Long = 0L,
)

class PetLifeController(private var state: PetDailyState) {
    fun snapshot(): PetDailyState = state

    /** Reconcile elapsed idle time on foreground events; no worker or auto-wake. */
    fun advanceIdle(nowMs: Long = System.currentTimeMillis()): PetDailyState {
        val elapsed = (nowMs - state.lastInteractionAtMs).coerceAtLeast(0L)
        if (state.mode == PetMode.HOME && elapsed >= 30 * 60_000L) {
            state = state.copy(mode = PetMode.SLEEP, lastInteractionAtMs = state.lastInteractionAtMs + 30 * 60_000L)
        }
        if (state.mode == PetMode.SLEEP && nowMs - state.lastInteractionAtMs >= 10 * 60_000L) {
            state = state.copy(mode = PetMode.OFF)
        }
        return state
    }

    fun returnHome(nowMs: Long = System.currentTimeMillis()) {
        state = state.copy(mode = PetMode.HOME, lastInteractionAtMs = nowMs)
    }

    /** Explicit User sleep/off action. */
    fun pause(nowMs: Long = System.currentTimeMillis()) {
        state = state.copy(mode = PetMode.OFF, lastInteractionAtMs = nowMs)
    }

    /** Resume the local Pet after the app returns to foreground. */
    fun resumeHome(nowMs: Long = System.currentTimeMillis()) {
        state = state.copy(mode = PetMode.HOME, lastInteractionAtMs = nowMs)
    }

    /** Local lifecycle timeout: active Pet enters sleep without needing AI or a scheduler. */
    fun sleep(nowMs: Long = System.currentTimeMillis()) {
        state = state.copy(mode = PetMode.SLEEP, lastInteractionAtMs = nowMs)
    }

    /** Sleep timeout: close the active runtime while preserving local Pet data. */
    fun timeoutToOffline() {
        if (state.mode == PetMode.SLEEP) state = state.copy(mode = PetMode.OFF)
    }

    fun applyInteraction(action: PetAction, nowMs: Long = System.currentTimeMillis()): PetDailyState {
        if (state.mode == PetMode.OFF && action != PetAction.WAKE) return state
        state = when (action) {
            PetAction.PET -> state.copy(
                relationship = (state.relationship + 1).coerceAtMost(100),
                lastInteractionAtMs = nowMs,
            )
            PetAction.TICKLE -> state.copy(
                energy = (state.energy - 1).coerceAtLeast(0),
                relationship = (state.relationship + 1).coerceAtMost(100),
                lastInteractionAtMs = nowMs,
            )
            PetAction.TEASE -> state.copy(
                energy = (state.energy - 1).coerceAtLeast(0),
                lastInteractionAtMs = nowMs,
            )
            PetAction.PLAY -> state.copy(
                energy = (state.energy - 10).coerceAtLeast(0),
                relationship = (state.relationship + 2).coerceAtMost(100),
                lastInteractionAtMs = nowMs,
            )
            PetAction.FEED -> state.copy(
                energy = (state.energy + 15).coerceAtMost(100),
                lastInteractionAtMs = nowMs,
            )
            PetAction.WAKE -> state.copy(
                mode = PetMode.HOME,
                energy = (state.energy - 2).coerceAtLeast(0),
                lastInteractionAtMs = nowMs,
            )
            PetAction.REST -> state.copy(
                mode = PetMode.SLEEP,
                energy = (state.energy + 20).coerceAtMost(100),
                lastInteractionAtMs = nowMs,
            )
        }
        return state
    }
}

/** Compatibility alias only; there is one canonical action enum: [PetAction]. */
typealias PetLifeInteraction = PetAction
