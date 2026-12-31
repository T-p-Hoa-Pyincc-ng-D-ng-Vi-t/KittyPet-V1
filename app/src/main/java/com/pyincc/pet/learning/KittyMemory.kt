package com.pyincc.pet.learning

import com.pyincc.pet.petlife.KittyAddress
import com.pyincc.pet.petlife.KittyMove
import com.pyincc.pet.voice.KittyText
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Trí nhớ của Kitty, như bản iPhone 0.5.0–0.5.6 (ios/KittyPet/PetMemory.swift; chủ dự án 24/12/2026: "Lõi AI dù là off line
 * thì nó vẫn phải có não"; "không phải hôm nay dạy pet chào, tắt máy mở lại pet không biết"). Đưa sang Android 26/12/2026.
 *
 * - Điều Sen kể (tên, thích, không thích, sinh nhật, "nhớ giúp tớ…") qua bộ lọc riêng tư rồi mới nhớ.
 * - Chiêu và câu chào Sen dạy: chỉ lưu sau khi Sen xác nhận (mô hình nháp → xác nhận → đã học).
 * - Độ thân theo số ngày chơi cùng, cấp động tác, nhật ký 60 câu gần nhất, cảm xúc theo giờ.
 * Chỉ ghi khi app đang mở, lưu một file trên máy ([save] do Android ghi), không gửi đi đâu. Xoá trong Cài đặt.
 */
class KittyMemory(
    private val address: KittyAddress,
    initial: String? = null,
    private val save: (String) -> Unit = {},
    private val today: () -> LocalDate = { LocalDate.now() },
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
) {
    enum class Kind { NAME, LIKE, DISLIKE, BIRTHDAY, NOTE }

    data class Fact(val kind: Kind, val value: String, val count: Int, val updatedDay: Long) {
        val id: String get() = kind.name.lowercase() + ":" + KittyText.normalize(value)
    }

    data class Trick(val trigger: String, val phrase: String, val action: String?, val line: String?, val uses: Int, val createdDay: Long) {
        /** Cấp 1–5: làm càng nhiều càng lên cấp; cấp 3 trở lên làm thêm một động tác nối tiếp. */
        val level: Int get() = minOf(5, 1 + uses / 3)
    }

    data class Skill(val count: Int = 0, val days: List<Long> = emptyList()) {
        val level: Int get() = minOf(5, 1 + days.size / 2 + count / 8)
    }

    data class DiaryLine(val day: Long, val fromUser: Boolean, val text: String)

    private val facts = mutableListOf<Fact>()
    private val tricksList = mutableListOf<Trick>()
    private var greetingLine: String? = null
    private val skills = linkedMapOf<String, Skill>()
    private val days = mutableListOf<Long>()
    private val diary = mutableListOf<DiaryLine>()
    private val moods = mutableListOf<String>()

    init { initial?.let { runCatching { decode(it) } } }

    private fun day(): Long = today().toEpochDay()

    // MARK: Học từ câu Sen nói

    /** Sen kể về mình: lọc riêng tư, ghi nhớ, trả câu Kitty đáp. null = câu không có gì để học. */
    fun learn(original: String, normalized: String, pet: String): String? {
        val last = normalized.split(' ').lastOrNull().orEmpty()
        if (original.contains('?') || last in listOf("gi", "khong", "nao", "chua", "sao")) return null
        for (phrase in listOf("goi to la", "goi toi la", "goi minh la", "goi em la", "goi tui la")) {
            val value = tail(original, phrase, 4) ?: continue
            if (!allowed(value)) continue
            address.setCall(value)
            return "Ok! Từ giờ $pet gọi là ${address.call} nha."
        }
        if (normalized.endsWith(" tuoi")) {
            val age = normalized.split(' ').mapNotNull { it.toIntOrNull() }.lastOrNull()
            if (age != null && age in 1..110 && listOf("to", "toi", "minh", "em", "tui").any { " $normalized ".contains(" $it $age tuoi") }) {
                address.setAge(age)
                return "$pet nhớ rồi: Sen $age tuổi nha."
            }
        }
        val rules = listOf(
            Triple(Kind.NOTE, listOf("nho giup to", "nho giup toi", "nho giup minh", "ghi nho giup", "kitty nho la", "nho nhe la"), 12),
            Triple(Kind.NAME, listOf("ten to la", "ten toi la", "ten minh la", "to ten la", "toi ten la", "minh ten la"), 4),
            Triple(Kind.BIRTHDAY, listOf("sinh nhat to la", "sinh nhat toi la", "sinh nhat minh la", "sinh nhat to vao", "sinh nhat toi vao", "sinh nhat minh vao"), 6),
            Triple(Kind.DISLIKE, listOf("to khong thich", "toi khong thich", "minh khong thich", "sen khong thich", "to ghet", "toi ghet", "minh ghet"), 8),
            Triple(Kind.LIKE, listOf("to thich", "toi thich", "minh thich", "sen thich", "to rat thich", "toi rat thich", "minh rat thich"), 8),
        )
        for ((kind, phrases, maxWords) in rules) for (phrase in phrases) {
            val value = tail(original, phrase, maxWords) ?: continue
            if (!allowed(value)) continue
            remember(kind, value)
            if (kind == Kind.NAME && address.call.isEmpty()) address.setCall(value)
            return when (kind) {
                Kind.NAME -> "Chào $value! $pet nhớ tên Sen rồi nha."
                Kind.LIKE -> "$pet nhớ rồi: Sen thích $value. Lần sau tớ nhắc cho Sen nha!"
                Kind.DISLIKE -> "Ừm, $pet ghi nhớ: Sen không thích $value."
                Kind.BIRTHDAY -> "Sinh nhật Sen $value, $pet nhớ rồi! Hôm đó tớ chúc mừng Sen nha."
                Kind.NOTE -> "$pet nhớ giúp Sen rồi: $value."
            }
        }
        return null
    }

    /** Sen hỏi Kitty nhớ gì. null = không phải câu hỏi trí nhớ. */
    fun recall(n: String, pet: String): String? {
        fun has(vararg p: String) = KittyText.has(n, p.toList())
        if (has("to ten gi", "toi ten gi", "minh ten gi", "ten to la gi", "ten toi la gi", "ten minh la gi", "biet ten to", "biet ten toi")) {
            return top(Kind.NAME)?.let { "Sen tên là $it nè, $pet nhớ mà!" } ?: "$pet chưa biết tên Sen. Sen nói \"tên tớ là …\" để tớ nhớ nha."
        }
        if (has("to thich gi", "toi thich gi", "minh thich gi", "sen thich gi")) {
            val likes = facts(Kind.LIKE).take(3).map { it.value }
            return if (likes.isEmpty()) "$pet chưa biết Sen thích gì. Sen kể \"tớ thích …\" đi!" else "Sen thích ${likes.joinToString(", ")} nè!"
        }
        if (has("sinh nhat to", "sinh nhat toi", "sinh nhat minh") && has("khi nao", "ngay nao", "bao gio", "nho khong")) {
            return top(Kind.BIRTHDAY)?.let { "Sinh nhật Sen $it nè!" } ?: "$pet chưa biết sinh nhật Sen. Sen nói \"sinh nhật tớ là …\" nha."
        }
        if (has("nho gi ve to", "nho gi ve toi", "nho gi ve minh", "biet gi ve to", "biet gi ve toi", "kitty nho gi", "hoc duoc gi")) {
            return summarySentence(pet)
        }
        return null
    }

    fun facts(kind: Kind): List<Fact> = facts.filter { it.kind == kind }
        .sortedWith(compareByDescending<Fact> { it.count }.thenByDescending { it.updatedDay })
    fun top(kind: Kind): String? = facts(kind).firstOrNull()?.value
    val allFacts: List<Fact> get() = facts.toList()

    val isEmpty: Boolean get() = facts.isEmpty() && skills.isEmpty() && tricksList.isEmpty() && greetingLine == null

    fun summarySentence(pet: String): String {
        if (isEmpty) return "$pet mới quen Sen thôi. Sen kể cho tớ nghe về Sen đi!"
        val parts = mutableListOf<String>()
        top(Kind.NAME)?.let { parts += "Sen tên $it" }
        val likes = facts(Kind.LIKE).take(3).map { it.value }
        if (likes.isNotEmpty()) parts += "thích ${likes.joinToString(", ")}"
        favoriteMove?.let { parts += "hay bảo tớ ${it.title.lowercase()}" }
        return if (parts.isEmpty()) "$pet đang học dần thói quen của Sen nè." else "$pet nhớ: " + parts.joinToString(", ") + "."
    }

    /** Tóm tắt ngắn cho AI (chỉ điều Sen tự kể). */
    val promptSummary: String get() {
        val parts = mutableListOf<String>()
        top(Kind.NAME)?.let { parts += "Tên Sen: $it" }
        facts(Kind.LIKE).take(4).map { it.value }.takeIf { it.isNotEmpty() }?.let { parts += "Sen thích: ${it.joinToString(", ")}" }
        facts(Kind.DISLIKE).take(3).map { it.value }.takeIf { it.isNotEmpty() }?.let { parts += "Sen không thích: ${it.joinToString(", ")}" }
        top(Kind.BIRTHDAY)?.let { parts += "Sinh nhật Sen: $it" }
        facts(Kind.NOTE).take(3).map { it.value }.takeIf { it.isNotEmpty() }?.let { parts += "Sen nhờ nhớ: ${it.joinToString("; ")}" }
        parts += "Kitty và Sen đã chơi cùng $daysTogether ngày, mức thân: $bondName"
        if (tricksList.isNotEmpty()) parts += "Kitty đã được Sen dạy ${tricksList.size} chiêu"
        return parts.joinToString(". ")
    }

    // MARK: Lớn dần mỗi ngày

    val daysTogether: Int get() = days.size
    /** Độ thân thiết 1–5 theo số ngày chơi cùng (không theo số câu nói). */
    val bondLevel: Int get() = listOf(0, 3, 7, 14, 30).indexOfLast { days.size >= it } + 1
    val bondName: String get() = listOf("mới quen", "quen thân", "bạn thân", "bạn rất thân", "tri kỷ")[bondLevel - 1]
    val tricks: List<Trick> get() = tricksList.sortedByDescending { it.createdDay }
    val greeting: String? get() = greetingLine

    /** Chủ mở app hôm nay. */
    fun noteDay() {
        val d = day()
        if (d in days) return
        days += d
        while (days.size > 400) days.removeAt(0)
        persist()
    }

    /** Chủ bảo một động tác: tập thêm. Trả về cấp mới và có vừa lên cấp không. */
    fun practice(move: KittyMove): Pair<Int, Boolean> {
        val old = skills[move.id] ?: Skill()
        val d = day()
        val next = Skill(old.count + 1, (if (d in old.days) old.days else old.days + d).takeLast(60))
        skills[move.id] = next
        persist()
        return next.level to (next.level > old.level)
    }

    fun skillLevel(move: KittyMove): Int = skills[move.id]?.level ?: 1
    val skillList: List<Pair<KittyMove, Int>> get() = skills.mapNotNull { (k, v) -> KittyMove.of(k)?.let { it to v.level } }
        .sortedWith(compareByDescending<Pair<KittyMove, Int>> { it.second }.thenBy { it.first.title })
    val favoriteMove: KittyMove? get() = skills.filter { it.value.count >= 2 }.maxByOrNull { it.value.count }?.key?.let(KittyMove::of)

    fun saveTrick(trick: Trick) {
        tricksList.removeAll { it.trigger == trick.trigger }
        tricksList += trick
        while (tricksList.size > 30) tricksList.removeAt(0)
        persist()
    }
    fun saveGreeting(line: String) { greetingLine = line; persist() }
    fun forgetTrick(trigger: String) { tricksList.removeAll { it.trigger == trigger }; persist() }
    fun forgetGreeting() { greetingLine = null; persist() }
    fun forget(fact: Fact) { facts.removeAll { it.id == fact.id }; persist() }

    /** Chiêu khớp câu chủ vừa nói: trùng cả câu, hoặc câu chứa nguyên cụm (cụm từ hai chữ trở lên). */
    fun trick(n: String): Trick? = tricksList.firstOrNull { t ->
        n == t.trigger || (t.trigger.split(' ').size >= 2 && " $n ".contains(" ${t.trigger} "))
    }

    /** Kitty vừa làm chiêu: đếm thêm. Trả về chiêu sau khi đếm và có vừa lên cấp không. */
    fun useTrick(trick: Trick): Pair<Trick, Boolean> {
        val i = tricksList.indexOfFirst { it.trigger == trick.trigger }
        if (i < 0) return trick to false
        val before = tricksList[i].level
        tricksList[i] = tricksList[i].copy(uses = tricksList[i].uses + 1)
        persist()
        return tricksList[i] to (tricksList[i].level > before)
    }

    /** Ghi một câu vào nhật ký (qua bộ lọc riêng tư; giữ 60 câu gần nhất). */
    fun addDiary(fromUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || !privateSafe(clean)) return
        diary += DiaryLine(day(), fromUser, clean.take(120))
        while (diary.size > 60) diary.removeAt(0)
        persist()
    }

    /** Ghi cảm xúc của chủ theo giờ ("sad", "happy"). */
    fun noteMood(kind: String) {
        moods += "${day()}:${clock().hour}:$kind"
        while (moods.size > 200) moods.removeAt(0)
        persist()
    }

    /** Giờ này chủ hay buồn không (ít nhất 2 ngày khác nhau trong 14 ngày, cùng khung giờ). */
    fun usuallySad(): Boolean {
        val d = day(); val hour = clock().hour
        return moods.mapNotNull { item ->
            val p = item.split(':')
            if (p.size == 3 && p[2] == "sad" && p[1].toIntOrNull() == hour) p[0].toLongOrNull()?.takeIf { it > d - 14 } else null
        }.toSet().size >= 2
    }

    fun sadYesterday(): Boolean { val y = day() - 1; return moods.any { it.startsWith("$y:") && it.endsWith(":sad") } }

    fun clearAll() {
        facts.clear(); tricksList.clear(); greetingLine = null; skills.clear(); days.clear(); diary.clear(); moods.clear()
        address.clear()
        persist()
    }

    // MARK: Nội bộ

    private fun remember(kind: Kind, value: String) {
        val key = kind.name.lowercase() + ":" + KittyText.normalize(value)
        val i = facts.indexOfFirst { it.id == key }
        if (i >= 0) facts[i] = facts[i].copy(count = facts[i].count + 1, value = value, updatedDay = day())
        else {
            val n = KittyText.normalize(value)
            if (kind == Kind.LIKE) facts.removeAll { it.kind == Kind.DISLIKE && KittyText.normalize(it.value) == n }
            if (kind == Kind.DISLIKE) facts.removeAll { it.kind == Kind.LIKE && KittyText.normalize(it.value) == n }
            facts += Fact(kind, value, 1, day())
        }
        for (k in Kind.values()) {
            val list = facts(k)
            if (list.size > 20) { val drop = list.drop(20).map { it.id }.toSet(); facts.removeAll { it.id in drop } }
        }
        persist()
    }

    private fun persist() = save(encode())

    fun encode(): String = JSONObject().apply {
        put("version", 2)
        put("facts", JSONArray(facts.map { JSONObject().put("kind", it.kind.name).put("value", it.value).put("count", it.count).put("day", it.updatedDay) }))
        put("tricks", JSONArray(tricksList.map { t ->
            JSONObject().put("trigger", t.trigger).put("phrase", t.phrase).put("uses", t.uses).put("day", t.createdDay)
                .also { o -> t.action?.let { o.put("action", it) }; t.line?.let { o.put("line", it) } }
        }))
        greetingLine?.let { put("greeting", it) }
        put("skills", JSONObject().also { o -> skills.forEach { (k, v) -> o.put(k, JSONObject().put("count", v.count).put("days", JSONArray(v.days))) } })
        put("days", JSONArray(days))
        put("diary", JSONArray(diary.map { JSONObject().put("day", it.day).put("user", it.fromUser).put("text", it.text) }))
        put("moods", JSONArray(moods))
    }.toString()

    private fun decode(raw: String) {
        val o = JSONObject(raw)
        o.optJSONArray("facts")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { f ->
            runCatching { facts += Fact(Kind.valueOf(f.getString("kind")), f.getString("value"), f.optInt("count", 1), f.optLong("day")) }
        } }
        o.optJSONArray("tricks")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { t ->
            tricksList += Trick(t.getString("trigger"), t.optString("phrase", t.getString("trigger")),
                t.optString("action").ifEmpty { null }, t.optString("line").ifEmpty { null }, t.optInt("uses"), t.optLong("day"))
        } }
        greetingLine = o.optString("greeting").ifEmpty { null }
        o.optJSONObject("skills")?.let { s -> s.keys().forEach { k -> s.optJSONObject(k)?.let { v ->
            val d = v.optJSONArray("days"); skills[k] = Skill(v.optInt("count"), (0 until (d?.length() ?: 0)).map { d!!.getLong(it) })
        } } }
        o.optJSONArray("days")?.let { a -> for (i in 0 until a.length()) days += a.getLong(i) }
        o.optJSONArray("diary")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let {
            diary += DiaryLine(it.optLong("day"), it.optBoolean("user"), it.optString("text"))
        } }
        o.optJSONArray("moods")?.let { a -> for (i in 0 until a.length()) moods += a.getString(i) }
    }

    companion object {
        private val banned = listOf("mat khau", "password", "otp", "ma xac nhan", "so tai khoan", "stk", "so the", "cccd", "cmnd", "can cuoc", "pin")

        /** Bộ lọc riêng tư: không nhớ mật khẩu, mã OTP, số tài khoản/thẻ/CCCD hay chuỗi số dài. */
        fun allowed(value: String): Boolean {
            val n = KittyText.normalize(value)
            if (banned.any { " $n ".contains(" $it ") }) return false
            return value.count(Char::isDigit) < 6 && n.isNotEmpty() && value.length <= 80
        }

        fun privateSafe(value: String): Boolean {
            val n = KittyText.normalize(value)
            if (banned.any { " $n ".contains(" $it ") }) return false
            return value.count(Char::isDigit) < 6
        }

        /** Phần câu gốc (giữ dấu, giữ chữ hoa) sau cụm từ đã bỏ dấu. */
        fun tail(original: String, phrase: String, maxWords: Int): String? {
            val words = KittyText.words(original)
            val norms = words.map(KittyText::normalize)
            val target = phrase.split(' ')
            val start = KittyText.find(target, norms) ?: return null
            val out = mutableListOf<String>()
            for (word in words.drop(start + target.size)) {
                val clean = KittyText.trimPunct(word)
                val n = KittyText.normalize(clean)
                if (n in listOf("nhe", "nha", "a", "ha", "nhi", "ne") && out.isNotEmpty()) break
                if (clean.isNotEmpty()) out += clean
                if (word.lastOrNull()?.let { it in ".,!?;" } == true || out.size >= maxWords) break
            }
            return out.joinToString(" ").ifEmpty { null }
        }
    }
}
