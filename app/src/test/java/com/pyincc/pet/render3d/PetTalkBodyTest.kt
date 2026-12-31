package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.MouthSpeechState
import com.pyincc.pet.petlife.PetAnimation
import org.junit.Assert.assertEquals
import org.junit.Test

class PetTalkBodyTest {
    @Test fun restingPetUsesTalkBodyWhileSpeaking() {
        val idle = PetAnimationPresentationPolicy.forAnimation(PetAnimation.STANDING)
        assertEquals("Talk", PetAnimationLayerPolicy.body(idle, MouthSpeechState.SPEAKING).clip)
        assertEquals("Idle", PetAnimationLayerPolicy.body(idle, MouthSpeechState.SILENT).clip)
    }

    @Test fun actionsAndPosesAreNeverReplacedBySpeech() {
        listOf(PetAnimation.HAPPY, PetAnimation.SITTING, PetAnimation.SLEEP, PetAnimation.EATING).forEach {
            val body = PetAnimationPresentationPolicy.forAnimation(it)
            assertEquals(body, PetAnimationLayerPolicy.body(body, MouthSpeechState.SPEAKING))
        }
    }

    @Test fun actionSpeedsMatchApk0130() {
        // Chủ dự án 09/12/2026: dùng lại tốc độ clip của APK 0.1.28–0.1.31.
        val expected = mapOf(
            PetAnimation.HAPPY to 1.30f, PetAnimation.PLAYFUL to 1.30f, PetAnimation.ANGRY to 1.30f,
            PetAnimation.CLAPPING to 1.15f, PetAnimation.THINKING to 1.15f,
        )
        expected.forEach { (a, speed) -> assertEquals(a.name, speed, PetAnimationPresentationPolicy.forAnimation(a).speed) }
    }
}
