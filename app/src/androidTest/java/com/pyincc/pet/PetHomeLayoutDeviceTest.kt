package com.pyincc.pet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Run on device: a single collapsed chat and a single Home decor action. */
class PetHomeLayoutDeviceTest {
    @get:Rule val compose = createComposeRule()
    private val height = mutableStateOf(480.dp)
    private val events = mutableListOf<String>()

    // 26/12/2026 (giống iPhone 0.5.6): ô nhắn chữ chỉ hiện khi tắt Pet nói thành tiếng; Home luôn có một nút Mic chạm để nói.
    private val voiceOn = mutableStateOf(true)

    private fun show(reply: String = "", name: String = "Boss Pet", initialVoiceOn: Boolean = true) {
        voiceOn.value = initialVoiceOn
        compose.setContent { MaterialTheme { Box(Modifier.size(320.dp, height.value)) {
            PetHomeLayout(petName = name, voiceOn = voiceOn.value, onDecor = { events.add("decor") },
                onSettings = { events.add("settings") }, onOuthome = { events.add("outhome") },
                replyText = reply, onSendText = { events.add("text:$it") },
                onMicPress = { events.add("mic") },
                onCloseChat = {},
                room = { Box(Modifier.fillMaxSize().testTag("test_room_content")) })
        } } }
    }

    @Test fun voiceOnShowsOnlyTheMicAndNoKeyboardButton() {
        show()
        compose.onAllNodesWithTag("home_text_chatbox").assertCountEquals(0)
        compose.onAllNodesWithTag("pet_talk_to_chat").assertCountEquals(0)
        compose.onAllNodesWithTag("home_text_close").assertCountEquals(0)
    }

    @Test fun voiceOffOpensSingleChatAndVoiceOnHidesIt() {
        show(initialVoiceOn = false)
        compose.waitForIdle()
        compose.onAllNodesWithTag("home_text_chatbox").assertCountEquals(1)
        compose.runOnIdle { voiceOn.value = true }
        compose.waitForIdle()
        compose.onAllNodesWithTag("home_text_chatbox").assertCountEquals(0)
    }

    @Test fun sendDispatchesOnceAndClearsDraft() {
        show(initialVoiceOn = false)
        compose.onNodeWithTag("home_text_input").performTextInput("Xin chào Pet")
        compose.onNodeWithTag("home_text_send").performClick()
        compose.runOnIdle { assertEquals(listOf("text:Xin chào Pet"), events) }
        compose.onNodeWithTag("home_text_input").assertTextEquals("")
    }

    @Test fun decorIsOneFloatingAction() {
        show(); compose.onAllNodesWithTag("home_decor_action").assertCountEquals(1)
        compose.onNodeWithTag("home_decor_action").performClick()
        compose.runOnIdle { assertEquals(listOf("decor"), events) }
    }

    /** 22/12/2026: chỉ icon Store (đồ trang trí) và Settings nổi trên phòng; không còn hàng nút động tác. */
    @Test fun storeAndSettingsFloatOverTheRoom() {
        show(); compose.onAllNodesWithTag("pet_nav_Settings").assertCountEquals(1)
        compose.onNodeWithTag("pet_nav_Settings").performClick()
        compose.onNodeWithTag("home_decor_action").performClick()
        compose.runOnIdle { assertEquals(listOf("settings", "decor"), events) }
    }

    /** 22/12/2026: "bắt buộc cho OutHome" — nút Outhome luôn hiện trên Home, Settings gắn cùng khung. */
    @Test fun outhomeIsAlwaysOnHome() {
        show(); compose.onAllNodesWithTag("home_outhome_action").assertCountEquals(1)
        compose.onNodeWithTag("home_outhome_action").performClick()
        compose.runOnIdle { assertEquals(listOf("outhome"), events) }
    }

    @Test fun replyAppearsInTheChatOnlyWhenVoiceIsOff() {
        show("Boss Pet đây!")
        compose.onAllNodesWithTag("home_text_reply").assertCountEquals(0)
        compose.runOnIdle { voiceOn.value = false }
        compose.onNodeWithTag("home_text_reply").assertIsDisplayed()
    }

    @Test fun roomHeightIsStableOnLegacyImeResize() {
        show(); compose.onNodeWithTag("test_room_content").assertHeightIsEqualTo(480.dp)
        compose.runOnIdle { height.value = 280.dp }
        compose.onNodeWithTag("test_room_content").assertHeightIsEqualTo(480.dp)
    }
}
