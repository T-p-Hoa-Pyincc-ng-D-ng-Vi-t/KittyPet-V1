package com.pyincc.pet.petlife

import java.util.Random

/**
 * Chạm Pet ở Home: chạm = vui/cười, kèm Hello hoặc vỗ tay (quy tắc chủ dự án 10/12/2026).
 * Trước đây mọi lần chạm đều là HAPPY, nên Pet 2D chỉ nảy lên nảy xuống (UAT-19, 14/12/2026).
 * Mỗi lần chạm chọn một động tác vui khác lần trước. Nhấn giữ (bị cù) không đi qua đây.
 */
class TouchGesturePolicy(private val random: Random = Random()) {
    private var last: PetAnimation? = null

    fun next(): PetAnimation {
        val choices = GESTURES.filter { it != last }
        return choices[random.nextInt(choices.size)].also { last = it }
    }

    companion object {
        /** Vui/cười (Laugh · nảy), Hello (vẫy tay), vỗ tay. */
        val GESTURES = listOf(PetAnimation.HAPPY, PetAnimation.PLAYFUL, PetAnimation.CLAPPING)
    }
}
