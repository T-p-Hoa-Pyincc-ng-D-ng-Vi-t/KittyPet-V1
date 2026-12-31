package com.pyincc.pet.petlife

import com.pyincc.pet.core.PetId
import com.pyincc.pet.core.PetMode

/** Versioned local snapshot. Invalid data never overwrites the live domain state. */
object PetSnapshotCodec {
    fun encode(state: PetDailyState): String = listOf("v1", state.petId.value, state.mode.name,
        state.energy, state.relationship, state.lastInteractionAtMs).joinToString("|")
    fun decode(text: String?, petId: PetId): PetDailyState? = runCatching {
        val parts = text?.split('|') ?: return null
        if (parts.size != 6 || parts[0] != "v1" || parts[1] != petId.value) return null
        val energy = parts[3].toInt()
        val relationship = parts[4].toInt()
        val lastInteraction = parts[5].toLong()
        if (energy !in 0..100 || relationship !in 0..100 || lastInteraction < 0L) return null
        PetDailyState(petId, PetMode.valueOf(parts[2]), energy, relationship, lastInteraction)
    }.getOrNull()
}
