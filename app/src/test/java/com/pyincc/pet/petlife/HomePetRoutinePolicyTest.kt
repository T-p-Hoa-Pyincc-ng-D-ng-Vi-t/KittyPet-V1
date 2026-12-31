package com.pyincc.pet.petlife

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePetRoutinePolicyTest {
    @Test fun `routine order uses all actions without repetition`() {
        var state: HomePetRoutineState? = null
        val seen = mutableListOf<HomePetRoutineId>()
        repeat(HomePetRoutineId.entries.size) {
            val result = HomePetRoutinePolicy.next(1_000L + it, state, "Kitty béo", Random(7))
            state = result.first
            seen += requireNotNull(result.second).id
        }
        assertEquals(HomePetRoutineId.entries.toSet(), seen.toSet())
    }

    @Test fun `exhausted session does not repeat before 24 hours`() {
        var state: HomePetRoutineState? = null
        repeat(HomePetRoutineId.entries.size) { state = HomePetRoutinePolicy.next(1000L, state, "Miu", Random(1)).first }
        org.junit.Assert.assertNull(HomePetRoutinePolicy.next(2000L, state, "Miu").second)
    }

    @Test fun `manual action is removed from subsequent random choices`() {
        val state = HomePetRoutinePolicy.markUsed(null, PetAnimation.CLAPPING, 1000L)
        assertTrue(HomePetRoutineId.CLAPPING in state.order.take(state.cursor))
        assertTrue(HomePetRoutineId.CLAPPING !in state.order.drop(state.cursor))
    }

    @Test fun `routine session persists inside 24 hours and resets after`() {
        val first = HomePetRoutinePolicy.next(10_000L, null, "Kitty béo", Random(1))
        val second = HomePetRoutinePolicy.next(10_000L + 23 * 60 * 60 * 1000L, first.first, "Kitty béo", Random(2))
        val reset = HomePetRoutinePolicy.next(10_000L + 24 * 60 * 60 * 1000L, second.first, "Kitty béo", Random(3))

        assertEquals(first.first.startedAtMs, second.first.startedAtMs)
        assertEquals(10_000L + 24 * 60 * 60 * 1000L, reset.first.startedAtMs)
    }

    @Test fun `routine text uses the persisted pet name`() {
        val result = HomePetRoutinePolicy.routine(HomePetRoutineId.GREETING, "Kitty béo", Random(1))
        assertTrue(result.text.contains("Kitty béo"))
    }

    @Test fun `greeting uses the approved hello wave body action`() {
        val result = HomePetRoutinePolicy.routine(HomePetRoutineId.GREETING, "Kitty béo", Random(1))

        assertEquals(PetAnimation.PLAYFUL, result.animation)
    }
}
