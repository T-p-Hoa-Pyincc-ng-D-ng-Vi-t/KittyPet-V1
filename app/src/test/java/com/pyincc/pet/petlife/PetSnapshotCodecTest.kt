package com.pyincc.pet.petlife
import com.pyincc.pet.core.*
import org.junit.Assert.*
import org.junit.Test
class PetSnapshotCodecTest {
    @Test fun snapshotRoundTripPreservesSleepAndRelationship() {
        val state=PetDailyState(PetId("local-pet"), PetMode.SLEEP, 72, 19, 1000L)
        assertEquals(state, PetSnapshotCodec.decode(PetSnapshotCodec.encode(state), state.petId))
    }
    @Test fun corruptedOrDifferentPetSnapshotIsRejected() {
        assertNull(PetSnapshotCodec.decode("broken", PetId("local-pet")))
        assertNull(PetSnapshotCodec.decode("v1|another|HOME|100|0|1000", PetId("local-pet")))
        assertNull(PetSnapshotCodec.decode("v1|local-pet|HOME|999|0|1000", PetId("local-pet")))
    }
}
