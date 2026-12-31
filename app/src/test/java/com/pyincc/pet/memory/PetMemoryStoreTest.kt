package com.pyincc.pet.memory
import com.pyincc.pet.core.PetId
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
class PetMemoryStoreTest {
    @Test fun memoryRequiresMatchingEvidence() {
        val pet=PetId("pet-1"); val event=PetLifeEvent("evt-1",pet,"INTERACTION",Instant.EPOCH); val store=PetMemoryStore()
        assertTrue(store.rememberFromEvent(PetMemory("mem-1",pet,"User interacted","evt-1",Instant.EPOCH),event))
        assertEquals(1,store.allFor(pet).size)
    }
    @Test fun mismatchedEvidenceIsRejected() {
        val pet=PetId("pet-1"); val event=PetLifeEvent("evt-1",pet,"INTERACTION",Instant.EPOCH); val store=PetMemoryStore()
        assertFalse(store.rememberFromEvent(PetMemory("mem-1",pet,"Claim","other-event",Instant.EPOCH),event))
        assertTrue(store.allFor(pet).isEmpty())
    }
}
