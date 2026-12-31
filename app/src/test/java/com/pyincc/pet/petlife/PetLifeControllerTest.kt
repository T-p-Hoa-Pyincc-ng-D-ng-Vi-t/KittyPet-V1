package com.pyincc.pet.petlife

import com.pyincc.pet.core.PetId
import com.pyincc.pet.core.PetMode
import org.junit.Assert.*
import org.junit.Test

class PetLifeControllerTest {
    @Test fun petLifeReturnsHomeFromSleepWithoutExternalData() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.SLEEP))
        controller.returnHome(100L)
        assertEquals(PetMode.HOME, controller.snapshot().mode)
        assertEquals(100L, controller.snapshot().lastInteractionAtMs)
    }

    @Test fun thirtyMinuteTimeoutEntersSleepAndTenMinuteTimeoutGoesOffline() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.HOME, lastInteractionAtMs = 1L))
        controller.sleep(30 * 60_000L + 1L)
        assertEquals(PetMode.SLEEP, controller.snapshot().mode)
        controller.timeoutToOffline()
        assertEquals(PetMode.OFF, controller.snapshot().mode)
    }

    @Test fun explicitWakeReactivatesOfflinePet() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.OFF))
        controller.applyInteraction(PetAction.WAKE, 2_000L)
        assertEquals(PetMode.HOME, controller.snapshot().mode)
        assertEquals(2_000L, controller.snapshot().lastInteractionAtMs)
    }

    @Test fun offPetDoesNotProduceInteractionStateChange() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.OFF))
        val before = controller.snapshot()
        val after = controller.applyInteraction(PetAction.PET, 2_000L)
        assertEquals(before, after)
    }

    @Test fun interactionUpdatesLastInteractionTime() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.HOME))
        controller.applyInteraction(PetAction.PET, 42L)
        assertEquals(42L, controller.snapshot().lastInteractionAtMs)
    }

    @Test fun restUsesCanonicalActionAndPutsPetToSleep() {
        val controller = PetLifeController(PetDailyState(PetId("p1"), PetMode.HOME))
        controller.applyInteraction(PetAction.REST, 60L)
        assertEquals(PetMode.SLEEP, controller.snapshot().mode)
    }
    @Test fun foregroundReconciliationUsesElapsedTimeWithoutAutoWake() {
        val life = PetLifeController(PetDailyState(PetId("p"), lastInteractionAtMs=100L))
        life.advanceIdle(100L + 30 * 60_000L)
        assertEquals(PetMode.SLEEP, life.snapshot().mode)
        life.advanceIdle(100L + 40 * 60_000L)
        assertEquals(PetMode.OFF, life.snapshot().mode)
        life.advanceIdle(100L + 60 * 60_000L)
        assertEquals(PetMode.OFF, life.snapshot().mode)
    }
}
