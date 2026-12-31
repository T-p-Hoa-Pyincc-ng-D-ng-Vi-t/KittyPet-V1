package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation

internal data class OverlayAnimationState(
    val animation: PetAnimation,
    val version: Int = 0,
) {
    fun next(nextAnimation: PetAnimation): OverlayAnimationState =
        OverlayAnimationState(nextAnimation, version + 1)
}
