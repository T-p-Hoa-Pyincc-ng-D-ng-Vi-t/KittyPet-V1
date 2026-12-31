package com.pyincc.pet.voice

/**
 * Nhật ký ngắn của các lượt Mic/giọng đọc, chỉ nằm trong RAM và chỉ hiện trong Settings.
 * Không lưu xuống máy, không gửi đi đâu. Dùng để chủ dự án chụp màn hình khi Mic không trả lời
 * hoặc trả lời chậm (UAT-19, 14/12/2026), thay cho logcat khi không có máy tính.
 * Mỗi dòng: thời gian từ lần chạm Mic gần nhất, thời gian từ dòng trước, sự kiện.
 */
class VoiceTurnLog(private val capacity: Int = 14) {
    private val entries = ArrayDeque<String>()
    private var turnStartMs: Long? = null
    private var lastMs: Long? = null

    /** Chạm Mic (hoặc chạm Pet có câu nói): bắt đầu một lượt mới để đo thời gian. */
    fun startTurn(nowMs: Long, event: String) {
        turnStartMs = nowMs
        lastMs = null
        add(nowMs, event)
    }

    fun add(nowMs: Long, event: String) {
        val sinceTurn = turnStartMs?.let { nowMs - it }
        val sinceLast = lastMs?.let { nowMs - it }
        lastMs = nowMs
        val clean = event.replace(Regex("\\s+"), " ").trim().take(MAX_EVENT_CHARS)
        val line = buildString {
            append(sinceTurn?.let { formatMs(it) } ?: "—")
            if (sinceLast != null) append(" (+").append(formatMs(sinceLast)).append(")")
            append("  ").append(clean)
        }
        entries.addLast(line)
        while (entries.size > capacity) entries.removeFirst()
    }

    fun lines(): List<String> = entries.toList()

    companion object {
        const val MAX_EVENT_CHARS = 70

        fun formatMs(ms: Long): String =
            if (ms < 1_000L) "${ms}ms" else "%.1fs".format(java.util.Locale.ROOT, ms / 1_000.0)
    }
}
