package com.pyincc.pet.voice
import org.junit.Assert.*
import org.junit.Test
class VoiceTranscriptRoutingTest {
    @Test fun taughtSentenceContainingActionWordsIsHandledBeforeCommandParsing() {
        val events = mutableListOf<String>()
        val lesson = "Pet thích chơi cùng Sen rồi nghỉ"
        routeVoiceTranscript(lesson, { events += "review:$it"; true },
            { VoiceIntent("PET") }, { events += "action:${it.actionId}" }, { events += "unknown:$it" })
        assertEquals(listOf("review:$lesson"), events)
    }
    @Test fun homeVoiceStillDispatchesTheCanonicalCommand() {
        val events = mutableListOf<String>()
        routeVoiceTranscript("chơi", { false }, { VoiceIntent("PLAY") },
            { events += it.actionId }, { events += "unknown" })
        assertEquals(listOf("PLAY"), events)
    }
}
