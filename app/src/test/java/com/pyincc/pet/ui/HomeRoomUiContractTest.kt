package com.pyincc.pet.ui

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeRoomUiContractTest {
    @Test fun `room art preserves its authored aspect ratio`() {
        val source = source("render3d/RoomBackdrop.kt")

        assertTrue(source.contains("contentScale = ContentScale.Fit"))
        assertFalse(source.contains("contentScale = ContentScale.FillBounds"))
    }

    @Test fun `pet reply surface scrolls instead of permanently truncating long text`() {
        val source = source("PetHomeLayout.kt")

        assertTrue(source.contains("verticalScroll(rememberScrollState())"))
        val reply = source.substringAfter("if (chatOpen && replyText.isNotBlank() && !keyboardVisible)")
            .substringBefore("Row(Modifier.fillMaxWidth()")
        assertTrue(reply.contains("heightIn(max = 48.dp)"))
        assertTrue(reply.contains("verticalScroll(rememberScrollState())"))
        assertFalse(reply.contains("TextOverflow.Ellipsis"))
        // 26/12/2026 (giống iPhone 0.5.6): ô nhắn chữ đi theo công tắc Pet nói thành tiếng, không có nút đóng riêng.
        assertFalse(source.contains("home_text_close"))
        assertFalse(source.contains("onSendText(input); onDraftChanged(\"\")"))
    }

    @Test fun `Home has one tap-to-talk Mic and the text box only when Pet voice is off`() {
        val source = source("PetHomeLayout.kt")
        // 26/12/2026 (giống iPhone 0.5.6; chủ dự án 24/12: "Khung chat chỉ hiển thị khi user tắt Voice",
        // "mic sẽ tắt sau 5 giây nếu không voice"). Thay hợp đồng bàn phím riêng ngày 16/12/2026.
        assertTrue(source.contains("LaunchedEffect(voiceOn) { chatOpen = !voiceOn }"))
        assertTrue(source.contains("tapToTalk = true, showSpeaker = false,"))
        assertTrue(source.contains("onChatMode = onChatMode, onVoiceMode = onVoiceMode, showChatSwitch = false,"))
        assertFalse(source.contains("pet_talk_to_chat"))
        assertFalse(source.contains("Icon(Icons.Default.Keyboard,"))
    }

    @Test fun `talk text beside the chat shows one history line and one current line`() {
        val layout = source("PetHomeLayout.kt")
        val main = source("MainActivity.kt")
        // Chủ dự án 17/12/2026: "chỉ hiển thị 1 dòng lịch sử và một dòng đang nói, xóa chat khi tắt app".
        val lines = layout.substringAfter("testTag(\"home_talk_lines\")").substringBefore("if (noticeText.isNotBlank()")
        assertTrue(lines.contains("home_talk_history"))
        assertTrue(lines.contains("home_talk_current"))
        assertFalse(lines.contains("maxLines = 2"))
        assertFalse(lines.contains("maxLines = 3"))
        assertTrue(lines.contains("TextOverflow.StartEllipsis"))
        val stop = main.substringAfter("Lifecycle.Event.ON_STOP ->").substringBefore("Lifecycle.Event.ON_RESUME ->")
        assertTrue(stop.contains("talkLog = emptyList()"))
        assertFalse(source("persistence/PetLocalPreferences.kt").contains("talk"))
    }

    @Test fun `the pink room is the same room art in another colour and is picked in the Decor box`() {
        val backdrop = source("render3d/RoomBackdrop.kt")
        val main = source("MainActivity.kt")
        // Chủ dự án 17/12/2026: "tạo thêm một home nữa background màu hồng cho nữ".
        assertTrue(backdrop.contains("PINK(\"Phòng hồng\", R.drawable.bg_room_pink)"))
        // 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel", như iPhone 0.5.7): không còn Phòng Noel, tuyết rơi, bộ Noel.
        assertFalse(backdrop.contains("NOEL("))
        assertFalse(backdrop.contains("bg_room_noel"))
        // 18/12/2026: phòng mèo hồng mới (ảnh chủ dự án vẽ), cũng 9:16, thảm tròn giữa sàn.
        assertTrue(backdrop.contains("KITTY(\"Phòng mèo hồng\", R.drawable.bg_room_cat)"))
        // 30/12/2026: 3 phòng ngủ là ảnh giả 3D 9:16 như các phòng khác, không có phòng 3D thật.
        listOf("night", "mint", "peach").forEach { color ->
            assertTrue(backdrop.contains("R.drawable.bg_bedroom_$color"))
            val art = listOf("src/main/res/drawable-nodpi/bg_bedroom_$color.webp",
                "app/src/main/res/drawable-nodpi/bg_bedroom_$color.webp").map { java.io.File(it) }.firstOrNull { it.exists() }
            assertTrue("bg_bedroom_$color.webp", art != null)
        }
        assertFalse(main.contains("NoelSnowfall"))
        assertFalse(main.contains("render3d.NoelDecor"))
        assertFalse(main.contains("NOEL_"))
        assertTrue(main.contains("localPreferences.clearOldNoelDecor()"))
        assertTrue(backdrop.contains("contentScale = ContentScale.Fit"))
        assertTrue(main.contains("RoomBackdrop(theme = roomTheme)"))
        assertTrue(main.contains("testTag(\"home_decor_room_theme\")"))
        assertTrue(main.contains("localPreferences.saveHomeRoomTheme(theme.name)"))
    }

    @Test fun `room decor is free for everyone and is not sold in the Store`() {
        val main = source("MainActivity.kt")
        // Chủ dự án 17/12/2026: "decor phòng sẽ được thay đổi free".
        assertTrue(main.contains("val ownedDecor = remember { RoomDecor.values().toSet() }"))
        val store = main.substringAfter("private fun StoreScreen(").substringBefore("private fun ScreenHeader(")
        assertTrue(store.contains("StatusPill(\"Miễn phí\")"))
        assertFalse(store.contains("Chờ Store mở bán"))
    }

    @Test fun `Home keeps only the Store icon and a floating Settings icon from the owner's icon set`() {
        val layout = source("PetHomeLayout.kt")
        val main = source("MainActivity.kt")
        // Chủ dự án 22/12/2026: "các menu chạy nhảy cười xóa, chỉ có icon Store chứa các decor thôi, bung rộng màn home ra".
        // 26/12/2026 (giống iPhone 0.5.6): icon đầu mèo Kitty 3D theo màu phòng thay bộ pyincc_*_round.
        assertTrue(layout.contains("kittyIcon(\"store\", roomIcons)"))
        assertTrue(layout.contains("kittyIcon(\"settings\", roomIcons)"))
        assertTrue(layout.contains("R.drawable.kitty_store_pink"))
        // 29/12/2026: Phòng Tết có bộ icon vàng kim riêng.
        listOf("store", "outhome", "settings").forEach { assertTrue(layout.contains("R.drawable.kitty_${it}_tet")) }
        assertFalse(layout.contains("_noel"))
        assertTrue(main.contains("roomIcons = roomTheme.name.lowercase()"))
        assertFalse(layout.contains("HomeActionChip"))
        assertFalse(layout.contains("clip(RoundedCornerShape(24.dp))"))
        assertTrue(main.contains("onOpenSettings = { openPage(AppPage.SETTINGS) }"))
        // "bắt buộc cho OutHome, vì không out nó giống các phiên bản thị trường".
        assertTrue(layout.contains("kittyIcon(\"outhome\", roomIcons)"))
        assertTrue(layout.contains("testTag(\"home_outhome_action\")"))
        assertTrue(main.contains("onOuthome = ::togglePetPresence"))
    }

    private fun source(relative: String): String = sequenceOf(
        Path.of("src/main/java/com/pyincc/pet/$relative"),
        Path.of("app/src/main/java/com/pyincc/pet/$relative"),
    ).first(Files::exists).let(Files::readString)
}
