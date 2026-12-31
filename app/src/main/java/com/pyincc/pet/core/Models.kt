package com.pyincc.pet.core

import java.time.Instant

@JvmInline value class PetId(val value: String)
@JvmInline value class CapabilityId(val value: String)
@JvmInline value class PackageId(val value: String)

enum class PetMode { HOME, SLEEP, OFF }
enum class AiCapabilityState { FULL_CAPABILITY, LIMITED_CAPABILITY, QUOTA_WARNING, QUOTA_EXHAUSTED, EXPIRED, OFFLINE }

data class CapabilityEntitlement(
    val capability: CapabilityId,
    val packageId: PackageId,
    val enabled: Boolean,
    val state: AiCapabilityState,
    val expiresAt: Instant? = null,
    /** Provider/package says paid-credit fallback is available; client never invents credit rules. */
    val paidCreditFallbackEnabled: Boolean = false,
)
