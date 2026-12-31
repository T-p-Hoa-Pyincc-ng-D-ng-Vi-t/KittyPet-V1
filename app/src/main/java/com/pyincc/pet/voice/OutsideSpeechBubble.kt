package com.pyincc.pet.voice

/**
 * Chữ câu Pet nói ngoài Home (chủ dự án 31/12/2026: "Text khi voice mới bắt đầu hiện ra, nói tới đâu xong thì text
 * tự xóa"):
 * - Chưa phát giọng: chưa hiện chữ.
 * - Giọng bắt đầu: chữ hiện dần theo từ đang đọc ([SpokenTextReveal]).
 * - Nói xong: hiện trọn câu một chút rồi tự xóa (2 giây, như bản iOS "clears 2 s after").
 * - Giọng không phát được (lỗi, máy không có giọng): hiện trọn câu lâu hơn để người dùng kịp đọc.
 */
object OutsideSpeechBubble {
    /** Nói xong thì chữ còn chừng này rồi tự xóa. */
    const val CLEAR_AFTER_SPOKEN_MS = 2_000L
    /** Không phát được giọng: giữ câu cho người dùng đọc. */
    const val HOLD_UNSPOKEN_MS = 4_000L
    /** Trong lúc nói, chữ được làm mới liên tục; giữ dài để không tự tắt giữa câu. */
    const val HOLD_WHILE_SPEAKING_MS = 20_000L
    /**
     * Một số máy không báo lúc giọng bắt đầu. Quá chừng này kể từ lúc gửi câu cho giọng đọc mà vẫn đang nói thì coi
     * như đã bắt đầu, để chữ không bị mất cả câu.
     */
    const val START_GRACE_MS = 2_500L

    data class Show(val text: String, val holdMs: Long)

    /**
     * [started] = máy đã báo giọng bắt đầu; [sinceRequestMs] = thời gian từ lúc gửi câu; [sinceStartMs] = thời gian
     * từ lúc giọng bắt đầu (dùng ước lượng khi máy không báo từ đang đọc).
     */
    fun show(line: String, started: Boolean, done: Boolean, rangeEnd: Int, sinceRequestMs: Long, sinceStartMs: Long): Show {
        if (done) return Show(line, if (started) CLEAR_AFTER_SPOKEN_MS else HOLD_UNSPOKEN_MS)
        val begun = started || sinceRequestMs >= START_GRACE_MS
        if (!begun) return Show("", HOLD_WHILE_SPEAKING_MS)
        val elapsed = if (started) sinceStartMs else sinceRequestMs - START_GRACE_MS
        return Show(SpokenTextReveal.visible(line, speaking = true, rangeEnd = rangeEnd, elapsedMs = elapsed), HOLD_WHILE_SPEAKING_MS)
    }
}
