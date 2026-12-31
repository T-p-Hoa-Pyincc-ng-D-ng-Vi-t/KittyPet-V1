package com.pyincc.pet.petlife

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PetSpeechStateStore {
    private val mutableState = MutableStateFlow(MouthSpeechState.SILENT)
    val state: StateFlow<MouthSpeechState> = mutableState.asStateFlow()

    fun startSpeaking() {
        mutableState.value = MouthSpeechState.SPEAKING
    }

    fun stopSpeaking() {
        mutableState.value = MouthSpeechState.SILENT
    }
}

/** Process-local mouth state observed by both the in-app and overlay renderers. */
object PetSpeechRuntime {
    val store = PetSpeechStateStore()
}
