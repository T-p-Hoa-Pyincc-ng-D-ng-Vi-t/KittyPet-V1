package com.pyincc.pet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Chữ mô tả cho các nút (đọc màn hình). Người gọi dịch sẵn theo ngôn ngữ app. */
internal data class TalkLabels(
    val voiceOn: String = "Pet đang nói thành tiếng; chạm để tắt giọng",
    val voiceOff: String = "Pet đang im; chạm để bật giọng",
    val holdToTalk: String = "Bấm giữ để nói với Pet, buông tay để Pet trả lời",
    val toChat: String = "Chat bằng chữ",
    val toVoice: String = "Đang chat bằng chữ; chạm để nói bằng giọng",
)

private val TalkInk = Color(0xFF203D36)
private val TalkPurple = Color(0xFF6750A4)
private val Glass = Color(0xB3FFFFFF)

/**
 * Bộ nút nói chuyện dùng chung cho Pet trong Home và Pet ngoài Home (chủ dự án 14/12/2026):
 * nút loa nhỏ ở trên (bật/tắt Pet nói thành tiếng), nút Mic bấm giữ để nói ở dưới.
 * Khi chat bằng chữ: Mic tắt, chỗ nút Mic là biểu tượng bàn phím. Nút nổi, nền trắng trong mờ.
 */
@Composable
internal fun PetTalkControls(
    micOn: Boolean,
    listening: Boolean,
    voiceOn: Boolean,
    onVoiceToggle: () -> Unit,
    onMicPress: () -> Unit,
    onMicRelease: () -> Unit,
    onChatMode: () -> Unit,
    onVoiceMode: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    labels: TalkLabels = TalkLabels(),
    showChatSwitch: Boolean = true,
    /**
     * 26/12/2026 (như bản iPhone 0.5.6, Home): chạm Mic là nói chuyện, Kitty trả lời xong Mic tự mở lại,
     * im 5 giây thì Mic tắt; chạm lần nữa là tắt. false = bấm giữ để nói (Pet ngoài Home giữ như cũ).
     */
    tapToTalk: Boolean = false,
    /** Bản iPhone: Home chỉ có nút Mic; bật/tắt Pet nói thành tiếng nằm trong Cài đặt. */
    showSpeaker: Boolean = true,
    talkLabel: String = labels.holdToTalk,
) {
    val press by rememberUpdatedState(onMicPress)
    val release by rememberUpdatedState(onMicRelease)
    val small = if (compact) 32.dp else 38.dp
    val big = if (compact) 44.dp else 56.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // 14/12/2026 (chủ dự án): biểu tượng Voice (Pet nói), cùng biểu tượng với công tắc Voice trong Settings.
        if (showSpeaker) RoundButton(if (voiceOn) Icons.Default.RecordVoiceOver else Icons.Default.VoiceOverOff,
            if (voiceOn) labels.voiceOn else labels.voiceOff, small, active = false, tag = "pet_talk_speaker", onTap = onVoiceToggle)
        if (micOn) {
            if (showChatSwitch) RoundButton(Icons.Default.Keyboard, labels.toChat, small, active = false,
                tag = "pet_talk_to_chat", onTap = onChatMode)
            // Bấm giữ để nói; buông tay là tắt Mic và Pet trả lời.
            Box(
                Modifier.size(big).clip(CircleShape)
                    .background(if (listening) TalkPurple else Glass)
                    .border(1.dp, TalkPurple.copy(alpha = .7f), CircleShape)
                    .semantics { contentDescription = talkLabel }
                    .testTag("home_mic")
                    .pointerInput(tapToTalk) {
                        if (tapToTalk) detectTapGestures(onTap = { press() })
                        else detectTapGestures(onPress = {
                            press()
                            tryAwaitRelease()
                            release()
                        })
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Mic, null, tint = if (listening) Color.White else TalkInk, modifier = Modifier.size(big * .5f))
            }
        } else {
            RoundButton(Icons.Default.Keyboard, labels.toVoice, big, active = true, tag = "pet_talk_keyboard", onTap = onVoiceMode)
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, size: Dp, active: Boolean, tag: String, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (active) TalkPurple else Glass)
            .border(1.dp, TalkPurple.copy(alpha = .5f), CircleShape)
            .semantics { contentDescription = label }
            .testTag(tag)
            .pointerInput(Unit) { detectTapGestures(onTap = { tap() }) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) Color.White else TalkInk, modifier = Modifier.size(size * .55f))
    }
}
