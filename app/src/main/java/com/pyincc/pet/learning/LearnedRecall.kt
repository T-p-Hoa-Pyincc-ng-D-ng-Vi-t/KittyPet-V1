package com.pyincc.pet.learning

import java.text.Normalizer
import java.util.Locale

/**
 * Tìm bài đã học (LEARNED) khớp với câu người dùng nói/gõ, hoàn toàn trên máy.
 *
 * Bài có dạng "Tên bài: nội dung" hoặc một câu tự do (chat/giọng).
 * - Khớp mạnh: câu hỏi chứa nguyên tên bài.
 * - Khớp mờ: đủ nhiều từ có nghĩa trùng với tên bài / câu đã dạy.
 * Không khớp thì trả về null để Pet nói thật là chưa biết.
 */
class LearnedRecall(
    private val minTitleChars: Int = 3,
    private val minSharedWords: Int = 2,
    private val minCoverage: Double = 0.6,
) {
    data class Match(val item: LearnedItem, val title: String, val answer: String, val strong: Boolean)

    fun strongMatch(question: String, items: List<LearnedItem>): Match? =
        candidates(question, items).firstOrNull { it.strong }

    fun bestMatch(question: String, items: List<LearnedItem>): Match? =
        candidates(question, items).firstOrNull()

    private fun candidates(question: String, items: List<LearnedItem>): List<Match> {
        val q = normalize(question)
        if (q.isBlank()) return emptyList()
        val qWords = words(q)
        return items.asReversed().mapNotNull { item ->
            val (title, answer) = split(item.value)
            val t = normalize(title)
            val strong = t.length >= minTitleChars && " $q ".contains(" $t ")
            val score = if (strong) 1.0 else {
                val tWords = words(t)
                if (tWords.isEmpty()) 0.0 else {
                    val shared = tWords.count { it in qWords }
                    if (shared < minOf(minSharedWords, tWords.size)) 0.0
                    else shared.toDouble() / tWords.size
                }
            }
            if (!strong && score < minCoverage) null
            else Match(item, title, answer, strong) to score
        }.sortedByDescending { it.second }.map { it.first }
    }

    private fun split(value: String): Pair<String, String> {
        val idx = value.indexOf(':')
        return if (idx in 1 until value.length - 1) {
            value.substring(0, idx).trim() to value.substring(idx + 1).trim()
        } else value.trim() to value.trim()
    }

    private fun words(text: String): Set<String> = contentWords(text)

    companion object {
        /** Từ có nghĩa trong tên bài (phần trước dấu ":"), đã bỏ dấu; dùng chung cho [LearnedIndex]. */
        fun titleWords(value: String): Set<String> {
            val idx = value.indexOf(':')
            val title = if (idx in 1 until value.length - 1) value.substring(0, idx) else value
            return contentWords(normalize(title))
        }

        internal fun contentWords(normalized: String): Set<String> =
            normalized.split(' ').filter { it.length >= 2 && it !in STOP_WORDS }.toSet()

        /** Từ hỏi/đệm không mang nội dung, bỏ khi so khớp mờ. */
        private val STOP_WORDS = setOf(
            "la", "gi", "the", "nao", "co", "khong", "cua", "toi", "to", "minh", "ban", "pet",
            "oi", "a", "nhe", "nha", "vay", "di", "va", "voi", "cho", "hay", "biet", "nhi",
        )

        fun normalize(text: String): String {
            val folded = Normalizer.normalize(text.lowercase(Locale.forLanguageTag("vi-VN")), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .replace('đ', 'd')
            return folded.replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex("\\s+"), " ")
        }
    }
}
