package com.pyincc.pet.petlife

import com.pyincc.pet.localization.UiLanguage
import java.time.LocalDate
import java.time.LocalTime
import java.util.Random

/**
 * Câu chào khi mở Home (chủ dự án 21/12/2026): mỗi lần mở Home, Pet luôn nói một câu kèm động tác để người dùng thấy gần gũi.
 * - Lần mở Home đầu tiên trong ngày: câu chủ dự án đưa ("<tên>, chào bạn! Hôm nay bạn muốn <tên> chơi cùng hay tâm sự…").
 * - Các lần sau trong ngày: câu theo buổi (sáng, trưa, chiều, tối), không lặp câu vừa nói. Từ lần thứ 4 trong ngày có thêm
 *   câu "ghé nhiều lần".
 * - Giờ ngủ (23:00–06:00) Pet đang ngủ nên không chào; chạm thì Pet thức như trước.
 * Câu chỉ dùng động tác có clip thật trong bộ 27 động tác cơ bản.
 */
data class HomeGreetingState(val day: String, val opensToday: Int, val lastLineId: String?)

data class HomeGreeting(val id: String, val text: String, val animation: PetAnimation)

object HomeGreetingPolicy {
    private data class Line(val id: String, val animation: PetAnimation, val vi: String, val en: String, val zh: String)

    private val first = Line(
        "first", PetAnimation.PLAYFUL,
        "{name}, chào bạn! Hôm nay bạn muốn {name} chơi cùng hay tâm sự, cho {name} tới trường, hay đi dạo nào? Vui quá!",
        "{name} here, hi! Today do you want {name} to play with you, have a chat, go to school, or take a walk? So exciting!",
        "{name}来啦，你好！今天想让{name}陪你玩、聊聊心事、去学校，还是去散步呢？好开心！",
    )

    private val morning = listOf(
        Line("morning_again", PetAnimation.PLAYFUL,
            "Lại tìm {name} à? Sáng nay mình học bài hay đi dạo nào?",
            "Looking for {name} again? Shall we study or take a walk this morning?",
            "又来找{name}啦？今天早上我们学习还是去散步？"),
        Line("morning_breakfast", PetAnimation.EATING,
            "{name} vừa ăn sáng xong, no căng bụng luôn! Bạn ăn sáng chưa?",
            "{name} just had breakfast, so full! Have you eaten yet?",
            "{name}刚吃完早餐，好饱呀！你吃早餐了吗？"),
    )
    private val noon = listOf(
        Line("noon_sleepy", PetAnimation.ANGRY,
            "Lại tìm {name} à? Trưa rồi, {name} buồn ngủ quá, oaoa…",
            "Looking for {name} again? It's noon, {name} is so sleepy, yawn…",
            "又来找{name}啦？中午了，{name}好困呀，哈欠……"),
        Line("noon_lunch", PetAnimation.EATING,
            "Trưa rồi bạn ăn cơm chưa? {name} ăn no rồi nè!",
            "It's lunchtime, have you eaten? {name} is full already!",
            "中午了，你吃饭了吗？{name}已经吃饱啦！"),
    )
    private val afternoon = listOf(
        Line("afternoon_play", PetAnimation.PLAYFUL,
            "Bạn quay lại rồi! Chiều nay {name} hơi buồn, chơi với {name} nha?",
            "You're back! {name} felt a bit lonely this afternoon, play with me?",
            "你回来啦！下午{name}有点无聊，陪{name}玩好吗？"),
        Line("afternoon_think", PetAnimation.THINKING,
            "{name} đang nghĩ xem chiều nay mình đi dạo đâu ta…",
            "{name} is thinking about where to walk this afternoon…",
            "{name}在想今天下午去哪里散步呢……"),
    )
    private val evening = listOf(
        Line("evening_talk", PetAnimation.HAPPY,
            "Tối rồi, bạn có mệt không? Kể {name} nghe chuyện hôm nay đi.",
            "It's evening, are you tired? Tell {name} about your day.",
            "晚上了，你累不累？跟{name}说说今天的事吧。"),
        Line("evening_wait", PetAnimation.CLAPPING,
            "{name} chờ bạn cả buổi tối nè, vui quá!",
            "{name} waited for you all evening, so happy!",
            "{name}等了你一整晚，好开心！"),
    )
    private val often = listOf(
        Line("often_visit", PetAnimation.CLAPPING,
            "Bạn ghé {name} nhiều quá, {name} vui ghê!",
            "You visit {name} so often, {name} is so happy!",
            "你常来看{name}，{name}好开心！"),
        Line("often_hug", PetAnimation.THANKING,
            "Lại là bạn! {name} cảm ơn bạn đã ghé thăm nha.",
            "It's you again! {name} thanks you for visiting.",
            "又是你！谢谢你来看{name}。"),
    )

    /** Buổi trong ngày cho câu chào lần sau; giờ ngủ trả về rỗng (Pet đang ngủ, không chào). */
    private fun slot(time: LocalTime): List<Line> = when (time.hour) {
        in 6..10 -> morning
        in 11..13 -> noon
        in 14..17 -> afternoon
        in 18..22 -> evening
        else -> emptyList()
    }

    /** Một lần mở Home có Pet thức: tăng số lần mở trong ngày và chọn câu chào. */
    fun next(
        date: LocalDate,
        time: LocalTime,
        previous: HomeGreetingState?,
        petName: String,
        language: UiLanguage = UiLanguage.VIETNAMESE,
        random: Random = Random(),
    ): Pair<HomeGreetingState, HomeGreeting> {
        val day = date.toString()
        val opens = if (previous?.day == day) previous.opensToday + 1 else 1
        val lastId = if (previous?.day == day) previous.lastLineId else null
        val line = if (opens == 1) first else {
            val pool = slot(time).ifEmpty { evening } + if (opens >= 4) often else emptyList()
            val fresh = pool.filter { it.id != lastId }.ifEmpty { pool }
            fresh[random.nextInt(fresh.size)]
        }
        val name = petName.trim().ifBlank { HomePetRoutinePolicy.DEFAULT_PET_NAME }
        val text = when (language) {
            UiLanguage.VIETNAMESE -> line.vi
            UiLanguage.ENGLISH -> line.en
            UiLanguage.CHINESE_SIMPLIFIED -> line.zh
        }.replace("{name}", name)
        return HomeGreetingState(day, opens, line.id) to HomeGreeting(line.id, text, line.animation)
    }
}

/**
 * Câu Pet nói trước khi trả lời (chủ dự án 21/12/2026): lúc Pet chưa biết câu trả lời thì "đang suy nghĩ", lúc trả lời dài thì
 * "giải thích". Pet làm động tác Ngẫm nghĩ trong lúc nói câu này.
 */
object PetThinkingLines {
    /** Câu trả lời dài từ mức này trở lên được coi là giải thích. */
    const val EXPLAIN_MIN_CHARS = 90

    private val thinking = mapOf(
        UiLanguage.VIETNAMESE to listOf(
            "Chờ chút nào, {name} đang kiểm tra thông tin đây, vội vã gì…",
            "Để {name} nghĩ xem nào… ừm…",
            "Khoan khoan, {name} lục lại trí nhớ chút nha…",
        ),
        UiLanguage.ENGLISH to listOf(
            "Wait a moment, {name} is checking, no rush…",
            "Let {name} think… hmm…",
        ),
        UiLanguage.CHINESE_SIMPLIFIED to listOf(
            "等一下，{name}正在查一查，别急嘛……",
            "让{name}想一想……嗯……",
        ),
    )
    private val explaining = mapOf(
        UiLanguage.VIETNAMESE to listOf(
            "Để {name} giải thích cho bạn nghe nha.",
            "À cái này {name} biết nè, nghe nhé.",
        ),
        UiLanguage.ENGLISH to listOf("Let {name} explain.", "Oh, {name} knows this one, listen."),
        UiLanguage.CHINESE_SIMPLIFIED to listOf("让{name}给你解释一下吧。", "这个{name}知道，听好啦。"),
    )

    /** Câu mở đầu, hoặc null khi câu trả lời ngắn và đã biết (trả lời luôn, khỏi rườm rà). */
    fun lead(known: Boolean, reply: String, petName: String, language: UiLanguage, random: Random = Random()): String? {
        val pool = when {
            !known -> thinking
            reply.length >= EXPLAIN_MIN_CHARS -> explaining
            else -> return null
        }[language] ?: return null
        val name = petName.trim().ifBlank { HomePetRoutinePolicy.DEFAULT_PET_NAME }
        return pool[random.nextInt(pool.size)].replace("{name}", name)
    }
}
