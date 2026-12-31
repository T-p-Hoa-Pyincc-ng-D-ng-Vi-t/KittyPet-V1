package com.pyincc.pet.voice

import com.pyincc.pet.localization.UiLanguage
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Tiny on-device dialogue layer for common Pet phrases. It needs no API key,
 * network, model credit or provider entitlement. Cloud AI is an optional
 * enhancement, never the only way the Pet can answer.
 */
class PetLocalDialogue internal constructor(
    private val petName: () -> String = { "Kitty béo" },
    private val matcher: LocalIntentMatcher = LocalIntentMatcher(),
    private val language: () -> UiLanguage = { UiLanguage.VIETNAMESE },
    private val translate: (String) -> String = { it },
    /** Điều Sen đã dạy và xác nhận. */
    private val knowledge: () -> List<com.pyincc.pet.learning.LearnedItem> = { emptyList() },
    private val recall: com.pyincc.pet.learning.LearnedRecall = com.pyincc.pet.learning.LearnedRecall(),
) {
    /** Chỉ mục bài đã học, dựng lại khi danh sách bài đổi (Bước 4, 18/12/2026). */
    private var index: com.pyincc.pet.learning.LearnedIndex? = null
    private var indexedItems: List<com.pyincc.pet.learning.LearnedItem>? = null
    private fun searchable(text: String, items: List<com.pyincc.pet.learning.LearnedItem>): List<com.pyincc.pet.learning.LearnedItem> {
        if (items.size <= com.pyincc.pet.learning.LearnedIndex.SCAN_LIMIT) return items
        if (indexedItems != items) { index = com.pyincc.pet.learning.LearnedIndex(items); indexedItems = items }
        return index!!.candidates(text)
    }

    private fun learnedReply(text: String, strongOnly: Boolean): String? {
        val all = runCatching { knowledge() }.getOrDefault(emptyList())
        if (all.isEmpty()) return null
        val items = searchable(text, all)
        if (items.isEmpty()) return null
        val match = (if (strongOnly) recall.strongMatch(text, items) else recall.bestMatch(text, items)) ?: return null
        return if (language() == UiLanguage.VIETNAMESE) "Tớ đã học: ${match.answer}" else match.answer
    }

    private fun name() = petName().trim().ifBlank { "Kitty béo" }
    private val random = java.util.Random()
    /** Câu trả lời có nhiều cách nói: chọn ngẫu nhiên, không lặp câu vừa nói cho cùng ý. */
    private val lastPick = mutableMapOf<LocalIntent, Int>()
    private fun pick(intent: LocalIntent, options: List<String>): String {
        if (options.size == 1) return options[0]
        val previous = lastPick[intent]
        val choices = options.indices.filter { it != previous }
        val index = choices[random.nextInt(choices.size)]
        lastPick[intent] = index
        return options[index]
    }
    private fun say(key: String): String = translate(key).replace("{pet}", name())

    fun gesture(text: String): com.pyincc.pet.petlife.PetAnimation? {
        if (language() == UiLanguage.ENGLISH) return when {
            text.contains("clap", true) -> com.pyincc.pet.petlife.PetAnimation.CLAPPING
            text.contains("sorry", true) -> com.pyincc.pet.petlife.PetAnimation.APOLOGIZING
            text.contains("thank you", true) -> com.pyincc.pet.petlife.PetAnimation.THANKING
            else -> null
        }
        if (language() == UiLanguage.CHINESE_SIMPLIFIED) return when {
            "鼓掌" in text -> com.pyincc.pet.petlife.PetAnimation.CLAPPING
            "对不起" in text -> com.pyincc.pet.petlife.PetAnimation.APOLOGIZING
            "谢谢" in text -> com.pyincc.pet.petlife.PetAnimation.THANKING
            else -> null
        }
        val value = matcher.normalize(text)
        return when {
            "vo tay" in value || "hoan ho" in value -> com.pyincc.pet.petlife.PetAnimation.CLAPPING
            "xin loi" in value -> com.pyincc.pet.petlife.PetAnimation.APOLOGIZING
            "cam on" in value -> com.pyincc.pet.petlife.PetAnimation.THANKING
            "suy nghi" in value -> com.pyincc.pet.petlife.PetAnimation.THINKING
            // 14/12/2026: nhảy, múa, hát thì Pet làm động tác vui; khen thì Pet cười.
            listOf(" nhay ", " mua di ", " hat di ", " hat bai ").any { it in " $value " } -> com.pyincc.pet.petlife.PetAnimation.PLAYFUL
            listOf(" gioi qua ", " de thuong ", " dang yeu ").any { it in " $value " } -> com.pyincc.pet.petlife.PetAnimation.HAPPY
            listOf(" an gi ", " doi bung ").any { it in " $value " } -> com.pyincc.pet.petlife.PetAnimation.EATING
            else -> null
        }
    }

    fun reply(text: String): String? {
        if (language() != UiLanguage.VIETNAMESE) {
            val gestureReply = when (gesture(text)) {
                com.pyincc.pet.petlife.PetAnimation.CLAPPING -> "dialogue.CLAPPING"
                com.pyincc.pet.petlife.PetAnimation.APOLOGIZING -> "dialogue.APOLOGIZING"
                com.pyincc.pet.petlife.PetAnimation.THANKING -> "dialogue.THANKING_GESTURE"
                else -> null
            }
            if (gestureReply != null) return say(gestureReply)
            learnedReply(text, strongOnly = true)?.let { return it }
            return matcher.match(text, language())?.let { intent ->
                when (intent) {
                    LocalIntent.TIME -> say("dialogue.TIME").replace("{time}", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                    LocalIntent.DATE -> say("dialogue.DATE").replace("{date}", LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                    else -> say("dialogue.${intent.name}")
                }
            } ?: learnedReply(text, strongOnly = false)
        }
        val normalized = matcher.normalize(text)
        if (normalized.isBlank()) return null

        when (gesture(text)) {
            com.pyincc.pet.petlife.PetAnimation.CLAPPING -> return "${name()} vỗ tay cùng Sen nào!"
            com.pyincc.pet.petlife.PetAnimation.APOLOGIZING -> return "${name()} xin lỗi Sen nhé."
            com.pyincc.pet.petlife.PetAnimation.THANKING -> return "${name()} cảm ơn Sen!"
            com.pyincc.pet.petlife.PetAnimation.THINKING -> return "${name()} đang suy nghĩ một chút nhé."
            else -> Unit
        }
        // Bài đã dạy có tên khớp nguyên văn thì ưu tiên hơn câu trả lời chung.
        learnedReply(text, strongOnly = true)?.let { return it }
        return when (matcher.match(normalized)) {
            LocalIntent.GREETING -> "${name()} đây. Sen gọi tớ hả?"
            LocalIntent.HEALTH -> "${name()} vẫn ổn và đang ở đây với Sen."
            LocalIntent.NAME -> pick(LocalIntent.NAME, listOf(
                "Tớ là ${name()}, Pet của Sen.",
                "Tớ tên là ${name()} nè. Sen nhớ gọi tên tớ nhé!",
                "${name()} đây! Sen muốn đổi tên tớ thì vào Settings nha.",
            ))
            LocalIntent.AGE -> pick(LocalIntent.AGE, listOf(
                "${name()} còn bé lắm, mới ở với Sen thôi.",
                "Tuổi của ${name()} tính bằng số lần Sen chơi với tớ đó!",
            ))
            LocalIntent.LIKES -> pick(LocalIntent.LIKES, listOf(
                "${name()} thích được vuốt ve, được ăn và được Sen nói chuyện cùng.",
                "Tớ thích cá, thích ngủ và thích nhất là chơi với Sen.",
            ))
            // 31/12/2026: Sen dạy Pet bằng lời nói ngay trong Home.
            LocalIntent.ABILITY -> "${name()} biết chào, vỗ tay, ăn, ngủ, nhảy, hát, nghe Sen nói và trả lời câu ngắn. Sen dạy thêm: nói \"khi tớ nói … thì Kitty nói …\" nhé."
            LocalIntent.JOKE -> pick(LocalIntent.JOKE, listOf(
                "Vì sao mèo không chơi bài? Vì sợ gặp con… chó! Hi hi.",
                "Hôm qua ${name()} đuổi theo cái đuôi cả buổi, mà nó cứ chạy theo tớ hoài.",
                "Mèo đi học môn gì giỏi nhất? Môn ngủ trưa đó Sen!",
            ))
            LocalIntent.PRAISE -> pick(LocalIntent.PRAISE, listOf(
                "Hì hì, ${name()} ngại quá. Cảm ơn Sen nha!",
                "Sen khen là ${name()} vui cả ngày luôn!",
            ))
            LocalIntent.BORED -> pick(LocalIntent.BORED, listOf(
                "Chán thì chơi với ${name()} nè. Sen chạm tớ thử xem!",
                "Sen bảo tớ kể chuyện cười đi, ${name()} có vài chuyện vui lắm.",
            ))
            LocalIntent.GOOD_MORNING -> pick(LocalIntent.GOOD_MORNING, listOf(
                "Chào buổi sáng Sen! ${name()} dậy rồi nè.",
                "Sáng rồi! Chúc Sen một ngày thật vui nha.",
            ))
            LocalIntent.GOOD_NIGHT -> pick(LocalIntent.GOOD_NIGHT, listOf(
                "Chúc Sen ngủ ngon. ${name()} cũng đi ngủ đây.",
                "Ngủ ngon nha Sen. Mai gặp lại tớ nhé!",
            ))
            LocalIntent.MEOW -> pick(LocalIntent.MEOW, listOf("Meo meo!", "Meo… meo meo!", "Meooo, ${name()} nghe nè."))
            LocalIntent.DANCE -> pick(LocalIntent.DANCE, listOf(
                "${name()} nhảy cho Sen xem nè!",
                "Lắc lư nào! Sen nhảy cùng tớ đi.",
            ))
            LocalIntent.SING -> pick(LocalIntent.SING, listOf(
                "Meo meo meo, rửa mặt như mèo… ${name()} chỉ thuộc nhiêu đó thôi!",
                "La la la… ${name()} hát chưa hay, Sen đừng cười nha.",
            ))
            LocalIntent.STATUS -> "Khi Sen chưa cho ra ngoài, tớ ở phòng Home. Khi Sen cho ra ngoài, tớ chơi trên màn hình điện thoại, bên ngoài Home."
            LocalIntent.TIME -> "Bây giờ là ${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))}."
            LocalIntent.DATE -> "Hôm nay là ${LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}."
            LocalIntent.VOICE_HELP -> "Bật giọng thì ${name()} đọc câu trả lời thành tiếng. Tắt giọng thì tớ trả lời bằng chữ; Sen bấm nút bàn phím để nhắn chữ, hoặc bấm giữ nút Mic để nói."
            LocalIntent.PRESENCE_HELP -> "Cho Pet ra ngoài thì ${name()} chơi trên màn hình điện thoại, bên ngoài Home. Gọi về thì tớ về phòng Home."
            LocalIntent.PERMISSION_HELP -> "Mic cần quyền ghi âm; cho Pet ra ngoài cần quyền hiện trên ứng dụng khác. Sen bật trong Cài đặt nhé."
            LocalIntent.HOME_HELP -> "Home là phòng của ${name()}, nơi tớ chơi với Sen. Sen đổi phòng, đồ trang trí và bộ lông của tớ trong hộp Trang trí."
            LocalIntent.TEACH_HELP -> "Sen dạy ${name()} ngay lúc trò chuyện nha: nói \"khi tớ nói … thì Kitty nói …\"."
            LocalIntent.WORK_LATER -> "${name()} chưa giúp Sen làm việc được, giờ tớ chơi và trò chuyện với Sen ở Home thôi."
            LocalIntent.CARE -> "Sen chạm hoặc vuốt ${name()} nhé, tớ thích lắm."
            LocalIntent.FOOD -> if (listOf(" an chua ", " an com chua ", " an no chua ", " doi chua ").any { it in " $normalized " })
                pick(LocalIntent.FOOD, listOf(
                    "${name()} ăn cá rồi, no căng bụng luôn! Còn Sen ăn chưa?",
                    "Tớ ăn rồi nè. Sen nhớ ăn cơm đúng bữa nha!",
                ))
            else "${name()} thích ăn cá lắm! Sen bảo tớ ăn đi là tớ ăn ngay."
            LocalIntent.PLAY -> "Chạm vào ${name()} để chơi; giữ lâu thì tớ có thể phản ứng nhột."
            LocalIntent.SLEEP -> "Từ 23:00 đến 06:00 là giờ ${name()} đi ngủ. Sen chạm thì tớ dậy chơi, một lúc không ai chạm thì tớ ngủ lại."
            LocalIntent.EMOTIONAL_SUPPORT -> "Nếu Sen đang buồn hoặc mệt, mình nghỉ một chút nhé. ${name()} vẫn ở đây."
            LocalIntent.THANKS -> "Không có gì. ${name()} thích được Sen nói chuyện cùng."
            LocalIntent.AFFECTION -> "${name()} biết rồi. Lại đây với Sen nào."
            LocalIntent.HEARING -> "Có. Sen bấm giữ nút Mic rồi nói, buông tay là tớ trả lời."
            LocalIntent.OPEN_APP -> "Tớ chưa mở được ứng dụng khác. Sen mở ứng dụng đó giúp tớ nhé."
            null -> learnedReply(text, strongOnly = false)
        }
    }

    /** Honest local answer when no keyword/API/provider can answer the sentence. */
    fun fallback(text: String): String {
        if (language() != UiLanguage.VIETNAMESE) {
            return say(if (text.isBlank()) "dialogue.EMPTY" else "dialogue.UNKNOWN")
        }
        val normalized = matcher.normalize(text)
        if (normalized.isBlank()) return "Sen nói thêm một chút nhé, tớ đang nghe đây."
        // 31/12/2026: chưa biết thì chỉ Sen cách dạy bằng lời nói.
        return "${name()} chưa biết câu này. Sen dạy tớ nha: nói \"khi tớ nói … thì Kitty nói …\"."
    }
}
