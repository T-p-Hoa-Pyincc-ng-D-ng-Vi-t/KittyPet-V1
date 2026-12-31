package com.pyincc.pet.voice

import java.net.URLEncoder
import java.text.Normalizer

/**
 * Chuẩn hóa chữ tiếng Việt như bản iPhone 0.5.6 (PetBrain.normalize, 26/12/2026): chữ thường, bỏ dấu, "đ" thành "d",
 * chỉ giữ chữ và số ASCII, mỗi từ cách một dấu cách. Dùng chung cho bộ não, trí nhớ và cách gọi chủ.
 */
object KittyText {
    private val marks = Regex("\\p{M}+")

    fun normalize(text: String): String {
        val lower = text.lowercase().replace('đ', 'd')
        val folded = marks.replace(Normalizer.normalize(lower, Normalizer.Form.NFD), "")
        val mapped = buildString(folded.length) {
            for (c in folded) append(if (c.code < 128 && c.isLetterOrDigit()) c else ' ')
        }
        return mapped.split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Câu (đã chuẩn hóa) có chứa trọn một trong các cụm (tính theo từ). */
    fun has(text: String, phrases: List<String>): Boolean {
        val padded = " $text "
        return phrases.any { padded.contains(" $it ") }
    }

    /** Mã hóa chặt (chỉ giữ chữ, số và - . _ ~) để dấu & + = # trong câu không làm hỏng địa chỉ tìm kiếm. */
    fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")
        .replace("+", "%20").replace("*", "%2A").replace("%7E", "~")

    fun words(original: String): List<String> = original.split(Regex("\\s+")).filter { it.isNotEmpty() }

    /** Vị trí đầu tiên của dãy từ [target] trong [words], hoặc null. */
    fun find(target: List<String>, words: List<String>): Int? {
        if (target.isEmpty() || target.size > words.size) return null
        return (0..words.size - target.size).firstOrNull { words.subList(it, it + target.size) == target }
    }

    fun trimPunct(word: String): String = word.trim { !it.isLetterOrDigit() }

    /** Lấy nội dung cần tìm sau "tìm/tra cứu/google/search", bỏ lời đệm ("giúp tớ", "trên google", "đi", "nha"). */
    fun searchQuery(original: String): String? {
        val words = words(original)
        val keys = listOf(listOf("tìm", "kiếm"), listOf("tra", "cứu"), listOf("tra", "google"), listOf("search"), listOf("google"),
            listOf("tìm"), listOf("tra"))
        val lowered = words.map { trimPunct(it.lowercase()) }
        val lead = setOf("giúp", "giùm", "hộ", "cho", "tớ", "mình", "tao", "sen", "về", "thông", "tin",
            "trên", "google", "web", "mạng", "xem", "kiếm", "với", "cái", "là", ":")
        val tail = setOf("đi", "nha", "nhé", "nhá", "với", "giùm", "giúp", "hộ", "nào", "ạ", "trên", "google", "mạng", "web")
        for (key in keys) {
            if (key.size > lowered.size) continue
            for (start in 0..lowered.size - key.size) {
                if (lowered.subList(start, start + key.size) != key) continue
                val rest = words.subList(start + key.size, words.size).toMutableList()
                while (rest.isNotEmpty() && trimPunct(rest.first().lowercase()) in lead) rest.removeAt(0)
                while (rest.isNotEmpty() && trimPunct(rest.last().lowercase()) in tail) rest.removeAt(rest.lastIndex)
                val query = rest.joinToString(" ").trim { it.isWhitespace() || !it.isLetterOrDigit() }
                if (query.length >= 2) return query
            }
        }
        return null
    }
}
