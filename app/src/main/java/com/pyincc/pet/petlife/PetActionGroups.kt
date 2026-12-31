package com.pyincc.pet.petlife

import java.util.Random

/**
 * Bộ "group action" dùng chung cho Home (mở phòng) và Outhome (ra ngoài). Chủ dự án 10/12/2026:
 * mỗi lần mở phòng / ra ngoài, Pet chạy ngẫu nhiên 1 trong 4 bộ, không lặp bộ vừa chạy.
 * Chỉ dùng clip có thật trong GLB: PLAYFUL=Hello, HAPPY=Laugh, CLAPPING=Clap, ANGRY=RaiseHand (vươn vai), THINKING=Think.
 */
object PetActionGroups {
    val OPENING: List<List<PetAnimation>> = listOf(
        listOf(PetAnimation.CLAPPING, PetAnimation.ANGRY, PetAnimation.PLAYFUL),   // Vỗ tay vui → vươn vai → chào boss (08/12)
        listOf(PetAnimation.ANGRY, PetAnimation.PLAYFUL, PetAnimation.HAPPY),      // Vươn vai → chào → cười
        listOf(PetAnimation.PLAYFUL, PetAnimation.CLAPPING, PetAnimation.HAPPY),   // Chào → vỗ tay → cười
        listOf(PetAnimation.THINKING, PetAnimation.CLAPPING, PetAnimation.HAPPY),  // Đứng lại ngẫm nghĩ → vỗ tay → cười
    )

    fun pick(previous: Int?, random: Random): Int {
        val choices = OPENING.indices.filter { it != previous }
        return choices[random.nextInt(choices.size)]
    }
}
