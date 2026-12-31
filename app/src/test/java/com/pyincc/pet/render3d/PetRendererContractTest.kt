package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.*
import org.junit.Assert.assertEquals
import org.junit.Test

class PetRendererContractTest {
    @Test
    fun animationContractKeepsPetReactionsFirstClass() {
        assertEquals(
            listOf("IDLE", "STANDING", "SITTING", "LYING", "THINKING", "ANGRY", "HAPPY", "EATING", "SLEEP", "LISTENING", "PLAYFUL", "CLAPPING", "APOLOGIZING", "THANKING",
                // 26/12/2026: động tác của bản iPhone 0.5.6, thêm ở cuối, tên cũ giữ nguyên.
                "DANCING", "BALLET", "SULKING", "CRYING", "GROOVING", "STRETCHING", "WALKING_AROUND", "EXCITED", "SHY",
                "SURPRISED", "YAWNING", "BORED", "DIZZY", "TIRED"),
            PetAnimation.entries.map { it.name }
        )
    }

}
