package com.pyincc.pet.voice

/**
 * Khi nào chữ tạm (kết quả nghe dở của Android) đủ để dùng làm câu nói.
 * UAT-20 trên SM-A115F (14/12/2026): Android giữ lượt nghe 16,8 giây rồi trả rỗng,
 * nên Pet dùng chữ đã nghe được thay vì bỏ cả câu.
 */
object PartialTranscriptPolicy {
    const val MIN_CHARS = 2

    fun usable(text: String): Boolean = text.trim().length >= MIN_CHARS
}
