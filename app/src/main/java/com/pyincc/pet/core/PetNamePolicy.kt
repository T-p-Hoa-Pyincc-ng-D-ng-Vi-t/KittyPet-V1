package com.pyincc.pet.core

/**
 * Tên Pet người dùng gõ trong Settings.
 * Ô nhập giữ nguyên chữ đang gõ (kể cả trống), nhưng Home và lời thoại luôn dùng tên hợp lệ.
 */
object PetNamePolicy {
    const val DEFAULT_NAME = "Kitty béo"
    const val MAX_CHARS = 24

    /** Giới hạn độ dài ngay khi gõ; không cắt khoảng trắng để không làm nhảy con trỏ. */
    fun input(raw: String): String = raw.replace(Regex("[\\r\\n\\t]"), " ").take(MAX_CHARS)

    /** Tên Pet thực sự dùng ở tiêu đề Home và lời thoại. */
    fun effective(raw: String): String = input(raw).trim().replace(Regex("\\s+"), " ").ifBlank { DEFAULT_NAME }
}
