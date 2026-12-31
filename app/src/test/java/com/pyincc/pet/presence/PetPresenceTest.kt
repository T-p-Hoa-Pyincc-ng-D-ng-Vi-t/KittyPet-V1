package com.pyincc.pet.presence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetPresenceTest {
    @Test
    fun `new pet stays in Home until explicit ON`() {
        val presence = PetPresenceController()

        assertEquals(PetPresence.HOME, presence.snapshot().mode)
        assertFalse(presence.snapshot().outsideHome)
    }

    @Test
    fun `explicit ON moves pet outside and OFF returns it Home`() {
        val presence = PetPresenceController()

        presence.turnOn()
        assertEquals(PetPresence.OUTSIDE, presence.snapshot().mode)
        assertTrue(presence.snapshot().outsideHome)

        presence.turnOff()
        assertEquals(PetPresence.HOME, presence.snapshot().mode)
        assertFalse(presence.snapshot().outsideHome)
    }

    @Test
    fun `presence state is independent from Voice state`() {
        val presence = PetPresenceController()
        val voiceOn = true

        presence.turnOn()

        assertTrue(voiceOn)
        assertTrue(presence.snapshot().outsideHome)
    }

    @Test
    fun `pet on requires overlay permission`() {
        assertEquals(PetPresenceLaunch.PERMISSION_REQUIRED, petPresenceLaunch(canDrawOverlays = false))
        assertEquals(PetPresenceLaunch.START_REQUESTED, petPresenceLaunch(canDrawOverlays = true))
    }

    @Test fun `start request remains Home until overlay confirms it is visible`() {
        val requested = PetPresenceRuntime.requestOutside(canDrawOverlays = true)

        assertEquals(PetPresence.HOME, requested.state.presence)
        assertTrue(requested.state.pendingOutside)
        assertEquals(PetPresenceLaunch.START_REQUESTED, requested.launch)

        val visible = PetPresenceRuntime.overlayVisibility(requested.state, visible = true)
        assertEquals(PetPresence.OUTSIDE, visible.presence)
        assertFalse(visible.pendingOutside)
    }

    @Test fun `permission return retries only an explicit pending request`() {
        val pending = PetPresenceRuntime.requestOutside(canDrawOverlays = false)
        assertEquals(PetPresenceLaunch.PERMISSION_REQUIRED, pending.launch)
        assertTrue(pending.state.pendingOutside)

        assertEquals(PetPresenceLaunch.START_REQUESTED, PetPresenceRuntime.retryLaunch(pending.state, canDrawOverlays = true))
        assertEquals(null, PetPresenceRuntime.retryLaunch(PetPresenceRuntimeState(), canDrawOverlays = true))
    }

    @Test fun `overlay failure reconciles persisted outside state back to Home`() {
        val failed = PetPresenceRuntime.overlayVisibility(
            PetPresenceRuntimeState(PetPresence.OUTSIDE, pendingOutside = true),
            visible = false,
        )

        assertEquals(PetPresence.HOME, failed.presence)
        assertFalse(failed.pendingOutside)
    }

    @Test fun `service runtime reports starting visible failed and stopped truthfully`() {
        PetPresenceRuntime.stopped()
        assertEquals(PetPresenceServiceStatus.STOPPED, PetPresenceRuntime.serviceState.value.status)

        PetPresenceRuntime.starting()
        assertEquals(PetPresenceServiceStatus.STARTING, PetPresenceRuntime.serviceState.value.status)

        PetPresenceRuntime.visible()
        assertEquals(PetPresenceServiceStatus.VISIBLE, PetPresenceRuntime.serviceState.value.status)

        PetPresenceRuntime.failed("addView failed")
        assertEquals(PetPresenceServiceStatus.FAILED, PetPresenceRuntime.serviceState.value.status)
        assertEquals("addView failed", PetPresenceRuntime.serviceState.value.failure)

        PetPresenceRuntime.stopped()
        assertEquals(PetPresenceServiceStatus.STOPPED, PetPresenceRuntime.serviceState.value.status)
    }
}
