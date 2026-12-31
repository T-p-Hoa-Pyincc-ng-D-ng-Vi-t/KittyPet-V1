package com.pyincc.pet.voice

/**
 * Chữ nói chuyện nổi trên nền (chủ dự án 17/12/2026: "chỉ hiển thị 1 dòng lịch sử và một dòng đang nói,
 * xóa chat khi tắt app"). Giữ tối đa 2 câu: câu trước (lịch sử) và câu đang nói.
 * Chỉ nằm trong bộ nhớ, không lưu xuống máy: tắt app là mất.
 */
object TalkLines {
    enum class Speaker { USER, PET }

    data class Line(val speaker: Speaker, val text: String)

    /**
     * Thêm một câu. Người dùng còn đang nói (Mic trả chữ tạm nhiều lần) thì thay câu người dùng cuối,
     * không đẩy thành lịch sử. Pet nói lại đúng câu vừa nói thì không thêm lần nữa.
     */
    fun push(log: List<Line>, speaker: Speaker, text: String): List<Line> {
        val clean = text.trim()
        if (clean.isEmpty()) return log
        val last = log.lastOrNull()
        val sameTurn = last != null && last.speaker == speaker && (speaker == Speaker.USER || last.text == clean)
        val next = if (sameTurn) log.dropLast(1) + Line(speaker, clean) else log + Line(speaker, clean)
        return next.takeLast(2)
    }

    /** Dòng lịch sử: câu ngay trước câu đang nói. */
    fun history(log: List<Line>): Line? = if (log.size >= 2) log[log.size - 2] else null

    /** Dòng đang nói: câu mới nhất. */
    fun current(log: List<Line>): Line? = log.lastOrNull()
}
