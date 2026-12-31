package com.pyincc.pet.persistence

/**
 * Voice và Mic là cài đặt dùng chung cho mọi trang, người dùng chọn một lần trong Settings
 * và giữ nguyên cho các lần mở sau. Lần cài đầu tiên: cả hai BẬT.
 * Mic BẬT chỉ nghĩa là sẵn sàng; Pet chỉ nghe sau khi người dùng chạm nút Mic ở Home.
 */
internal object MicLaunchPolicy {
    fun initialEnabled(saved: Boolean?): Boolean = saved ?: true
}
