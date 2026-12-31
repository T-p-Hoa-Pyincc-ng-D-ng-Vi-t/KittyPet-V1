package com.pyincc.pet.voice

import com.pyincc.pet.localization.UiLanguage
import java.text.Normalizer
import java.util.Locale
import kotlin.math.max

internal enum class LocalIntent {
    GREETING,
    HEALTH,
    NAME,
    STATUS,
    TIME,
    DATE,
    VOICE_HELP,
    PRESENCE_HELP,
    PERMISSION_HELP,
    HOME_HELP,
    TEACH_HELP,
    WORK_LATER,
    CARE,
    FOOD,
    PLAY,
    SLEEP,
    EMOTIONAL_SUPPORT,
    THANKS,
    AFFECTION,
    HEARING,
    OPEN_APP,
    // 14/12/2026: thêm dữ liệu trả lời cho các câu hay hỏi Pet.
    AGE,
    LIKES,
    ABILITY,
    JOKE,
    PRAISE,
    BORED,
    GOOD_MORNING,
    GOOD_NIGHT,
    MEOW,
    DANCE,
    SING,
}

/** Small, deterministic local intent matcher. It is not a general AI model. */
internal class LocalIntentMatcher {
    private val english = listOf(
        LocalIntent.VOICE_HELP to listOf("voice", "microphone", "mic"),
        LocalIntent.PRESENCE_HELP to listOf("pet outside", "pet on", "pet off"),
        LocalIntent.PERMISSION_HELP to listOf("permission", "access to microphone"),
        LocalIntent.TEACH_HELP to listOf("teach you"),
        LocalIntent.WORK_LATER to listOf("work", "job"),
        LocalIntent.HOME_HELP to listOf("home", "your room"),
        LocalIntent.DATE to listOf("what date", "what day is today"),
        LocalIntent.TIME to listOf("what time", "current time"),
        LocalIntent.NAME to listOf("your name", "what are you called", "who are you"),
        LocalIntent.AGE to listOf("how old"),
        LocalIntent.LIKES to listOf("what do you like", "favorite food"),
        LocalIntent.ABILITY to listOf("what can you do"),
        LocalIntent.JOKE to listOf("tell me a joke", "tell me a story"),
        LocalIntent.PRAISE to listOf("so cute", "good job", "you are cute"),
        LocalIntent.BORED to listOf("i am bored"),
        LocalIntent.GOOD_MORNING to listOf("good morning"),
        LocalIntent.GOOD_NIGHT to listOf("good night"),
        LocalIntent.MEOW to listOf("meow"),
        LocalIntent.DANCE to listOf("dance"),
        LocalIntent.SING to listOf("sing"),
        LocalIntent.STATUS to listOf("what are you doing", "where are you"),
        LocalIntent.HEARING to listOf("can you hear me", "do you hear me"),
        LocalIntent.HEALTH to listOf("how are you", "are you okay"),
        LocalIntent.EMOTIONAL_SUPPORT to listOf("i am sad", "i feel lonely", "i am tired"),
        LocalIntent.CARE to listOf("pet you", "care for you"),
        LocalIntent.FOOD to listOf("feed you", "are you hungry"),
        LocalIntent.PLAY to listOf("play with you", "let us play"),
        LocalIntent.SLEEP to listOf("sleep", "bedtime"),
        LocalIntent.THANKS to listOf("thank you", "thanks"),
        LocalIntent.AFFECTION to listOf("love you", "like you"),
        LocalIntent.OPEN_APP to listOf("open google", "open app"),
        LocalIntent.GREETING to listOf("hello", "hi pet", "good morning"),
    )
    private val chinese = listOf(
        LocalIntent.VOICE_HELP to listOf("语音", "麦克风"),
        LocalIntent.PRESENCE_HELP to listOf("在外面", "离开主页"),
        LocalIntent.PERMISSION_HELP to listOf("权限", "授权"),
        LocalIntent.TEACH_HELP to listOf("教你"),
        LocalIntent.WORK_LATER to listOf("工作"),
        LocalIntent.HOME_HELP to listOf("主页", "房间"),
        LocalIntent.DATE to listOf("今天几号", "今天日期"),
        LocalIntent.TIME to listOf("几点", "现在时间"),
        LocalIntent.NAME to listOf("你叫什么", "你的名字", "你是谁"),
        LocalIntent.AGE to listOf("几岁", "多大了"),
        LocalIntent.LIKES to listOf("喜欢什么", "爱吃什么"),
        LocalIntent.ABILITY to listOf("会做什么", "能做什么"),
        LocalIntent.JOKE to listOf("讲笑话", "讲故事"),
        LocalIntent.PRAISE to listOf("真可爱", "真棒"),
        LocalIntent.BORED to listOf("好无聊", "无聊"),
        LocalIntent.GOOD_NIGHT to listOf("晚安"),
        LocalIntent.MEOW to listOf("喵"),
        LocalIntent.DANCE to listOf("跳舞"),
        LocalIntent.SING to listOf("唱歌"),
        LocalIntent.STATUS to listOf("你在做什么", "你在哪"),
        LocalIntent.HEARING to listOf("听得见", "能听见"),
        LocalIntent.HEALTH to listOf("你好吗", "身体好吗"),
        LocalIntent.EMOTIONAL_SUPPORT to listOf("我很难过", "我很累", "我很孤独"),
        LocalIntent.CARE to listOf("摸摸你", "照顾你"),
        LocalIntent.FOOD to listOf("喂你", "吃东西"),
        LocalIntent.PLAY to listOf("一起玩", "玩游戏"),
        LocalIntent.SLEEP to listOf("睡觉", "睡了吗"),
        LocalIntent.THANKS to listOf("谢谢"),
        LocalIntent.AFFECTION to listOf("喜欢你", "爱你"),
        LocalIntent.OPEN_APP to listOf("打开谷歌", "打开应用"),
        LocalIntent.GREETING to listOf("你好", "早上好"),
    )
    private val catalog = listOf(
        LocalIntent.VOICE_HELP to listOf("voice off", "voice on", "chatvoice", "tat voice", "bat voice"),
        LocalIntent.PRESENCE_HELP to listOf("pet on", "pet off", "ra ngoai home", "ve home"),
        LocalIntent.PERMISSION_HELP to listOf("quyen micro", "quyen hien thi", "quyen overlay", "cap quyen"),
        LocalIntent.TEACH_HELP to listOf("day pet", "hoc o dau"),
        LocalIntent.WORK_LATER to listOf("work", "lam viec voi pet"),
        LocalIntent.HOME_HELP to listOf("homepet", "pet room", "home dung de lam gi"),
        LocalIntent.DATE to listOf("hom nay ngay may", "ngay bao nhieu", "hom nay la ngay"),
        LocalIntent.TIME to listOf("may gio roi", "bay gio may gio", "xem gio"),
        // 14/12/2026: "bạn tên là gì", "em tên gì", "bạn là ai" trước đây không khớp.
        LocalIntent.NAME to listOf("ten gi", "ten cua pet", "pet ten gi", "ten ban", "ten la gi", "ten cua ban",
            "ten em", "em ten", "ban la ai", "may la ai", "em la ai", "goi ban la gi", "ten nhe"),
        LocalIntent.AGE to listOf("may tuoi", "bao nhieu tuoi", "tuoi roi", "sinh nam"),
        LocalIntent.LIKES to listOf("thich gi", "thich an gi", "so thich", "thich lam gi", "mon an yeu thich"),
        LocalIntent.ABILITY to listOf("biet lam gi", "lam duoc gi", "giup gi", "co the lam gi"),
        LocalIntent.JOKE to listOf("ke chuyen", "chuyen cuoi", "ke cho nghe", "lam tro", "choc cuoi"),
        LocalIntent.PRAISE to listOf("gioi qua", "de thuong", "dang yeu", "xinh qua", "dep qua", "cute", "ngoan qua"),
        LocalIntent.BORED to listOf("chan qua", "dang chan", "chan the", "buon chan", "chan ghe"),
        LocalIntent.GOOD_MORNING to listOf("chao buoi sang", "buoi sang vui"),
        LocalIntent.GOOD_NIGHT to listOf("chuc ngu ngon", "ngu ngon", "di ngu thoi"),
        LocalIntent.MEOW to listOf("meo meo", "keu meo", "keu di", "meo oi"),
        LocalIntent.DANCE to listOf("nhay di", "mua di", "nhay mua", "nhay nao", "lac lu", "biet nhay", "nhay duoc", "biet mua"),
        // 31/12/2026 (ảnh thử UAT-1: "mày biết hát" Pet không hiểu): thêm câu hỏi biết hát / hát được không.
        LocalIntent.SING to listOf("hat di", "hat bai", "hat cho", "hat nao", "biet hat", "hat duoc", "hat khong", "hat gi", "hat hay"),
        LocalIntent.STATUS to listOf("dang lam gi", "lam gi vay", "pet o dau", "trang thai pet", "dang o dau"),
        LocalIntent.HEARING to listOf("co nghe khong", "nghe thay khong", "ban co nghe"),
        LocalIntent.HEALTH to listOf("khoe khong", "on khong", "co khoe khong"),
        LocalIntent.EMOTIONAL_SUPPORT to listOf("toi buon", "sen buon", "toi met", "sen met", "co don"),
        LocalIntent.CARE to listOf("cham soc", "vuot ve", "nuoi pet"),
        // 31/12/2026 (ảnh thử UAT-1: "ăn chưa" Pet không hiểu).
        LocalIntent.FOOD to listOf("an gi", "cho an", "dang an", "do an", "an chua", "an com chua", "an no chua", "doi bung", "doi khong", "doi chua"),
        LocalIntent.PLAY to listOf("choi gi", "choi voi pet", "choi nao"),
        LocalIntent.SLEEP to listOf("ngu chua", "di ngu", "gio ngu", "dang ngu", "ngu luc nao"),
        LocalIntent.THANKS to listOf("cam on", "thanks"),
        LocalIntent.AFFECTION to listOf("yeu pet", "thuong pet", "thich pet", "yeu kitty"),
        LocalIntent.OPEN_APP to listOf("mo google", "mo ung dung"),
        LocalIntent.GREETING to listOf("xin chao", "chao pet", "chao kitty", "hello", "hi pet", "cun oi", "pet oi", "alo"),
    )

    fun match(text: String, language: UiLanguage = UiLanguage.VIETNAMESE): LocalIntent? {
        if (language == UiLanguage.CHINESE_SIMPLIFIED) {
            val value = text.trim()
            return chinese.firstNotNullOfOrNull { (intent, phrases) ->
                intent.takeIf { phrases.any { phrase -> value.contains(phrase) } }
            }
        }
        val normalized = normalize(text)
        if (normalized.isBlank()) return null
        if (language == UiLanguage.ENGLISH) return english.firstNotNullOfOrNull { (intent, phrases) ->
            intent.takeIf { phrases.any { containsPhrase(normalized, it) } }
        }
        catalog.forEach { (intent, phrases) ->
            if (phrases.any { containsPhrase(normalized, it) }) return intent
        }
        return catalog.firstNotNullOfOrNull { (intent, phrases) ->
            intent.takeIf { it !in EXACT_ONLY && phrases.any { phrase -> fuzzyPhraseMatch(normalized, phrase) } }
        }
    }

    private companion object {
        /** Câu mới 14/12/2026 ngắn, dễ khớp nhầm khi đoán gần đúng ("tắt đi" ≈ "hát đi"): chỉ khớp đúng chữ. */
        val EXACT_ONLY = setOf(
            LocalIntent.AGE, LocalIntent.LIKES, LocalIntent.ABILITY, LocalIntent.JOKE, LocalIntent.PRAISE,
            LocalIntent.BORED, LocalIntent.GOOD_MORNING, LocalIntent.GOOD_NIGHT, LocalIntent.MEOW,
            LocalIntent.DANCE, LocalIntent.SING,
        )
    }

    internal fun normalize(text: String): String {
        val folded = Normalizer.normalize(text.lowercase(Locale.forLanguageTag("vi-VN")), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('đ', 'd')
        return folded.replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
    }

    private fun containsPhrase(text: String, phrase: String): Boolean =
        " $text ".contains(" $phrase ")

    private fun fuzzyPhraseMatch(text: String, phrase: String): Boolean {
        val phraseWords = phrase.split(' ')
        val textWords = text.split(' ')
        if (textWords.size < phraseWords.size) return similar(text, phrase)
        return textWords.windowed(phraseWords.size).any { words -> similar(words.joinToString(" "), phrase) }
    }

    private fun similar(left: String, right: String): Boolean {
        val longest = max(left.length, right.length)
        if (longest < 4) return left == right
        return levenshtein(left, right).toFloat() / longest <= .24f
    }

    private fun levenshtein(left: String, right: String): Int {
        var previous = IntArray(right.length + 1) { it }
        left.forEachIndexed { leftIndex, leftChar ->
            val current = IntArray(right.length + 1)
            current[0] = leftIndex + 1
            right.forEachIndexed { rightIndex, rightChar ->
                current[rightIndex + 1] = minOf(
                    current[rightIndex] + 1,
                    previous[rightIndex + 1] + 1,
                    previous[rightIndex] + if (leftChar == rightChar) 0 else 1,
                )
            }
            previous = current
        }
        return previous[right.length]
    }
}
