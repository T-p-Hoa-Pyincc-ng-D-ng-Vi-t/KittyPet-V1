package com.pyincc.pet.petlife

import java.util.Random
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TouchVoicePolicyTest {
    @Test fun touchSpeaksThenWaitsForTheCooldown() {
        val policy = TouchVoicePolicy(cooldownMs = 12_000L, random = Random(1))
        assertNotNull(policy.lineFor(PetAction.PET, "Kitty", 0))
        assertNull(policy.lineFor(PetAction.PET, "Kitty", 5_000))
        assertNull(policy.lineFor(PetAction.TICKLE, "Kitty", 11_999))
        assertNotNull(policy.lineFor(PetAction.TICKLE, "Kitty", 12_000))
    }

    @Test fun neverRepeatsTheSameLineBackToBack() {
        val policy = TouchVoicePolicy(cooldownMs = 0L, random = Random(3))
        var last = policy.lineFor(PetAction.PET, "Kitty", 0)
        repeat(50) { i ->
            val next = policy.lineFor(PetAction.PET, "Kitty", (i + 1) * 1_000L)
            assertNotEquals(last, next)
            last = next
        }
    }

    @Test fun otherActionsStaySilent() {
        assertNull(TouchVoicePolicy().lineFor(PetAction.FEED, "Kitty", 0))
    }

    // uat-25 (14/12/2026): mỗi chạm đều có câu; chạm dồn do hàng chờ động tác xử lý.
    @Test fun `every tap speaks with the default policy`() {
        val policy = TouchVoicePolicy(random = Random(5))
        assertNotNull(policy.lineFor(PetAction.PET, "Kitty", 0))
        assertNotNull(policy.lineFor(PetAction.PET, "Kitty", 300))
        assertNotNull(policy.lineFor(PetAction.PET, "Kitty", 600))
    }
}
