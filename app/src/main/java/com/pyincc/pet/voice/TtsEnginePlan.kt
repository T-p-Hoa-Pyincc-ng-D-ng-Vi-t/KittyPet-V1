package com.pyincc.pet.voice

/** Thứ tự thử engine giọng đọc khi engine hiện tại thiếu giọng offline cho ngôn ngữ đã chọn. */
object TtsEnginePlan {
    const val GOOGLE_TTS = "com.google.android.tts"

    /**
     * Engine tiếp theo nên thử, hoặc null khi đã thử hết.
     * Ưu tiên Google TTS (thường có giọng tiếng Việt tải sẵn), sau đó các engine còn lại theo thứ tự cài.
     */
    fun next(defaultEngine: String?, installed: List<String>, tried: Set<String>): String? {
        val candidates = installed.distinct().filter { it != defaultEngine || defaultEngine !in tried }
        val ordered = candidates.sortedBy { if (it == GOOGLE_TTS) 0 else 1 }
        return ordered.firstOrNull { it !in tried }
    }
}
