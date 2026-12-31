package com.pyincc.pet.store

/**
 * PYINCC STORE AIPET product model.
 * Provider identity is intentionally not part of the client catalog.
 */
enum class StoreProductType {
    AI_PET,
    EGG,
    ACCESSORY,
    HOME_DECOR,
}

data class StoreProduct(
    val id: String,
    val name: String,
    val type: StoreProductType,
    val price: Int,
    /** Opaque package reference; provider mapping stays on the server. */
    val packageId: String? = null,
)

enum class EggLifecycle {
    PURCHASED,
    INCUBATING,
    READY_TO_HATCH,
    HATCHED,
    AI_ACTIVATING,
    ACTIVE,
    EXPIRED,
}

data class PetEntitlement(
    val productId: String,
    val petId: String,
    val packageId: String,
    val active: Boolean,
    val expiresAtEpochMillis: Long? = null,
)
