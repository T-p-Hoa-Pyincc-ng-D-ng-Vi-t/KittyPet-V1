package com.pyincc.pet.petlife

import com.pyincc.pet.voice.KittyText

/**
 * Cách Kitty gọi chủ, như bản iPhone 0.5.6 (ios/KittyPet/PetAddress.swift; chủ dự án 23–24/12/2026: "Từ đây pet sẽ nhớ tên
 * và tuổi vận dụng vào để gọi user ko mặc định là sen"; "gọi là gì thì kệ user boss sen công chúa gì đấy";
 * "Chỉ một lần duy nhất sau cài đặt run home"). Đưa sang Android 26/12/2026.
 *
 * Lưu trên máy (SharedPreferences qua [Store]), không gửi đi đâu. Mọi câu Kitty nói viết chữ "Sen" làm chỗ trống;
 * [apply] thay bằng cách gọi đã chọn ngay trước khi hiện và đọc. Chưa chọn thì gọi "bạn".
 */
class KittyAddress(private val store: Store = MemoryStore()) {
    enum class Gender(val id: String, val title: String) {
        UNKNOWN("", "Chưa nói"), MALE("nam", "Nam"), FEMALE("nu", "Nữ");
        companion object { fun of(id: String?) = values().firstOrNull { it.id == id } ?: UNKNOWN }
    }

    interface Store {
        fun getString(key: String): String?
        fun putString(key: String, value: String?)
        fun getBoolean(key: String): Boolean
        fun putBoolean(key: String, value: Boolean)
    }

    class MemoryStore : Store {
        private val values = mutableMapOf<String, Any?>()
        override fun getString(key: String) = values[key] as? String
        override fun putString(key: String, value: String?) { if (value == null) values.remove(key) else values[key] = value }
        override fun getBoolean(key: String) = values[key] as? Boolean ?: false
        override fun putBoolean(key: String, value: Boolean) { values[key] = value }
    }

    val call: String get() = store.getString(CALL_KEY).orEmpty().trim()
    val gender: Gender get() = Gender.of(store.getString(GENDER_KEY))
    val age: Int? get() = store.getString(AGE_KEY)?.toIntOrNull()?.takeIf { it > 0 }
    val who: String get() = call.ifEmpty { "bạn" }
    val introDone: Boolean get() = store.getBoolean(INTRO_KEY)

    /** Lời dặn thêm cho AI (Gemini): gọi chủ thế nào, giới tính, tuổi. */
    val promptNote: String get() {
        val parts = mutableListOf("Gọi người dùng là \"$who\".")
        when (gender) {
            Gender.MALE -> parts += "Người dùng là nam."
            Gender.FEMALE -> parts += "Người dùng là nữ."
            Gender.UNKNOWN -> Unit
        }
        age?.let {
            parts += "Người dùng $it tuổi."
            if (it < 13) parts += "Nói thật đơn giản, dễ hiểu cho trẻ nhỏ."
        }
        return parts.joinToString(" ")
    }

    fun setCall(value: String) {
        val clean = value.trim().trim { !it.isLetterOrDigit() }
        if (clean.isEmpty()) return
        store.putString(CALL_KEY, clean.take(30))
    }
    fun setGender(value: Gender) = store.putString(GENDER_KEY, value.id)
    fun setAge(value: Int?) = store.putString(AGE_KEY, value?.takeIf { it in 1..110 }?.toString())
    fun markIntroDone() = store.putBoolean(INTRO_KEY, true)

    /** Xoá cách gọi, giới tính, tuổi (khi chủ xoá hết điều Kitty đã học). Lời chào lần đầu không chạy lại. */
    fun clear() { store.putString(CALL_KEY, null); store.putString(GENDER_KEY, null); store.putString(AGE_KEY, null) }

    fun apply(text: String): String = apply(text, who)

    data class IntroAnswer(val call: String? = null, val gender: Gender = Gender.UNKNOWN, val age: Int? = null) {
        val isEmpty: Boolean get() = call == null && gender == Gender.UNKNOWN && age == null
    }

    companion object {
        const val CALL_KEY = "user_call"
        const val GENDER_KEY = "user_gender"
        const val AGE_KEY = "user_age"
        const val INTRO_KEY = "intro_done"

        /** Thay từ "Sen" đứng riêng bằng cách gọi đã chọn; đầu câu thì viết hoa chữ đầu. */
        fun apply(text: String, who: String): String {
            if (!text.contains("Sen") || who == "Sen") return text
            val out = StringBuilder()
            var i = 0
            while (true) {
                val at = text.indexOf("Sen", i)
                if (at < 0) { out.append(text, i, text.length); break }
                out.append(text, i, at)
                val prev = if (at > 0) text[at - 1] else out.lastOrNull()
                val next = text.getOrNull(at + 3)
                val standalone = !(prev?.isLetter() ?: false) && !(next?.isLetter() ?: false)
                if (standalone) {
                    val trimmed = out.toString().trimEnd(' ')
                    val start = trimmed.isEmpty() || trimmed.last() in listOf('.', '!', '?', '\n', ':', '\u201C', '"')
                    out.append(if (start) who.replaceFirstChar { it.uppercase() } else who)
                } else out.append("Sen")
                i = at + 3
            }
            return out.toString()
        }

        /**
         * Đọc câu trả lời lần đầu: "gọi mình là Boss, nam, 25 tuổi", "tớ là công chúa nữ 8 tuổi",
         * "dạ mình là chị Hoa, con gái, năm nay 40 tuổi". Cách gọi giữ nguyên chữ chủ nói (có dấu), tối đa 4 chữ.
         */
        fun parseIntro(raw: String): IntroAnswer {
            fun norm(w: String) = KittyText.normalize(w)
            var call: String? = null
            var gender = Gender.UNKNOWN
            var age: Int? = null
            val words = raw.replace(",", " , ").replace(".", " ").split(' ', '\n').filter { it.isNotEmpty() }.toMutableList()
            val ageAt = words.indexOfFirst { w -> w.all(Char::isDigit) && (w.toIntOrNull()?.let { it in 1..110 } ?: false) }
            if (ageAt >= 0) { age = words[ageAt].toInt(); words.removeAt(ageAt) }
            words.removeAll { norm(it) == "tuoi" || it.lowercase() in listOf("năm", "nay") }
            while (words.isNotEmpty() && (norm(words[0]) in FILLERS || words[0] == ",")) words.removeAt(0)
            for (lead in LEADS) {
                if (words.size >= lead.size && words.take(lead.size).map(::norm) == lead) {
                    repeat(lead.size) { words.removeAt(0) }
                    break
                }
            }
            val kept = mutableListOf<String>()
            for (w in words) {
                val n = norm(w)
                if (n == "nu" || n == "gai" || n == "trai") {
                    gender = if (n == "trai") Gender.MALE else Gender.FEMALE
                    if (kept.isNotEmpty() && norm(kept.last()) == "con") kept.removeAt(kept.lastIndex)
                    continue
                }
                if (n == "gioi" || n == "tinh") continue
                if (w.lowercase() == "nam") {
                    // "nam" sau một cách gọi là giới tính; đứng đầu hoặc sau "anh", "chị"... là tên Nam.
                    val real = kept.filter { norm(it) !in FILLERS && it != "," }
                    if (real.isNotEmpty() && norm(real.last()) !in HONORIFICS) { gender = Gender.MALE; continue }
                }
                kept += w
            }
            val callWords = mutableListOf<String>()
            for (w in kept) {
                if (w == ",") { if (callWords.isEmpty()) continue else break }
                if (norm(w) in FILLERS) continue
                callWords += w
            }
            if (callWords.isNotEmpty()) {
                call = callWords.take(4).joinToString(" ")
                if (callWords.size == 1 && callWords[0].lowercase() == "nam" && gender == Gender.UNKNOWN) gender = Gender.MALE
            }
            return IntroAnswer(call, gender, age)
        }

        private val LEADS: List<List<String>> = listOf("goi minh la", "goi to la", "goi toi la", "goi em la", "goi tui la", "goi la",
            "ten minh la", "ten to la", "ten toi la", "ten em la", "ten la", "minh ten la", "to ten la", "toi ten la", "em ten la",
            "minh la", "to la", "toi la", "em la", "tui la").map { it.split(' ') }
        private val FILLERS = setOf("nhe", "nha", "a", "va", "thi", "oi", "nho", "da", "u", "um", "vang", "ok", "con")
        private val HONORIFICS = setOf("anh", "chi", "em", "be", "ban", "co", "chu", "bac", "ong", "ba", "cau", "di")
    }
}
