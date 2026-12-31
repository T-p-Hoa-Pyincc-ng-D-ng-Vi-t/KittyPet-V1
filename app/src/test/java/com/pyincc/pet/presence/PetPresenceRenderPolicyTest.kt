package com.pyincc.pet.presence

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetPresenceRenderPolicyTest {
    @Test fun `home owns only the in-app room pet`() {
        val plan = PetPresenceRenderPolicy.plan(PetPresence.HOME)

        assertTrue(plan.showRoomPet)
        assertFalse(plan.showOverlayPet)
        assertFalse(plan.overlayOpaque)
    }

    @Test fun `outside owns only a transparent overlay pet`() {
        val plan = PetPresenceRenderPolicy.plan(PetPresence.OUTSIDE)

        assertFalse(plan.showRoomPet)
        assertTrue(plan.showOverlayPet)
        assertFalse(plan.overlayOpaque)
    }

    @Test fun `missing overlay permission keeps pet at home`() {
        assertTrue(PetPresenceRenderPolicy.resolveOutsideRequest(canDrawOverlays = false) == PetPresence.HOME)
        assertTrue(PetPresenceRenderPolicy.resolveOutsideRequest(canDrawOverlays = true) == PetPresence.OUTSIDE)
    }

    @Test fun `overlay service source stays translucent and room-free`() {
        val source = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
        ).first(Files::exists).let(Files::readString)

        assertTrue(source.contains("PixelFormat.TRANSLUCENT"))
        assertTrue(source.contains("setBackgroundColor(Color.TRANSPARENT)"))
        assertTrue(source.contains("setViewTreeLifecycleOwner"))
        assertTrue(source.contains("setViewTreeSavedStateRegistryOwner"))
        assertTrue(source.contains("setViewTreeViewModelStoreOwner"))
        assertTrue(source.contains("PetPresenceRuntime.visible()"))
        // uat-25 crash: khung kéo bọc ComposeView là gốc cửa sổ, phải có lifecycle owner trước khi gắn vào WindowManager.
        val host = source.substringAfter("OverlayDragHost(this).apply {").substringBefore("addView(view")
        assertTrue(host.contains("setViewTreeLifecycleOwner(this@PetPresenceService)"))
        assertTrue(host.contains("setViewTreeSavedStateRegistryOwner(this@PetPresenceService)"))
        assertTrue(host.contains("setViewTreeViewModelStoreOwner(this@PetPresenceService)"))
        assertFalse(source.contains("RoomBackdrop"))
        assertFalse(source.contains("bg_room_full"))
    }

    @Test fun `outside talk controls sit fixed at the right edge, apart from the Pet window`() {
        val service = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
        ).first(Files::exists).let(Files::readString)
        val layer = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/OutsideTalkLayer.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/OutsideTalkLayer.kt"),
        ).first(Files::exists).let(Files::readString)
        // Chủ dự án 16/12/2026: "khi out home cố định bên góc phải không để sát pet".
        val controls = service.substringAfter("private fun addControls()").substringBefore("private fun createNotificationChannel()")
        assertTrue(controls.contains("com.pyincc.pet.PetTalkControls("))
        assertTrue(controls.contains("gravity = Gravity.END or Gravity.CENTER_VERTICAL"))
        assertTrue(controls.contains("setViewTreeLifecycleOwner(this@PetPresenceService)"))
        assertTrue(service.contains("controlsView?.let { view -> runCatching { windowManager?.removeView(view) } }"))
        assertFalse(layer.contains("PetTalkControls("))
    }

    @Test fun `outside talk shows one history line and one current line, and actions wait while the Mic listens`() {
        val service = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
        ).first(Files::exists).let(Files::readString)
        val layer = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/OutsideTalkLayer.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/OutsideTalkLayer.kt"),
        ).first(Files::exists).let(Files::readString)
        // Chủ dự án 17/12/2026: "chỉ hiển thị 1 dòng lịch sử và một dòng đang nói".
        assertTrue(layer.contains("outside_talk_history"))
        assertTrue(layer.contains("outside_talk_current"))
        assertFalse(layer.contains("maxLines = 4"))
        assertTrue(service.contains("com.pyincc.pet.voice.TalkLines.push("))
        // Pet không đổi tư thế hay tự đi lúc đang nghe/nói. Chạm thì phản ứng ngay (21/12/2026), lúc nghe câu đáp hiện chữ.
        assertTrue(service.substringAfter("private fun outsideBusy()").substringBefore("private var lastTouchAtMs").contains("listeningState.value"))
        assertTrue(service.contains("reactToTouchNow {"))
        assertFalse(service.contains("runOrQueueTouch"))
        assertTrue(service.contains("if (outsideBusy()) continue"))
        assertTrue(service.contains("onReplyAnimation(com.pyincc.pet.petlife.PetAnimation.LISTENING)"))
    }

    @Test fun `outside Home has a keyboard chat box and a Mic that can be switched off`() {
        val service = sequenceOf(
            Path.of("src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
            Path.of("app/src/main/java/com/pyincc/pet/presence/PetPresenceService.kt"),
        ).first(Files::exists).let(Files::readString)
        // Chủ dự án 17/12/2026: "Out home không tắt mic được, bàn phím không hiển thị".
        assertTrue(service.contains("onChatMode = { toggleOutsideChat() }, onVoiceMode = { closeOutsideChat() }, showChatSwitch = true,"))
        assertTrue(service.contains("micOn = !chatOpenState.value"))
        assertTrue(service.contains("OutsideChatBox("))
        val listen = service.substringAfter("private fun listenOnce(").substringBefore("runtime.startListening()")
        assertTrue(listen.contains("if (listeningState.value) {"))
        assertTrue(listen.contains("runtime.stopListening()"))
        assertTrue(listen.contains("if (listening && !micHeld) mainHandler.post { if (!micHeld) runtime.releaseToFinish() }"))
        // Ô chat nhận bàn phím; cửa sổ nút vẫn không giữ bàn phím.
        val chat = service.substringAfter("private fun toggleOutsideChat()").substringBefore("private fun closeOutsideChat()")
        assertTrue(chat.contains("SOFT_INPUT_STATE_VISIBLE"))
        assertFalse(chat.contains("FLAG_NOT_FOCUSABLE"))
        assertTrue(service.substringAfter("override fun onDestroy()").contains("closeOutsideChat()"))
    }
}
