package com.pyincc.pet.presence

import com.pyincc.pet.petlife.PetAnimation
import java.util.Random

/**
 * Pet ngoài Home (Outhome) — quyết định chủ dự án 08/12/2026, đổi mốc ngày 17/12/2026
 * ("fix còn 15 phút..sau 10 phút còn 5 phút pet ngủ có tương tác thì bắt đầu lại"):
 * - Vừa ra ngoài: chạy một nhóm 3 động tác vui (vỗ tay, giơ hai tay vươn vai, Hello…), chọn ngẫu nhiên
 *   trong các nhóm, không trùng nhóm lần ra ngoài trước.
 * - 10 phút không tương tác → Pet ngủ.
 * - Ngủ thêm 5 phút vẫn không tương tác → về Home và tắt (tổng 15 phút).
 * - Giờ ngủ 23:00–06:00: Pet ngủ; có tương tác thì hoạt động lại, 5 phút không tương tác thì ngủ lại.
 * - Có tương tác → tính lại từ đầu; chạm lúc Pet đang ngủ → Pet thức dậy.
 * - Tắt màn hình → tắt ngay (không chạy nền).
 * Không dùng chung lượt routine trong ngày của Home.
 */
class OuthomeSession(
    private val awakeIdleMs: Long = AWAKE_IDLE_MS,
    private val sleepIdleMs: Long = SLEEP_IDLE_MS,
    private val nightAwakeIdleMs: Long = NIGHT_AWAKE_IDLE_MS,
    private val random: Random = Random(),
) {
    enum class Decision { KEEP, FALL_ASLEEP, GO_HOME, OFF_NOW }

    private var lastInteractionMs = 0L
    private var asleepSinceMs = 0L
    private val recent = ArrayDeque<PetAnimation>()
    var finished = false
        private set
    var asleep = false
        private set
    /** Tăng mỗi lần người dùng chạm; chuỗi động tác ra ngoài dừng khi người dùng chạm. */
    var interactions = 0
        private set

    fun start(nowMs: Long) {
        lastInteractionMs = nowMs
        finished = false
        asleep = false
    }

    /** Ghi nhận tương tác. Trả về true nếu lần chạm này đánh thức Pet đang ngủ. */
    fun onUserInteraction(nowMs: Long): Boolean {
        if (finished) return false
        lastInteractionMs = nowMs
        interactions++
        if (!asleep) return false
        asleep = false
        return true
    }

    /** [night] = đang trong giờ ngủ 23:00–06:00: Pet thức ngắn hơn rồi ngủ lại. */
    fun tick(nowMs: Long, night: Boolean = false): Decision {
        if (finished) return Decision.KEEP
        if (!asleep) {
            if (nowMs - lastInteractionMs >= (if (night) nightAwakeIdleMs else awakeIdleMs)) {
                asleep = true
                asleepSinceMs = nowMs
                return Decision.FALL_ASLEEP
            }
            return Decision.KEEP
        }
        if (nowMs - asleepSinceMs >= sleepIdleMs) {
            finished = true
            return Decision.GO_HOME
        }
        return Decision.KEEP
    }

    fun onScreenOff(): Decision {
        finished = true
        return Decision.OFF_NOW
    }

    /**
     * Tư thế/hành động tiếp theo (31/12/2026, nhịp tự nhiên): mèo nghỉ nhiều hơn là diễn. Khoảng 4 lượt thì 4 lượt
     * nghỉ (đứng, ngồi, nằm, nghĩ) xen giữa động tác vui; không trùng 4 lần gần nhất, để một điệu nhảy không lặp lại sớm.
     */
    fun nextPose(): PetAnimation {
        val pool = if (random.nextFloat() < REST_CHANCE) REST_POSES else ACTIVE_POSES
        val choices = pool.filter { it !in recent }.ifEmpty { POSES.filter { it !in recent } }
        val pick = choices[random.nextInt(choices.size)]
        recent.addLast(pick)
        while (recent.size > RECENT_WINDOW) recent.removeFirst()
        return pick
    }

    /**
     * Chờ bao lâu tới lượt tự chọn kế tiếp, tính sau khi lượt trước xong (31/12/2026: "tính toán xem toàn bộ action và
     * voice thật tự nhiên"): vừa ngồi/nằm nghỉ thì nghỉ lâu, vừa đi hay vừa làm động tác vui thì chỉ đứng thở một chút.
     */
    fun pauseAfter(move: OuthomeMove?): Long = when {
        move is OuthomeMove.Pose && move.animation in REST_POSES -> REST_PAUSE_MS + random.nextInt(REST_PAUSE_SPREAD_MS)
        else -> ACTIVE_PAUSE_MS + random.nextInt(ACTIVE_PAUSE_SPREAD_MS)
    }.toLong()

    /**
     * Sau nhóm động tác lúc vừa ra ngoài, mỗi lượt Pet tự chọn ngẫu nhiên (chủ dự án 20/12/2026: "nó chỉ action group
     * (ở lần đầu out) còn lại random, pet có thể đi lang thang"): đi vài bước ngang hoặc một động tác lẻ.
     * Không đi hai lượt liền, để giữa hai lần đi luôn có một động tác.
     */
    fun nextMove(): OuthomeMove {
        if (!walkedLast && random.nextFloat() < WALK_CHANCE) {
            walkedLast = true
            return OuthomeMove.Walk
        }
        walkedLast = false
        return OuthomeMove.Pose(nextPose())
    }

    private var walkedLast = false

    /** Chọn nhóm động tác khi ra ngoài, khác nhóm lần trước. */
    fun entranceGroup(previous: Int?): Int {
        val choices = ENTRANCE_GROUPS.indices.filter { it != previous }
        return choices[random.nextInt(choices.size)]
    }

    companion object {
        const val AWAKE_IDLE_MS = 10L * 60L * 1000L
        const val SLEEP_IDLE_MS = 5L * 60L * 1000L
        const val NIGHT_AWAKE_IDLE_MS = 5L * 60L * 1000L
        /** Khoảng một phần ba lượt là đi lang thang vài bước. */
        const val WALK_CHANCE = 0.35f
        /** Câu Pet đang nói chỉ giữ Pet đứng yên tối đa chừng này; quá thì coi như đã nói xong (máy không báo xong). */
        const val SPEECH_BUSY_CAP_MS = 20_000L

        /** Tư thế nghỉ: Pet giữ một lúc như mèo thật. */
        val REST_POSES = listOf(PetAnimation.STANDING, PetAnimation.SITTING, PetAnimation.LYING, PetAnimation.THINKING)

        /** Động tác vui, chạy một lần rồi đứng lại. */
        val ACTIVE_POSES = listOf(
            PetAnimation.HAPPY, PetAnimation.PLAYFUL, PetAnimation.CLAPPING,
            // 14/12/2026: thêm động tác lẻ (ăn, cảm ơn, vươn vai) cho Pet ngoài Home đỡ đơn điệu.
            PetAnimation.EATING, PetAnimation.THANKING, PetAnimation.ANGRY,
            // 31/12/2026 (chủ dự án: "có ít action quá"): thêm clip vui có sẵn. Không dùng WalkBackForth ngoài Home vì
            // clip tự đi trong khung, cửa sổ Pet ngoài Home đã tự dời khi Pet đi lang thang.
            PetAnimation.DANCING, PetAnimation.BALLET, PetAnimation.STRETCHING, PetAnimation.GROOVING,
        )

        /** Hành động nhẹ, dễ thấy: đứng, ngồi, nằm và vài cử chỉ vui. */
        val POSES = REST_POSES + ACTIVE_POSES

        /** Tỉ lệ lượt tự chọn là tư thế nghỉ. */
        const val REST_CHANCE = 0.45f
        const val RECENT_WINDOW = 4
        /** Sau tư thế nghỉ: nghỉ 14–24 giây. */
        const val REST_PAUSE_MS = 14_000
        const val REST_PAUSE_SPREAD_MS = 10_000
        /** Sau khi đi hay làm động tác vui: đứng 5–9 giây rồi mới chọn tiếp. */
        const val ACTIVE_PAUSE_MS = 5_000
        const val ACTIVE_PAUSE_SPREAD_MS = 4_000

        /** Bộ động tác khi ra ngoài = bộ dùng chung với Home khi mở phòng (PetActionGroups.OPENING, 4 bộ). */
        val ENTRANCE_GROUPS: List<List<PetAnimation>> = com.pyincc.pet.petlife.PetActionGroups.OPENING

        /** Thời gian mỗi động tác = độ dài clip đo từ GLB (+ chút đệm), để động tác chạy trọn. */
        fun stepMs(animation: PetAnimation): Long = when (animation) {
            PetAnimation.CLAPPING -> 3_000L
            PetAnimation.ANGRY -> 2_400L
            PetAnimation.PLAYFUL -> 2_800L
            PetAnimation.HAPPY -> 2_200L
            // Clip dài: chờ đúng độ dài một lần chạy (PetAnimationPresentation) để động tác chạy trọn.
            PetAnimation.DANCING, PetAnimation.GROOVING -> 6_000L
            PetAnimation.BALLET -> 7_000L
            PetAnimation.STRETCHING -> 2_400L
            else -> 2_500L
        } + 200L
    }
}

/** Lượt tự chọn của Pet ngoài Home: đi vài bước, hoặc một động tác. */
sealed interface OuthomeMove {
    object Walk : OuthomeMove
    data class Pose(val animation: PetAnimation) : OuthomeMove
}

/** Chọn chỗ trống ngẫu nhiên cho cửa sổ Pet, tránh thanh trạng thái và thanh điều hướng. */
object OuthomePlacement {
    data class Spot(val x: Int, val y: Int)

    fun randomSafeSpot(
        screenW: Int, screenH: Int, petSize: Int,
        topInset: Int, bottomInset: Int, margin: Int,
        random: Random = Random(),
        petHeight: Int = petSize,
    ): Spot {
        val maxX = (screenW - petSize - margin).coerceAtLeast(margin)
        val minY = topInset + margin
        val maxY = (screenH - bottomInset - petHeight - margin).coerceAtLeast(minY)
        val x = margin + random.nextInt((maxX - margin).coerceAtLeast(0) + 1)
        val y = minY + random.nextInt((maxY - minY).coerceAtLeast(0) + 1)
        return Spot(x, y)
    }

    /**
     * Chỗ đứng khi ra ngoài (chủ dự án 14/12/2026: "pet nằm ở góc cao trên top hoặc down"):
     * chỗ người dùng kéo tới lần trước, nếu không có thì góc dưới bên phải.
     */
    fun startSpot(
        saved: Spot?, screenW: Int, screenH: Int, petSize: Int,
        topInset: Int, bottomInset: Int, margin: Int,
        petHeight: Int = petSize,
    ): Spot = saved?.let { clamp(it, screenW, screenH, petSize, topInset, bottomInset, margin, petHeight) }
        ?: Spot((screenW - petSize - margin).coerceAtLeast(margin),
            (screenH - bottomInset - petHeight - margin).coerceAtLeast(topInset + margin))

    /** Giữ cửa sổ Pet trong vùng an toàn của màn hình. */
    fun clamp(
        spot: Spot, screenW: Int, screenH: Int, petSize: Int,
        topInset: Int, bottomInset: Int, margin: Int,
        petHeight: Int = petSize,
    ): Spot {
        val maxX = (screenW - petSize - margin).coerceAtLeast(margin)
        val minY = topInset + margin
        val maxY = (screenH - bottomInset - petHeight - margin).coerceAtLeast(minY)
        return Spot(spot.x.coerceIn(margin, maxX), spot.y.coerceIn(minY, maxY))
    }

    /** Thả Pet sau khi kéo: dạt về mép trên hoặc mép dưới gần hơn, giữ vị trí ngang. */
    fun snapToEdge(
        spot: Spot, screenW: Int, screenH: Int, petSize: Int,
        topInset: Int, bottomInset: Int, margin: Int,
        petHeight: Int = petSize,
    ): Spot {
        val clamped = clamp(spot, screenW, screenH, petSize, topInset, bottomInset, margin, petHeight)
        val minY = topInset + margin
        val maxY = (screenH - bottomInset - petHeight - margin).coerceAtLeast(minY)
        val y = if (clamped.y - minY <= maxY - clamped.y) minY else maxY
        return Spot(clamped.x, y)
    }

    /** Đi vài bước: điểm mới cách điểm cũ không quá [maxStep] px, vẫn trong vùng an toàn. */
    fun stepFrom(
        from: Spot, screenW: Int, screenH: Int, petSize: Int,
        topInset: Int, bottomInset: Int, margin: Int, maxStep: Int,
        random: Random = Random(),
        petHeight: Int = petSize,
        minStep: Int = 0,
    ): Spot {
        val maxX = (screenW - petSize - margin).coerceAtLeast(margin)
        val minY = topInset + margin
        val maxY = (screenH - bottomInset - petHeight - margin).coerceAtLeast(minY)
        var dx = random.nextInt(2 * maxStep + 1) - maxStep
        if (minStep > 0) {
            // 20/12/2026: bước đủ dài để thấy Pet đi; bên nào hết chỗ thì quay sang bên còn chỗ, đi tới sát mép là dừng.
            val x = from.x.coerceIn(margin, maxX)
            val left = x - margin
            val right = maxX - x
            var dir = if (dx < 0) -1 else 1
            val want = kotlin.math.abs(dx).coerceAtLeast(minStep)
            val room = if (dir > 0) right else left
            val other = if (dir > 0) left else right
            if (room < minStep && other > room) dir = -dir
            dx = dir * minOf(want, if (dir > 0) right else left)
        }
        // 14/12/2026: chỉ đi ngang để Pet ở yên mép trên/dưới, không trôi ra giữa màn hình.
        return Spot((from.x + dx).coerceIn(margin, maxX), from.y.coerceIn(minY, maxY))
    }
}

/** Câu Pet nói khi vừa ra ngoài Home (14/12/2026). Ngắn, chạy cùng động tác đầu tiên. */
object OuthomeLines {
    fun entrance(petName: String, random: Random = Random()): String {
        val name = petName.trim().ifBlank { "Kitty béo" }
        val lines = listOf(
            "$name ra ngoài chơi nè!",
            "Yay, $name được ra ngoài rồi!",
            "$name ở đây nè, chạm tớ nhé!",
        )
        return lines[random.nextInt(lines.size)]
    }
}
