package com.pyincc.pet.learning

/**
 * Bước 4 (18/12/2026): chỉ mục từ của bài đã học, giữ trong bộ nhớ, để Pet trả lời nhanh khi có nhiều bài.
 *
 * Chọn cách nhẹ nhất: code Kotlin trong app, không thêm thư viện, không tải gì (0 MB), chạy offline.
 * Không ghi chỉ mục xuống máy, nên không lưu bản chữ trơn như bảng SQLite FTS4. Mỗi lần danh sách bài đổi thì dựng lại (vài nghìn bài mất vài mili giây).
 *
 * Kết quả giống hệt quét hết danh sách: [LearnedRecall] chỉ khớp khi câu hỏi và tên bài có chung ít nhất một
 * từ có nghĩa, nên chỉ lấy các bài có chung một từ như vậy là không bỏ sót bài nào.
 */
class LearnedIndex(items: List<LearnedItem>) {
    val size: Int = items.size
    private val items = items.toList()
    private val byWord = HashMap<String, MutableList<Int>>()
    /** Bài có tên chỉ gồm từ đệm (ví dụ "Pet: ..."): không có từ để tra, luôn đưa vào để không bỏ sót. */
    private val always = mutableListOf<Int>()
    init {
        this.items.forEachIndexed { index, item ->
            val words = LearnedRecall.titleWords(item.value)
            if (words.isEmpty()) always.add(index)
            words.forEach { byWord.getOrPut(it) { mutableListOf() }.add(index) }
        }
    }

    /** Các bài có chung ít nhất một từ có nghĩa với câu hỏi, giữ đúng thứ tự cũ (bài mới học nằm cuối). */
    fun candidates(question: String): List<LearnedItem> {
        val words = LearnedRecall.contentWords(LearnedRecall.normalize(question))
        if (words.isEmpty()) return always.map { items[it] }
        val hits = sortedSetOf<Int>()
        hits.addAll(always)
        words.forEach { word -> byWord[word]?.let { hits.addAll(it) } }
        return hits.map { items[it] }
    }

    companion object {
        /** Dưới mức này quét thẳng danh sách cho đơn giản; trên mức này mới cần chỉ mục. */
        const val SCAN_LIMIT = 64
    }
}
