package com.pyincc.pet.memory

import com.pyincc.pet.core.PetId
import java.time.Instant

data class PetMemory(val id: String, val petId: PetId, val summary: String, val sourceEventId: String, val createdAt: Instant)
data class PetLifeEvent(val id: String, val petId: PetId, val type: String, val occurredAt: Instant)

class PetMemoryStore {
    private val memories = mutableListOf<PetMemory>()
    fun rememberFromEvent(memory: PetMemory, event: PetLifeEvent): Boolean {
        if (memory.petId != event.petId || memory.sourceEventId != event.id || memory.summary.isBlank()) return false
        memories += memory
        return true
    }
    fun allFor(petId: PetId): List<PetMemory> = memories.filter { it.petId == petId }
}
