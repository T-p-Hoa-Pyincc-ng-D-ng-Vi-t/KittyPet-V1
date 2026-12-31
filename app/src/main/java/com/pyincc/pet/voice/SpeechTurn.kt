package com.pyincc.pet.voice

/** Main-thread ownership of an Android TTS utterance. */
internal class SpeechTurn {
    private var sequence = 0L
    private var current: String? = null
    fun begin(): String = "pet-${++sequence}".also { current = it }
    fun isActive(): Boolean = current != null
    fun cancel() { current = null }
    fun complete(id: String?): Boolean {
        if (id == null || id != current) return false
        current = null
        return true
    }
}
