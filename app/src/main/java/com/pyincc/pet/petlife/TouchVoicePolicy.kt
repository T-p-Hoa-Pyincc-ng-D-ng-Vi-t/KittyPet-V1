package com.pyincc.pet.petlife

import java.util.Random

/**
 * Chạm Pet: mỗi lần chạm Pet đáp một câu ngắn (có giọng khi Voice bật). Không lặp câu vừa nói.
 * Chủ dự án 14/12/2026 (uat-25): "chạm lần 2 không nói" — bỏ giãn cách 12 giây.
 * Chạm dồn do hàng chờ động tác xử lý (một chạm chờ, chạm thêm bỏ qua), nên mỗi chạm đều có câu.
 */
class TouchVoicePolicy(
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val random: Random = Random(),
) {
    private var lastSpokenAtMs = Long.MIN_VALUE / 2
    private var lastLine: String? = null

    fun lineFor(action: PetAction, petName: String, nowMs: Long): String? {
        if (nowMs - lastSpokenAtMs < cooldownMs) return null
        val name = petName.trim().ifBlank { HomePetRoutinePolicy.DEFAULT_PET_NAME }
        val choices = when (action) {
            PetAction.PET -> listOf("Hihi, thích quá!", "$name thích được vuốt ve lắm.", "Nữa đi, dễ chịu ghê!",
                "Meo, bạn chạm nhẹ ghê.", "$name vui quá trời!", "Ở đây chơi với $name nha.")
            PetAction.TICKLE -> listOf("Á, nhột quá!", "Hihi, đừng cù nữa mà!", "Nhột nhột, haha!",
                "Ui da, nhột chết mất!", "Haha, $name chịu thua rồi!")
            PetAction.WAKE -> listOf("$name dậy rồi nè!", "Ưm… chào bạn, $name tỉnh rồi.")
            else -> return null
        }.filter { it != lastLine }
        val line = choices[random.nextInt(choices.size)]
        lastSpokenAtMs = nowMs
        lastLine = line
        return line
    }

    companion object {
        const val DEFAULT_COOLDOWN_MS = 0L
    }
}
