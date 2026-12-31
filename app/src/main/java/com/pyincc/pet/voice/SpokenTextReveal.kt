package com.pyincc.pet.voice

/**
 * Chữ câu Pet nói hiện dần theo giọng đọc (chủ dự án 14/12/2026: "nói đến đâu hiện đến đó").
 * Máy báo được vị trí từ đang đọc (Android 8+, `onRangeStart`) thì hiện đến hết từ đó.
 * Máy không báo thì ước theo thời gian đã đọc. Không đọc (Voice tắt, đọc xong) thì hiện cả câu.
 */
object SpokenTextReveal {
    /** Tốc độ ước lượng khi máy không báo vị trí từ: khoảng 13 ký tự mỗi giây. */
    const val CHARS_PER_SECOND = 13.0

    fun visible(text: String, speaking: Boolean, rangeEnd: Int, elapsedMs: Long): String {
        if (!speaking || text.isEmpty()) return text
        val end = if (rangeEnd >= 0) rangeEnd else (elapsedMs.coerceAtLeast(0L) * CHARS_PER_SECOND / 1000.0).toInt()
        if (end >= text.length) return text
        if (end <= 0) return ""
        // Hiện trọn từ đang đọc, không cắt giữa chữ.
        val wordEnd = text.indexOf(' ', end).let { if (it < 0) text.length else it }
        return text.substring(0, wordEnd)
    }
}
