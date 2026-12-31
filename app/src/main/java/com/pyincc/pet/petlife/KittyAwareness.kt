package com.pyincc.pet.petlife

import com.pyincc.pet.learning.KittyMemory

/**
 * Chạm, nhận thức và lời chào của bản iPhone 0.5.6 (ios/KittyPet/PetController.swift), đưa sang Android 26/12/2026.
 * Chỉ là quy tắc chọn động tác và câu nói; thân Pet vẫn chạy qua HomePetBehaviorController như mọi động tác khác.
 */
data class KittyBeat(val move: KittyMove, val line: String, val address: Boolean = true, val log: String = "")

/** Chạm Pet theo chỗ chạm và cách chạm (chủ dự án 22/12/2026: "thêm các cảm xúc khi chạm vào pet"). */
class KittyTouchPolicy(private val random: java.util.Random = java.util.Random()) {
    private val taps = ArrayDeque<Long>()
    private var upsetUntil = 0L
    private val lastPick = mutableMapOf<String, Int>()

    private fun <T> pick(key: String, options: List<T>): T {
        if (options.size <= 1) return options[0]
        val choices = options.indices.filter { it != lastPick[key] }
        val index = choices[random.nextInt(choices.size)]
        lastPick[key] = index
        return options[index]
    }

    /**
     * Một lần chạm. [height]: độ cao chỗ chạm trên Pet (0 = chân, 1 = đỉnh đầu), null = không rõ.
     * null trả về = chạm thêm lúc đang giận, chưa làm gì (chạm tới lần 10 thì khóc).
     */
    fun tap(nowMs: Long, height: Double?, sleeping: Boolean, name: String): KittyBeat? {
        while (taps.isNotEmpty() && nowMs - taps.first() >= 8_000L) taps.removeFirst()
        taps.addLast(nowMs)
        if (sleeping) return KittyBeat(KittyMove.HELLO, pick("wake", listOf("Ơ… Sen gọi $name hả?", "Oáp… $name dậy rồi nè!")), log = "touch region=sleep")
        if (taps.size >= 10) {
            taps.clear()
            upsetUntil = nowMs + 25_000L
            return KittyBeat(KittyMove.CRY, pick("tapcry", listOf("Huhu, Sen bắt nạt $name…", "Oa oa, chọc tớ hoài, tớ khóc đây nè!")), log = "touch streak=10")
        }
        if (taps.size == 6) {
            upsetUntil = nowMs + 25_000L
            return KittyBeat(KittyMove.ANGRY, pick("tapangry", listOf("Hứ! Sen chọc $name hoài, $name giận rồi đó!", "Hừm! Đủ rồi nha Sen!")), log = "touch streak=6")
        }
        if (taps.size > 6) return null
        if (nowMs < upsetUntil && taps.size <= 2) {
            upsetUntil = 0L
            return KittyBeat(KittyMove.THANKS, pick("makeup", listOf("Thôi, $name hết giận rồi. Thương Sen!", "Hứ… thôi được rồi, làm hòa nha Sen!")), log = "touch makeup")
        }
        val region = region(height)
        val choices: List<Pair<KittyMove, List<String>>> = when (region) {
            "head" -> listOf(KittyMove.THANKS to listOf("Sen xoa đầu tớ hả, thích quá!", "Gừ gừ… êm ghê!"),
                KittyMove.LAUGH to listOf("Hi hi, xoa nữa đi Sen!", "Đầu tớ mềm không Sen?"))
            "belly" -> listOf(KittyMove.LAUGH to listOf("Á, nhột bụng!", "Hi hi, đừng cù bụng tớ mà!"), KittyMove.CLAP to listOf("Bụng tớ tròn vo nè!"))
            "feet" -> listOf(KittyMove.GROOVE to listOf("Ui, chân tớ! Nhún nhún nè!"), KittyMove.STRETCH to listOf("Chân tớ hơi mỏi, duỗi chút nha."))
            else -> listOf(KittyMove.HELLO to listOf("Hi Sen!", "$name đây nè!"), KittyMove.LAUGH to listOf("Hi hi, nhột quá!"),
                KittyMove.CLAP to listOf("Yeah! Vui quá!"), KittyMove.DANCE to listOf("Nhảy với $name không Sen?"), KittyMove.THANKS to listOf("Thương Sen ghê!"))
        }
        val choice = pick("tap$region", choices)
        return KittyBeat(choice.first, pick("tapline$region${choice.first.id}", choice.second), log = "touch region=$region action=${choice.first.id}")
    }

    fun longPress(name: String): KittyBeat = KittyBeat(KittyMove.LAUGH, pick("tickle", listOf("Nhột quá, hi hi hi!", "Á á, Sen đừng cù tớ mà!")))

    companion object {
        fun region(height: Double?): String = when {
            height == null -> "any"
            height >= 0.5 -> "head"
            height >= 0.18 -> "belly"
            else -> "feet"
        }

        /** Trang 3D gửi độ cao chỗ chạm ("0.62") cùng sự kiện tapped; chuỗi trống hay lạ thì không rõ. */
        fun parseHeight(payload: String?): Double? = payload?.trim()?.toDoubleOrNull()?.takeIf { it in 0.0..1.2 }
    }
}

/** Kitty để ý xung quanh khi rảnh (23/12/2026: "tích hợp thêm một số action biểu cảm nữa để kitty có thể nhận thức"). */
class KittyAwareness(private val random: java.util.Random = java.util.Random()) {
    private var lastBatteryTalkMs = Long.MIN_VALUE
    private var lastBoredMs = Long.MIN_VALUE
    private var lastShakeMs = Long.MIN_VALUE
    private var wasCharging: Boolean? = null
    private val lastPick = mutableMapOf<String, Int>()

    private fun pick(key: String, options: List<String>): String {
        if (options.size <= 1) return options[0]
        val choices = options.indices.filter { it != lastPick[key] }
        val index = choices[random.nextInt(choices.size)]
        lastPick[key] = index
        return options[index]
    }

    /**
     * [batteryPercent] 0–100 hoặc null khi không đọc được; [yawnDoneToday]: hôm nay đã ngáp chưa (app lưu theo ngày);
     * [autoPlay]: Sen bật "Tự chơi". Trả về biểu cảm nên làm, hoặc null.
     */
    fun check(nowMs: Long, hour: Int, charging: Boolean?, batteryPercent: Int?, yawnDoneToday: Boolean,
              lastUserAtMs: Long, autoPlay: Boolean, name: String): KittyBeat? {
        if (charging != null) {
            val was = wasCharging
            wasCharging = charging
            if (was == false && charging) return KittyBeat(KittyMove.THANKS, "Cảm ơn Sen cắm sạc, $name khỏe lại rồi nè!", log = "aware kind=charging")
        }
        if (charging == false && batteryPercent != null && batteryPercent in 0..19 &&
            (lastBatteryTalkMs == Long.MIN_VALUE || nowMs - lastBatteryTalkMs > 30 * 60_000L)) {
            lastBatteryTalkMs = nowMs
            return KittyBeat(KittyMove.TIRED, pick("tired", KittyMove.TIRED.lines(name)), log = "aware kind=battery")
        }
        if (hour in 21..22 && !yawnDoneToday) return KittyBeat(KittyMove.YAWN, pick("yawn", KittyMove.YAWN.lines(name)), log = "aware kind=late")
        if (autoPlay && nowMs - lastUserAtMs > 240_000L && (lastBoredMs == Long.MIN_VALUE || nowMs - lastBoredMs > 15 * 60_000L)) {
            lastBoredMs = nowMs
            return KittyBeat(KittyMove.BORED, pick("bored", KittyMove.BORED.lines(name)), log = "aware kind=bored")
        }
        return null
    }

    /** Lắc máy mạnh: chóng mặt, mỗi 8 giây tối đa một lần. */
    fun shaken(nowMs: Long, name: String): KittyBeat? {
        if (lastShakeMs != Long.MIN_VALUE && nowMs - lastShakeMs <= 8_000L) return null
        lastShakeMs = nowMs
        return KittyBeat(KittyMove.DIZZY, pick("dizzy", KittyMove.DIZZY.lines(name)), log = "aware kind=shake")
    }

    /** Sen quay lại sau hơn 3 tiếng (ngoài giờ ngủ): Kitty mừng rỡ chào. */
    fun welcomeBack(nowMs: Long, lastSeenMs: Long, sleepHour: Boolean, name: String): KittyBeat? {
        if (lastSeenMs <= 0 || nowMs - lastSeenMs <= 3 * 3_600_000L || sleepHour) return null
        val hours = ((nowMs - lastSeenMs) / 3_600_000L).toInt()
        val line = if (hours >= 24) "Sen đi đâu lâu quá vậy! $name nhớ Sen ghê luôn!"
            else pick("welcome", listOf("Sen về rồi! $name chờ Sen mấy tiếng liền đó!", "A, Sen đây rồi! $name nhớ Sen quá!"))
        return KittyBeat(KittyMove.EXCITED, line, log = "aware kind=welcome hours=$hours")
    }

    companion object {
        /** Lắc: độ lớn gia tốc vượt 2,2g, ba lần trong 1,2 giây (bản iPhone PetShake). */
        const val SHAKE_G = 2.2
        const val SHAKE_HITS = 3
        const val SHAKE_WINDOW_MS = 1_200L
    }
}

/** Đếm cú lắc (gia tốc tính theo g). true = vừa đủ một lần lắc mạnh. */
class KittyShakeCounter {
    private val hits = ArrayDeque<Long>()
    fun sample(nowMs: Long, gx: Double, gy: Double, gz: Double): Boolean {
        if (Math.sqrt(gx * gx + gy * gy + gz * gz) <= KittyAwareness.SHAKE_G) return false
        while (hits.isNotEmpty() && nowMs - hits.first() >= KittyAwareness.SHAKE_WINDOW_MS) hits.removeFirst()
        hits.addLast(nowMs)
        if (hits.size < KittyAwareness.SHAKE_HITS) return false
        hits.clear()
        return true
    }
}

/** Lời chào lần đầu sau khi cài và lời chào từ trí nhớ (bản iPhone intro() và learnedGreeting()). */
object KittyGreeting {
    fun introLine(name: String): String =
        "Chào bạn, mình là $name! Từ nay mình sẽ là người bạn AI của bạn, chúng mình sẽ cùng học, chơi, giải trí và làm việc cùng nhau. " +
            "Mình xin giới thiệu, mình là $name. Bạn muốn mình gọi bạn thế nào nè? Gọi tên bạn, Boss, Sen hay Công chúa đều được. " +
            "Bạn là nam hay nữ, năm nay bao nhiêu tuổi?"

    /**
     * Chủ trả lời lời chào lần đầu. [asksLeft] là số lần còn được hỏi (bắt đầu 2). null = câu không phải câu trả lời
     * (câu hỏi, hay câu gọi Kitty), Kitty trả lời như thường. Trả về câu Kitty đáp và số lần còn hỏi.
     */
    fun answer(text: String, asksLeft: Int, address: KittyAddress, name: String): Pair<KittyBeat, Int>? {
        val n = com.pyincc.pet.voice.KittyText.normalize(text)
        if (text.contains('?') || n.split(' ').any { it == "kitty" || it == com.pyincc.pet.voice.KittyText.normalize(name) }) return null
        val parsed = KittyAddress.parseIntro(text)
        if (parsed.isEmpty) return null
        var left = asksLeft - 1
        parsed.call?.let(address::setCall)
        if (parsed.gender != KittyAddress.Gender.UNKNOWN) address.setGender(parsed.gender)
        parsed.age?.let { address.setAge(it) }
        val who = address.who
        var line: String
        if (address.call.isEmpty()) {
            line = "$name nhớ rồi nha. Thế mình gọi bạn là gì nè?"
        } else {
            line = if (parsed.call != null) "Rất vui được làm quen với $who! Từ giờ $name sẽ gọi là $who nha." else "$name nhớ rồi nha $who!"
            val missing = mutableListOf<String>()
            if (address.gender == KittyAddress.Gender.UNKNOWN) missing += "là nam hay nữ"
            if (address.age == null) missing += "bao nhiêu tuổi"
            if (missing.isNotEmpty() && left > 0) line += " Còn $who ${missing.joinToString(", ")} nè?"
            else { left = 0; line += " Muốn đổi cách gọi thì cứ nói \"gọi tớ là …\" hoặc vào Cài đặt nha." }
        }
        if (left == 0 && address.call.isEmpty()) line = "$name gọi là bạn trước nha. Muốn đổi thì cứ nói \"gọi tớ là …\" hoặc vào Cài đặt."
        return KittyBeat(KittyMove.CLAP, line, address = false, log = "intro answered") to left
    }

    /** Câu chào từ trí nhớ, lần mở đầu tiên trong ngày: mốc ngày chơi cùng, câu Sen dạy, hôm qua buồn, giờ này hay buồn. */
    fun learned(memory: KittyMemory, name: String): KittyBeat? {
        val days = memory.daysTogether
        if (days in listOf(3, 7, 14, 30, 100, 365)) {
            return KittyBeat(KittyMove.EXCITED, "Hôm nay là ngày thứ $days mình chơi cùng nhau đó Sen! $name giờ là ${memory.bondName} của Sen rồi.", log = "bond days=$days")
        }
        memory.greeting?.let { return KittyBeat(KittyMove.HELLO, it, address = false, log = "greeting used=taught") }
        if (memory.sadYesterday()) return KittyBeat(KittyMove.THANKS, "Hôm qua Sen có vẻ buồn. Hôm nay Sen thấy đỡ hơn chưa? $name ở đây với Sen nè.")
        if (memory.usuallySad()) return KittyBeat(KittyMove.THANKS, "Giờ này Sen hay mệt lắm, $name ở đây cùng Sen nha.")
        return null
    }

    /** Đoạn giới thiệu ngắn (offline) khi Sen nghe nhạc từ app khác (Android không cho app khác đọc tên bài). */
    fun musicIntro(name: String, random: java.util.Random = java.util.Random()): String =
        listOf("Sen đang nghe nhạc hả? Nhạc vui ghê, $name nhún theo nè!", "Có nhạc kìa! $name lắc lư một chút cho Sen xem nha.")[random.nextInt(2)]
}
