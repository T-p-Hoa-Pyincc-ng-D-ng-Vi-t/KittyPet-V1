package com.pyincc.pet.privacy

/** Immutable product boundary: Android permission must never silently expand this list. */
class PrivacyBoundary {
    private val forbiddenByDefault = setOf(
        "MESSENGER", "ZALO", "SMS", "TELEGRAM", "EMAIL", "CONTACTS", "CALL_LOGS",
        "NOTIFICATION_CONTENT", "PHOTOS", "PRIVATE_FILES", "CLIPBOARD", "BACKGROUND_MICROPHONE",
        "BACKGROUND_SCREEN_CAPTURE", "BROWSER_HISTORY", "SEARCH_HISTORY", "LOCATION_HISTORY"
    )

    fun isForbiddenByDefault(source: String): Boolean = source.uppercase() in forbiddenByDefault
}
