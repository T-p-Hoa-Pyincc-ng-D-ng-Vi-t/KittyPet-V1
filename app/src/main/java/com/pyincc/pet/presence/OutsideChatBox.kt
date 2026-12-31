package com.pyincc.pet.presence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ChatInk = Color(0xFF203D36)

/**
 * Ô chat bằng chữ cho Pet ngoài Home (chủ dự án 17/12/2026: "Out home ... bàn phím không hiển thị").
 * Nằm trong cửa sổ nổi riêng, nhận được bàn phím; gửi xong thì đóng và trả bàn phím lại cho app đang mở.
 */
@Composable
internal fun OutsideChatBox(onSend: (String) -> Unit, onClose: () -> Unit) {
    var draft by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun submit() {
        val text = draft.trim()
        if (text.isEmpty()) return
        draft = ""
        keyboard?.hide()
        onSend(text)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() }; keyboard?.show() }
    Row(
        Modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(14.dp)).background(Color.White)
            .padding(start = 10.dp).testTag("outside_text_chatbox"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = draft, onValueChange = { draft = it.take(4096) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).focusRequester(focus).testTag("outside_text_input"),
            singleLine = true, textStyle = TextStyle(color = ChatInk, fontSize = 16.sp), cursorBrush = SolidColor(ChatInk),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
            decorationBox = { input ->
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    if (draft.isEmpty()) Text("Nói bằng chữ…", color = ChatInk.copy(alpha = .6f), fontSize = 16.sp)
                    input()
                }
            },
        )
        IconButton(onClick = { submit() }, enabled = draft.isNotBlank(), modifier = Modifier.size(48.dp).testTag("outside_text_send")) {
            Icon(Icons.AutoMirrored.Filled.Send, "Gửi", tint = ChatInk)
        }
        IconButton(onClick = { draft = ""; keyboard?.hide(); onClose() }, modifier = Modifier.size(48.dp).testTag("outside_text_close")) {
            Icon(Icons.Default.Close, "Đóng chat", tint = ChatInk)
        }
    }
}
