package com.pyincc.pet.presence

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// 31/12/2026 (ảnh thử UAT-1 trên máy thật): chữ xanh đậm viền trắng mờ gần như không đọc được trên màn hình tối
// và ảnh nhiều màu. Ngoài Home đổi sang chữ trắng viền tối kiểu phụ đề: đọc được trên nền sáng lẫn tối, vẫn không khung.
private val TalkInk = Color.White
private val OutsideTextStyle = androidx.compose.ui.text.TextStyle(
    shadow = androidx.compose.ui.graphics.Shadow(color = Color.Black.copy(alpha = 0.9f),
        offset = androidx.compose.ui.geometry.Offset(0f, 1f), blurRadius = 6f),
)

/**
 * Lớp nói chuyện của Pet ngoài Home (chủ dự án 14/12/2026: "render 1 nút cho all action trong ngoài").
 * Nút loa và Mic bấm giữ nằm ở cửa sổ riêng, cố định mép phải màn hình (16/12/2026).
 * Chữ phía trên Pet: 17/12/2026 chỉ 2 dòng, [history] là câu trước, [bubble] là câu đang nói hoặc trạng thái Mic.
 */
@Composable
internal fun OutsideTalkLayer(
    history: String = "",
    bubble: String,
    /** Phần mép phải của cửa sổ Pet đang nằm dưới cột nút loa/Mic; chữ chừa chỗ đó để không chui dưới nút. */
    endInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Box(Modifier.fillMaxSize()) {
        // Chữ nổi, không khung màu (chủ dự án 14/12/2026); viền sáng mờ để đọc được trên mọi màn hình.
        if (bubble.isNotBlank()) Column(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp + endInset, top = 4.dp, bottom = 4.dp).testTag("outside_talk_bubble"),
        ) {
            if (history.isNotBlank()) Text(
                history, color = TalkInk.copy(alpha = 0.85f), fontSize = 12.sp,
                style = OutsideTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("outside_talk_history"),
            )
            // Câu dài: giữ phần cuối (chữ đang đọc), cắt phần đầu.
            Text(
                bubble, color = TalkInk, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                style = OutsideTextStyle, maxLines = 1, overflow = TextOverflow.StartEllipsis,
                modifier = Modifier.testTag("outside_talk_current"),
            )
        }
        // 16/12/2026 (chủ dự án): loa và Mic không nằm sát Pet nữa; chúng ở cửa sổ riêng, cố định mép phải
        // màn hình (PetPresenceService.addControls). Lớp này chỉ còn chữ.
    }
}
