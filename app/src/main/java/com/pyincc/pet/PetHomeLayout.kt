package com.pyincc.pet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pyincc.pet.ui.HomeResponsivePolicy
import com.pyincc.pet.localization.uiText
import kotlin.math.roundToInt

private val HomeInk = Color(0xFF203D36)
private enum class HomePanel { NONE, STATUS }

/** One room viewport, one collapsible menu, and a transparent bottom text composer. */
@Composable
internal fun PetHomeLayout(
    modifier: Modifier = Modifier,
    petName: String = "Kitty béo",
    micOn: Boolean = true,
    micListening: Boolean = false,
    /** 14/12/2026: Mic bấm giữ để nói, buông tay là tắt. */
    onMicPress: () -> Unit = {},
    onMicRelease: () -> Unit = {},
    /** Nút loa nổi ngay trên Mic: bật/tắt Pet nói thành tiếng (cùng công tắc Voice trong Settings). */
    voiceOn: Boolean = true,
    onVoiceToggle: () -> Unit = {},
    /** Chat bằng chữ: Mic tắt, chỗ nút Mic đổi thành bàn phím; chạm bàn phím để quay lại nói. */
    onChatMode: () -> Unit = {},
    onVoiceMode: () -> Unit = {},
    onDecor: () -> Unit,
    /** 22/12/2026: Settings nổi trên phòng (không còn ở thanh dưới), gắn ngay dưới nút Outhome. */
    onSettings: () -> Unit = {},
    /**
     * 22/12/2026 (chủ dự án: "bắt buộc cho OutHome, vì không out nó giống các phiên bản thị trường"):
     * nút Outhome luôn hiện trên Home; [outhomeOn] = Pet đang ở ngoài hoặc đang chờ quyền ra ngoài.
     */
    outhomeOn: Boolean = false,
    onOuthome: () -> Unit = {},
    onSendText: (String) -> Unit,
    onCloseChat: () -> Unit,
    noticeText: String = "",
    replyText: String = "",
    /**
     * 17/12/2026 (chủ dự án): chữ nói chuyện bên trái, ngoài khung chat, chỉ 2 dòng: [talkHistory] là câu trước,
     * [talkCurrent] là câu đang nói (Pet nói đến đâu chữ hiện đến đó). Mỗi dòng một hàng, không xuống dòng.
     */
    talkHistory: String = "",
    talkCurrent: String = "",
    talkCurrentIsPet: Boolean = false,
    /**
     * 26/12/2026 (như bản iPhone 0.5.6; chủ dự án 24/12: "chú ý các nút menu icon đẹp màu sắc phòng"): bộ icon đầu mèo
     * Kitty 3D cùng màu phòng ("kitty", "pink", "lavender"; 28/12/2026 bỏ bộ Noel).
     */
    roomIcons: String = "kitty",
    room: @Composable () -> Unit,
) {
    var panel by rememberSaveable { mutableStateOf(HomePanel.NONE) }
    var draft by rememberSaveable { mutableStateOf("") }
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    // 26/12/2026 (như bản iPhone 0.5.4, chủ dự án 24/12: "Khung chat chỉ hiển thị khi user tắt Voice"):
    // ô nhắn chữ chỉ hiện khi tắt "Pet nói thành tiếng" trong Cài đặt; bật thì Home chỉ có nút Mic.
    LaunchedEffect(voiceOn) { chatOpen = !voiceOn }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    fun closePanel() { focus.clearFocus(); panel = HomePanel.NONE }
    fun togglePanel(next: HomePanel) {
        focus.clearFocus()
        panel = if (panel == next) HomePanel.NONE else next
    }
    BackHandler(enabled = panel != HomePanel.NONE) { closePanel() }
    // 22/12/2026 (chủ dự án: "bung rộng màn home ra"): phòng phủ kín mép màn, không bo góc, không viền.
    BoxWithConstraints(modifier.fillMaxSize()
        .background(Color(0xFFF0E8FA)).testTag("home_root")) {
        var stableViewportHeight by remember(maxWidth) { mutableStateOf(maxHeight) }
        // Legacy Android may resize the window without reporting IME insets.
        // Never lower the retained scene height during a keyboard transition.
        SideEffect { if (maxHeight > stableViewportHeight) stableViewportHeight = maxHeight }
        val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0 ||
            stableViewportHeight - maxHeight > 112.dp
        val metrics = remember(maxWidth, stableViewportHeight) {
            HomeResponsivePolicy.measure(maxWidth.value.roundToInt(), stableViewportHeight.value.roundToInt())
        }
        val controlsHeight = 72.dp
        val headerHeight = 48.dp + if (noticeText.isNotBlank() && !keyboardVisible) 48.dp else 0.dp
        val roomTop = headerHeight + (2 * metrics.topPaddingDp).dp
        val bottomInset = if (keyboardVisible) 8.dp else controlsHeight
        val dockHeight = minOf(300.dp,
            (maxHeight - roomTop - bottomInset - 8.dp).coerceAtLeast(0.dp))
        val dockWidth = (maxWidth - (2 * metrics.horizontalPaddingDp).dp).coerceAtLeast(0.dp)
        // Reserve actual room space for controls and menu. Previously both
        // panels painted over the same full-height Pet canvas.
        // Chế độ nói (Mic bật): không có thanh chat dưới, phòng Pet dùng hết chiều cao.
        val sceneHeight = if (keyboardVisible || !chatOpen) stableViewportHeight else
            (stableViewportHeight - controlsHeight)
                .coerceAtLeast(0.dp)

        Box(Modifier.align(Alignment.TopStart).fillMaxWidth()
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .requiredHeight(sceneHeight).testTag("home_room")) { room() }

        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .padding(horizontal = metrics.horizontalPaddingDp.dp, vertical = metrics.topPaddingDp.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(petName.trim().ifBlank { "Kitty béo" }, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFF6750A4),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("home_name"))
                // Chữ nổi thẳng trên nền phòng, không khung màu (14/12/2026). Chỉ 1 dòng lịch sử + 1 dòng đang nói (17/12/2026).
                // Đang chat chữ thì câu Pet đã nằm trong khung chat dưới, bên trái chỉ giữ dòng lịch sử.
                val showCurrent = talkCurrent.isNotBlank() && !(chatOpen && talkCurrentIsPet)
                if (!keyboardVisible && (talkHistory.isNotBlank() || showCurrent)) Column(
                    Modifier.fillMaxWidth().padding(top = 4.dp).testTag("home_talk_lines"),
                ) {
                    if (talkHistory.isNotBlank()) Text(talkHistory, color = HomeInk.copy(alpha = 0.72f), fontSize = 13.sp,
                        style = FloatingTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("home_talk_history"))
                    // Câu dài: giữ phần cuối (chữ đang đọc), cắt phần đầu.
                    if (showCurrent) Text(talkCurrent, color = if (talkCurrentIsPet) Color(0xFF6750A4) else HomeInk,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold, style = FloatingTextStyle,
                        maxLines = 1, overflow = TextOverflow.StartEllipsis,
                        modifier = Modifier.testTag("home_talk_current"))
                }
                if (noticeText.isNotBlank() && !keyboardVisible) TextButton(
                    onClick = { togglePanel(HomePanel.STATUS) }, contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("home_voice_status"),
                ) {
                    Text(noticeText, color = HomeInk, fontSize = 11.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(" ⓘ", color = HomeInk)
                }
            }
            // 22/12/2026 (chủ dự án): bỏ menu động tác, chỉ giữ icon Store chứa đồ trang trí; nút Outhome bắt buộc,
            // Settings gắn ngay dưới Outhome trong cùng một khung nổi trên phòng. Mọi nút dùng bộ icon gốc chủ dự án gửi
            // (pyincc_*.png), cắt tròn phần hình, bỏ chữ.
            Column(Modifier.align(Alignment.Top).padding(start = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KittyIconButton(kittyIcon("store", roomIcons), uiText("Store · Trang trí"),
                    onClick = { closePanel(); onDecor() }, modifier = Modifier.testTag("home_decor_action"))
                Column(Modifier.clip(RoundedCornerShape(30.dp)).background(Color(0x8CFFFFFF)).padding(4.dp)
                    .testTag("home_outhome_group"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val outhomeLabel = if (outhomeOn) uiText("Pet đang ở ngoài · chạm để gọi Pet về")
                        else uiText("Outhome · đưa Pet ra ngoài màn hình")
                    KittyIconButton(kittyIcon("outhome", roomIcons), outhomeLabel,
                        onClick = { closePanel(); onOuthome() },
                        modifier = Modifier.testTag("home_outhome_action").semantics { selected = outhomeOn },
                        active = outhomeOn)
                    KittyIconButton(kittyIcon("settings", roomIcons), uiText("Settings"),
                        onClick = { closePanel(); onSettings() }, modifier = Modifier.testTag("pet_nav_Settings"),
                        size = 44.dp)
                }
            }
        }

        AnimatedVisibility(visible = panel != HomePanel.NONE && dockHeight > 0.dp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset),
            enter = expandVertically(expandFrom = Alignment.Bottom),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom)) {
            Surface(Modifier.size(dockWidth, dockHeight).testTag("home_panel"),
                shape = RoundedCornerShape(18.dp), color = Color(0xF2F6F0FF)) {
                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(uiText("Mic / Voice"), color = HomeInk, modifier = Modifier.weight(1f))
                        IconButton(onClick = { closePanel() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, uiText("Thu gọn trạng thái"), tint = HomeInk)
                        }
                    }
                    Text(noticeText, color = HomeInk, fontSize = 14.sp,
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                            .testTag("home_full_voice_status"))
                }
            }
        }

        if (chatOpen) Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().imePadding().heightIn(max = controlsHeight)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Color(0xF9FAF8FF))
                .padding(horizontal = 8.dp, vertical = 8.dp).testTag("home_text_footer")) {
                if (chatOpen && replyText.isNotBlank() && !keyboardVisible) Text(replyText, color = HomeInk, fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 48.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Color.White)
                        .verticalScroll(rememberScrollState()).padding(horizontal = 8.dp).testTag("home_text_reply"))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (chatOpen) {
                        Box(Modifier.weight(1f)) { HomeTextComposer({ input -> onSendText(input); draft = "" }, draft, { draft = it }) }
                    }
                }
        }
        // 26/12/2026 (như bản iPhone 0.5.6): chỉ một nút Mic, chạm là nói chuyện, chạm lần nữa là tắt. Không còn nút loa
        // và nút bàn phím ở Home: bật/tắt Pet nói thành tiếng trong Cài đặt; tắt thì ô nhắn chữ hiện ở dưới.
        if (!keyboardVisible) PetTalkControls(
            micOn = true, listening = micListening, voiceOn = voiceOn,
            onVoiceToggle = onVoiceToggle, onMicPress = onMicPress, onMicRelease = onMicRelease,
            onChatMode = onChatMode, onVoiceMode = onVoiceMode, showChatSwitch = false,
            tapToTalk = true, showSpeaker = false,
            talkLabel = uiText(if (micListening) "Kitty đang nghe; chạm để tắt Mic" else "Chạm để nói chuyện với Kitty"),
            labels = TalkLabels(
                voiceOn = uiText("Pet đang nói thành tiếng; chạm để tắt giọng"),
                voiceOff = uiText("Pet đang im; chạm để bật giọng"),
                holdToTalk = uiText("Bấm giữ để nói với Pet, buông tay để Pet trả lời"),
                toChat = uiText("Chat bằng chữ"),
                toVoice = uiText("Đang chat bằng chữ; chạm để nói bằng giọng"),
            ),
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = (if (chatOpen) controlsHeight else 0.dp) + 12.dp),
        )
    }
}

@Composable
private fun HomeTextComposer(onSendText: (String) -> Unit, draft: String, onDraftChanged: (String) -> Unit) {
    val focus = LocalFocusManager.current
    fun submit() {
        val input = draft.trim()
        if (input.isBlank()) return
        onSendText(input); focus.clearFocus()
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White)
        .padding(start = 8.dp).testTag("home_text_chatbox"), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value = draft, onValueChange = { onDraftChanged(it.take(4096)) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("home_text_input"),
            singleLine = true, textStyle = TextStyle(color = HomeInk, fontSize = 16.sp),
            cursorBrush = SolidColor(HomeInk), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            decorationBox = { input -> Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                if (draft.isEmpty()) Text(uiText("Nói bằng chữ…"), color = HomeInk.copy(alpha = .6f), fontSize = 16.sp)
                input()
            } })
        IconButton(onClick = { submit() }, enabled = draft.isNotBlank(), modifier = Modifier.size(48.dp).testTag("home_text_send")) {
            Icon(Icons.AutoMirrored.Filled.Send, uiText("Gửi"), tint = HomeInk)
        }
    }
}

/** Ảnh icon đầu mèo Kitty 3D theo loại nút và màu phòng (26/12/2026, như bản iPhone 0.5.1; 29/12 thêm Phòng Tết vàng kim). */
internal fun kittyIcon(kind: String, room: String): Int = when (kind) {
    "store" -> when (room) { "pink" -> R.drawable.kitty_store_pink; "lavender" -> R.drawable.kitty_store_lavender
        "tet" -> R.drawable.kitty_store_tet; else -> R.drawable.kitty_store_kitty }
    "outhome" -> when (room) { "pink" -> R.drawable.kitty_outhome_pink; "lavender" -> R.drawable.kitty_outhome_lavender
        "tet" -> R.drawable.kitty_outhome_tet; else -> R.drawable.kitty_outhome_kitty }
    else -> when (room) { "pink" -> R.drawable.kitty_settings_pink; "lavender" -> R.drawable.kitty_settings_lavender
        "tet" -> R.drawable.kitty_settings_tet; else -> R.drawable.kitty_settings_kitty }
}

/** Nút đầu mèo Kitty 3D (ảnh nền trong suốt, có bóng và viền sẵn). [active]: Outhome đang bật thì có chấm xanh. */
@Composable
internal fun KittyIconButton(
    art: Int, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 56.dp, active: Boolean = false,
) {
    Box(modifier.size(size).clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
        .semantics { contentDescription = label }) {
        Image(painterResource(art), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        if (active) Box(Modifier.align(Alignment.BottomEnd).size(size * 0.28f).clip(CircleShape)
            .background(Color(0xFF3DBE7A)).border(2.dp, Color.White, CircleShape))
    }
}

/** Chữ nổi trên nền phòng: không khung màu, viền sáng mờ quanh nét chữ để đọc được trên mọi nền. */
internal val FloatingTextStyle = TextStyle(shadow = Shadow(color = Color.White, offset = Offset(0f, 0f), blurRadius = 8f))

/**
 * Nút tròn dùng icon gốc của chủ dự án (22/12/2026). Ảnh *_round.png cắt đúng điểm ảnh từ tile gốc,
 * chỉ thêm mặt nạ tròn, viền trắng mảnh để nổi trên mọi màu phòng.
 */
@Composable
internal fun OriginalIconButton(
    art: Int, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 48.dp,
    ring: Color = Color(0xE6FFFFFF),
) {
    Image(painterResource(art), contentDescription = null, contentScale = ContentScale.Fit,
        modifier = modifier.size(size).clip(CircleShape)
            .border(2.dp, ring, CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label })
}
