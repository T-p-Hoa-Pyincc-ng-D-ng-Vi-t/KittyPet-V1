package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation
import java.util.Random

/**
 * Chạm Pet 2 lần liền ngoài Home thì Pet tự làm một động tác ngẫu nhiên (chủ dự án 31/12/2026: "thêm action nữa chạm
 * vào pet 2 lần pet sẽ tự khởi động action ngẫu nhiên").
 * - Chạm đầu vẫn phản ứng ngay như cũ (quy tắc 22/12: chạm là ngắt ngay, không chờ).
 * - Chạm thứ hai trong [WINDOW_MS] là chạm 2 lần: Pet đổi ngay sang một động tác vui, không trùng lần trước.
 * - Chạm thứ ba tính lại từ đầu (không thành chuỗi 2 lần liên tiếp).
 */
class OuthomeDoubleTap(private val random: Random = Random()) {
    private var lastTapMs = 0L
    private var lastPick: PetAnimation? = null

    /** Ghi nhận một chạm; trả về true nếu đây là chạm thứ hai của cú chạm 2 lần. */
    fun onTap(nowMs: Long): Boolean {
        val second = lastTapMs > 0L && nowMs >= lastTapMs && nowMs - lastTapMs <= WINDOW_MS
        lastTapMs = if (second) 0L else nowMs
        return second
    }

    /** Động tác ngẫu nhiên, không trùng lần chạm 2 lần trước. */
    fun pick(): PetAnimation {
        val choices = ACTIONS.filter { it != lastPick }
        return choices[random.nextInt(choices.size)].also { lastPick = it }
    }

    companion object {
        /** Khoảng cách tối đa giữa hai chạm để tính là chạm 2 lần (gần như mặc định của Android, 300 ms). */
        const val WINDOW_MS = 350L

        /** Động tác dễ thấy, vui; không có đứng, ngồi, nằm (nhìn như không phản ứng) và không có giận. */
        val ACTIONS = listOf(
            PetAnimation.HAPPY, PetAnimation.PLAYFUL, PetAnimation.CLAPPING, PetAnimation.EATING,
            PetAnimation.THANKING, PetAnimation.DANCING, PetAnimation.BALLET, PetAnimation.STRETCHING,
            PetAnimation.GROOVING,
        )
    }
}
