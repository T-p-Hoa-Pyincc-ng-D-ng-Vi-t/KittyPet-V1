package com.pyincc.pet

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRuntimeWiringContractTest {
    private val source = sequenceOf(
        Path.of("src/main/java/com/pyincc/pet/MainActivity.kt"),
        Path.of("app/src/main/java/com/pyincc/pet/MainActivity.kt"),
    ).first(Files::exists).let(Files::readString)

    @Test fun `home scheduling follows resumed and paused lifecycle`() {
        assertTrue(source.contains("Lifecycle.State.RESUMED"))
        assertTrue(source.contains("Lifecycle.Event.ON_PAUSE ->"))
        assertTrue(source.contains("Lifecycle.Event.ON_RESUME ->"))
        assertFalse(source.contains("Lifecycle.Event.ON_STOP -> {\n                    appForeground = false"))
    }

    @Test fun `pending outside request can be cancelled before overlay becomes visible`() {
        assertTrue(source.contains("petPresence == PetPresence.OUTSIDE || pendingOutsideRequest"))
        assertTrue(source.contains("PetPresenceRuntime.stopped()"))
    }

    @Test fun `pet outside off returns to home page`() {
        val off = source.substringAfter("fun togglePetPresence() {").substringBefore("val request =")
        assertTrue(off.contains("petPresence = PetPresence.HOME"))
        assertTrue(off.contains("page = AppPage.HOME"))
    }

    @Test fun `home speech timeout stops queued or active tts before sleep transition`() {
        val voiceSource = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/voice/VoiceRuntime.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/voice/VoiceRuntime.kt"),
        ).first(Files::exists).let(Files::readString)
        val timeout = voiceSource.substringAfter("speechTimeout = Runnable {")
            .substringBefore("}.also { mainHandler.postDelayed")
        assertTrue(timeout.contains("speechTurn.complete(utteranceId)"))
        assertTrue(timeout.contains("tts?.stop()"))
        assertTrue(timeout.indexOf("tts?.stop()") < timeout.indexOf("onSpeechDone()"))
        assertTrue(source.substringAfter("voiceRuntime.onSpeechDone = {")
            .substringBefore("voiceRuntime.onSpeechError").contains("finishHomeSpeech()"))
        assertFalse(source.contains("LaunchedEffect(petTalkToken, petTalkActive)"))
    }

    @Test fun `microphone permission grant retries on resume instead of being dropped`() {
        assertTrue(source.contains("pendingMicStart"))
        val resume = source.split("Lifecycle.Event.ON_RESUME ->", limit = 2)[1]
            .split("else -> Unit", limit = 2)[0]
        assertTrue(resume.contains("pendingMicStart"))
        assertTrue(resume.contains("beginPermittedCapture()"))
        val capture = source.substringAfter("fun beginPermittedCapture() {")
            .substringBefore("val requestMicPermission")
        assertTrue(capture.contains("Manifest.permission.RECORD_AUDIO"))
        assertTrue(capture.contains("microphoneProblem()"))
        assertTrue(capture.contains("voiceRuntime.startListening()"))
    }

    @Test fun `language change stops the current turn but keeps the mic setting`() {
        val change = source.substringAfter("onLanguageChange = { selected ->").substringBefore("},")
        assertTrue(change.contains("stopConversation()"))
        assertTrue(change.contains("voiceRuntime.setLanguage(selected)"))
        assertFalse(change.contains("micOn = false"))
        assertFalse(change.contains("saveMicSetting(false)"))
    }

    // Chủ dự án 15/12/2026: Pet đang ở ngoài, mở Home thì Pet về Home.
    @Test fun `opening home brings an outside pet back home`() {
        assertTrue(source.contains(".clickable { openPage(AppPage.HOME) }"))
        val open = source.substringAfter("fun openPage(target: AppPage) {").substringBefore("fun togglePetPresence() {")
        assertTrue(open.contains("target != AppPage.SETTINGS"))
        assertTrue(open.contains("PetPresenceService.stop(context)"))
        assertTrue(open.contains("petPresence = PetPresence.HOME"))
        assertTrue(open.contains("page = target"))
    }
}
