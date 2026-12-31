package com.pyincc.pet.petlife

import java.util.Random

/**
 * Động tác lẻ khi Pet đứng chờ ở Home (chủ dự án 14/12/2026: "ngoài các group action, nên cho mèo
 * thêm các action lẻ"). Pet làm một động tác nhỏ, không nói, cứ 18–35 giây một lần, không lặp 2
 * động tác gần nhất. Chỉ dùng clip có thật trong GLB. Không dời giờ ngủ: 5 phút không chạm vẫn ngủ.
 */
class HomeIdleActions(private val random: Random = Random()) {
    private val recent = ArrayDeque<PetAnimation>()

    fun next(): PetAnimation {
        val choices = POOL.filter { it !in recent }
        val pick = choices[random.nextInt(choices.size)]
        recent.addLast(pick)
        // 31/12/2026: kho động tác lớn hơn nên không lặp 4 động tác gần nhất (trước là 2).
        while (recent.size > 4) recent.removeFirst()
        return pick
    }

    fun delayMs(): Long = MIN_DELAY_MS + random.nextInt((MAX_DELAY_MS - MIN_DELAY_MS).toInt()).toLong()

    companion object {
        const val MIN_DELAY_MS = 18_000L
        const val MAX_DELAY_MS = 35_000L

        /** ANGRY = clip RaiseHand (vươn vai), PLAYFUL = Hello, HAPPY = Laugh. */
        val POOL = listOf(
            PetAnimation.SITTING, PetAnimation.THINKING, PetAnimation.HAPPY,
            PetAnimation.EATING, PetAnimation.CLAPPING, PetAnimation.PLAYFUL,
            PetAnimation.ANGRY, PetAnimation.THANKING, PetAnimation.LYING, PetAnimation.STANDING,
            // 31/12/2026 (chủ dự án thử UAT-1: "có ít action quá"): lúc tự chơi chỉ dùng 10 trong 26 clip. Thêm các clip
            // vui có sẵn (nhảy, ballet, đi qua lại, vươn vai, nhún nhạc). Không thêm khóc, dỗi, xin lỗi vì đó là phản ứng có lý do.
            PetAnimation.DANCING, PetAnimation.BALLET, PetAnimation.WALKING_AROUND, PetAnimation.STRETCHING, PetAnimation.GROOVING,
        )
    }
}
