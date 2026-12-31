package com.pyincc.pet.voice

import com.pyincc.pet.petlife.PetAction
import java.util.Locale

/** Exact phrase aliases only; all execution remains in the canonical PetAction pipeline. */
class VoiceShortcuts {
    private val aliases = linkedMapOf<String, PetAction>()
    fun register(phrase: String, action: PetAction): Boolean {
        val key = normalize(phrase)
        if (key.isBlank() || key.length > 80) return false
        aliases[key] = action
        return true
    }
    fun resolve(phrase: String): PetAction? = aliases[normalize(phrase)]
    fun snapshot(): Map<String, PetAction> = aliases.toMap()
    private fun normalize(phrase: String) = phrase.lowercase(Locale.forLanguageTag("vi-VN"))
        .replace(Regex("[.,!?;:]+"), " ").trim().replace(Regex("\\s+"), " ")
}
