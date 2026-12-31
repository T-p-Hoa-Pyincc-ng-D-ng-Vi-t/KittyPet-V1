package com.pyincc.pet.security

enum class DataDomain { PET_LIFE, AI_USAGE, PARTNER_METADATA, SECURITY_AUDIT }

enum class DataAccess(val domain: DataDomain) {
    PET_LIFE_READ(DataDomain.PET_LIFE), PET_LIFE_WRITE(DataDomain.PET_LIFE),
    AI_USAGE_READ(DataDomain.AI_USAGE), PARTNER_METADATA_READ(DataDomain.PARTNER_METADATA),
    SECURITY_AUDIT_WRITE(DataDomain.SECURITY_AUDIT)
}

class DataBoundary {
    fun canCross(from: DataDomain, to: DataDomain): Boolean = from == to
}
