package com.pyincc.pet.petlife

/** Canonical user/voice action contract. Rendering must not own Pet semantics. */
enum class PetAction {
    PET,
    TICKLE,
    TEASE,
    PLAY,
    FEED,
    WAKE,
    REST,
}
