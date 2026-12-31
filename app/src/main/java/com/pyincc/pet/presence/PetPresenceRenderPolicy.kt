package com.pyincc.pet.presence

data class PetPresenceRenderPlan(
    val showRoomPet: Boolean,
    val showOverlayPet: Boolean,
    val overlayOpaque: Boolean,
)

object PetPresenceRenderPolicy {
    fun plan(presence: PetPresence): PetPresenceRenderPlan = when (presence) {
        PetPresence.HOME -> PetPresenceRenderPlan(
            showRoomPet = true,
            showOverlayPet = false,
            overlayOpaque = false,
        )
        PetPresence.OUTSIDE -> PetPresenceRenderPlan(
            showRoomPet = false,
            showOverlayPet = true,
            overlayOpaque = false,
        )
    }

    fun resolveOutsideRequest(canDrawOverlays: Boolean): PetPresence =
        if (canDrawOverlays) PetPresence.OUTSIDE else PetPresence.HOME
}
