package com.pyincc.pet.data

import java.time.Instant

/**
 * Client-side observation only. Provider billing/credit remains authoritative upstream.
 * No client field represents a price, credit cost, or billing formula.
 */
data class ProviderUsageObservation(
    val requestId: String,
    val petId: String,
    val capability: String,
    val status: String,
    val observedUsageInput: Long? = null,
    val observedUsageOutput: Long? = null,
    val timestamp: Instant = Instant.now(),
)
