package com.pyincc.pet.ui

const val NOTICE_MAX_CHARS = 26

fun compactNoticeCopy(raw: String): String {
    val normalized = raw.trim().replace(Regex("\\s+"), " ")
    if (normalized.length <= NOTICE_MAX_CHARS) return normalized
    return normalized.take(NOTICE_MAX_CHARS - 1).trimEnd() + "…"
}
