package com.pyincc.pet.presence

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.pyincc.pet.petlife.PetIdleAnimationPolicy
import com.pyincc.pet.petlife.PetSpeechRuntime
import com.pyincc.pet.render3d.WebViewPet
import com.pyincc.pet.ui.PetOverlaySizing
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Foreground overlay boundary for the single Pet renderer. It owns no Pet/Core state. */
class PetPresenceService : Service(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceViewModelStore = ViewModelStore()
    private var overlay: OverlayDragHost? = null
    /** 16/12/2026 (chủ dự án): loa + Mic ở cửa sổ riêng, cố định mép phải màn hình, không sát Pet. */
    private var controlsView: ComposeView? = null
    /** Ô chat bằng chữ ngoài Home: cửa sổ riêng nhận bàn phím, chỉ có khi người dùng bấm nút bàn phím. */
    private var chatView: ComposeView? = null
    /** Đang chat bằng chữ ngoài Home: Mic tắt, chỗ nút Mic là nút bàn phím (giống Home). */
    private val chatOpenState = androidx.compose.runtime.mutableStateOf(false)
    /** Ngón tay còn giữ nút Mic. Buông trước khi Mic kịp bật thì Mic tự dừng ngay khi bật (17/12/2026). */
    private var micHeld = false
    /** Động tác Pet đáp lại sau một lượt Mic; cửa sổ Pet gắn vào đây. */
    private var micReaction: ((com.pyincc.pet.petlife.PetAnimation) -> Unit)? = null
    /** Đang kéo Pet hoặc đang đi vài bước: không chồng hai chuyển động lên nhau. */
    private var walkAnimator: android.animation.ValueAnimator? = null
    private var dragging = false
    private var windowManager: WindowManager? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var overlaySize = 0
    private var overlayHeight = 0
    private var currentSpot: OuthomePlacement.Spot? = null
    /** true trong lúc cửa sổ Pet đang dịch: renderer phát clip Walk. */
    private val walkingState = androidx.compose.runtime.mutableStateOf(false)
    private val session = OuthomeSession()
    /** Pet 2D nhẹ (máy yếu) hay Pet 3D: theo Settings, mặc định tự động theo cấu hình máy. */
    private var goingHome = false

    /**
     * Pet ngoài Home nói thành tiếng (chủ dự án 14/12/2026: "Pet out có action nhưng không nghe thấy pet nói").
     * Câu nói chạy song song với động tác, như ở Home. Theo công tắc Voice trong Settings.
     */
    private var voice: com.pyincc.pet.voice.VoiceRuntime? = null
    private val touchVoice = com.pyincc.pet.petlife.TouchVoicePolicy()
    private val prefs by lazy { runCatching { com.pyincc.pet.persistence.PetLocalPreferences(this) }.getOrNull() }

    private fun petName(): String = runCatching { prefs?.loadPetName() }.getOrNull()?.trim()?.ifBlank { null } ?: "Kitty béo"

    private fun startVoice() {
        if (voice != null) return
        val language = runCatching { prefs?.loadUiLanguage() }.getOrNull() ?: com.pyincc.pet.localization.UiLanguage.VIETNAMESE
        voice = runCatching { com.pyincc.pet.voice.VoiceRuntime(this, language) }.getOrNull()?.also { runtime ->
            runtime.onSpeechDone = {
                PetSpeechRuntime.store.stopSpeaking()
                showSpokenLine(done = true)
            }
            runtime.onSpeechError = {
                PetSpeechRuntime.store.stopSpeaking()
                showSpokenLine(done = true)
            }
            runtime.onSpeechProgress = { end -> spokenRangeEnd = end; showSpokenLine(done = false) }
            // 31/12/2026: chữ chỉ hiện khi giọng thật sự bắt đầu nói.
            runtime.onSpeechStart = {
                if (!spokenStarted) {
                    spokenStarted = true
                    spokenStartedAtMs = android.os.SystemClock.elapsedRealtime()
                    showSpokenLine(done = false)
                }
            }
        }
    }

    /** Dòng đang nói phía trên Pet ngoài Home: câu người dùng nói, câu Pet đáp, hoặc trạng thái Mic. */
    private val bubbleState = androidx.compose.runtime.mutableStateOf("")
    /**
     * 17/12/2026 (chủ dự án): chỉ 1 dòng lịch sử + 1 dòng đang nói. Lịch sử chỉ nằm trong bộ nhớ của lần
     * ra ngoài này; Pet về Home hay tắt app là mất.
     */
    private var talkLog = emptyList<com.pyincc.pet.voice.TalkLines.Line>()
    private val historyState = androidx.compose.runtime.mutableStateOf("")
    /** 31/12/2026: số px mép phải cửa sổ Pet nằm dưới cột nút loa/Mic, để chữ thoại chừa chỗ (không chui dưới nút). */
    private val talkEndInsetPx = androidx.compose.runtime.mutableIntStateOf(0)

    private fun refreshTalkInset() {
        val p = overlayParams ?: return
        val d = resources.displayMetrics.density
        val controls = controlsView?.width?.takeIf { it > 0 } ?: (72 * d).toInt()
        val edge = resources.displayMetrics.widthPixels - controls - (8 * d).toInt()
        talkEndInsetPx.intValue = (p.x + overlaySize - edge).coerceIn(0, overlaySize / 2)
    }

    private fun talkText(line: com.pyincc.pet.voice.TalkLines.Line?): String = when (line?.speaker) {
        null -> ""
        com.pyincc.pet.voice.TalkLines.Speaker.USER -> "Bạn nói: ${line.text}"
        com.pyincc.pet.voice.TalkLines.Speaker.PET -> "${petName()}: ${line.text}"
    }

    private fun pushTalk(speaker: com.pyincc.pet.voice.TalkLines.Speaker, text: String) {
        talkLog = com.pyincc.pet.voice.TalkLines.push(talkLog, speaker, text)
        historyState.value = talkText(com.pyincc.pet.voice.TalkLines.history(talkLog))
    }

    /** Câu Pet đang nói; chữ hiện dần theo giọng đọc (chủ dự án 14/12/2026: "nói đến đâu hiện đến đó"). */
    private var lastSpokenLine: String? = null
    private var spokenRangeEnd = -1
    private var spokenRequestedAtMs = 0L
    private var spokenStartedAtMs = 0L
    private var spokenStarted = false
    private var spokenTicker: Runnable? = null

    /**
     * Câu Pet hiện tới chữ đang đọc; câu người dùng vừa nói nằm ở dòng lịch sử ngay trên.
     * 31/12/2026: chưa phát giọng thì chưa hiện chữ; nói xong thì chữ tự xóa ([com.pyincc.pet.voice.OutsideSpeechBubble]).
     */
    private fun startSpokenLine(line: String) {
        lastSpokenLine = line
        spokenRangeEnd = -1
        spokenStarted = false
        spokenRequestedAtMs = android.os.SystemClock.elapsedRealtime()
        spokenStartedAtMs = spokenRequestedAtMs
        showSpokenLine(done = false)
        spokenTicker?.let { mainHandler.removeCallbacks(it) }
        spokenTicker = object : Runnable {
            override fun run() {
                if (PetSpeechRuntime.store.state.value == com.pyincc.pet.petlife.MouthSpeechState.SILENT) return
                showSpokenLine(done = false)
                mainHandler.postDelayed(this, 100L)
            }
        }.also { mainHandler.postDelayed(it, 100L) }
    }

    /** Câu đang nói bị ngắt (chạm, bấm Mic, tắt tiếng): xóa chữ ngay, không hiện lại trọn câu chưa nói hết. */
    private fun cutSpokenLine() {
        if (lastSpokenLine == null) return
        lastSpokenLine = null
        spokenTicker?.let { mainHandler.removeCallbacks(it) }
        if (!listeningState.value) bubbleState.value = ""
    }

    private fun showSpokenLine(done: Boolean) {
        val line = lastSpokenLine ?: return
        val now = android.os.SystemClock.elapsedRealtime()
        val show = com.pyincc.pet.voice.OutsideSpeechBubble.show(line, started = spokenStarted, done = done,
            rangeEnd = spokenRangeEnd, sinceRequestMs = now - spokenRequestedAtMs, sinceStartMs = now - spokenStartedAtMs)
        // Giọng chưa bắt đầu: giữ nguyên dòng đang hiện (vd. câu người dùng vừa nói), chưa hiện câu Pet.
        if (!done && show.text.isBlank()) return
        val petLine = "${petName()}: ${show.text}"
        // Câu đã nói xong: lần báo xong thứ hai (lỗi + xong) không hiện lại câu cũ.
        if (done) lastSpokenLine = null
        showBubble(petLine, show.holdMs)
    }

    /**
     * Hàng chờ chạm (chủ dự án 14/12/2026): Pet làm xong động tác và câu nói hiện tại rồi mới làm chạm kế tiếp.
     * Chỉ giữ một chạm chờ; chạm thêm trong lúc chờ là chạm dồn, bỏ qua.
     */
    private var outsideActionEndsAtMs = 0L

    // Đang nghe Mic cũng là bận: chạm lúc đó chờ, để Pet không nói chen vào lúc Mic đang thu (17/12/2026).
    private fun outsideBusy(): Boolean = System.currentTimeMillis() < outsideActionEndsAtMs ||
        listeningState.value || outsideSpeaking()

    /**
     * 20/12/2026 (chủ dự án: ngoài Home "nó chỉ action group … còn lại" đứng yên): trạng thái nói dùng chung cả app,
     * nên một câu chưa báo xong (của Home hoặc của máy đọc) từng giữ Pet đứng yên mãi. Chỉ coi là đang nói trong
     * [OuthomeSession.SPEECH_BUSY_CAP_MS] kể từ câu Pet ngoài Home bắt đầu nói; quá thì thôi nói để Pet hoạt động lại.
     */
    private var outsideSpeechStartedMs = 0L

    private fun outsideSpeaking(): Boolean {
        if (PetSpeechRuntime.store.state.value == com.pyincc.pet.petlife.MouthSpeechState.SILENT) return false
        if (System.currentTimeMillis() - outsideSpeechStartedMs < OuthomeSession.SPEECH_BUSY_CAP_MS) return true
        PetSpeechRuntime.store.stopSpeaking()
        return false
    }

    private fun beginOutsideSpeech() {
        outsideSpeechStartedMs = System.currentTimeMillis()
        PetSpeechRuntime.store.startSpeaking()
    }

    /**
     * Chủ dự án 21/12/2026 (thay hàng chờ 14/12): "người dùng đụng vào mèo, thì hành động ưu tiên là phản ứng lại, chứ không
     * sếp trong hàng đợi". Chạm dừng bước đi và câu đang nói rồi phản ứng ngay. Mic đang nghe thì vẫn phản ứng bằng động tác,
     * câu đáp hiện chữ để không chen vào lượt nghe. Chạm dồn dưới [TOUCH_SPAM_GAP_MS] thì bỏ qua.
     */
    private var lastTouchAtMs = 0L
    private val doubleTap = OuthomeDoubleTap()

    private fun reactToTouchNow(touch: () -> Unit) {
        if (goingHome) return
        val now = System.currentTimeMillis()
        if (now - lastTouchAtMs < com.pyincc.pet.petlife.HomePetBehaviorController.TOUCH_SPAM_GAP_MS) return
        lastTouchAtMs = now
        stopWalkHere()
        if (!listeningState.value && PetSpeechRuntime.store.state.value != com.pyincc.pet.petlife.MouthSpeechState.SILENT) {
            cutSpokenLine(); voice?.interruptSpeech(); PetSpeechRuntime.store.stopSpeaking()
        }
        outsideActionEndsAtMs = 0L
        touch()
    }

    /** Dừng bước đi đang dở ngay tại chỗ (để chạm được phản ứng ngay) và ghi lại chỗ đứng thật. */
    private fun stopWalkHere() {
        val animator = walkAnimator ?: return
        if (!animator.isRunning) return
        animator.cancel()
        overlayParams?.let { p -> currentSpot = currentSpot?.copy(x = p.x, y = p.y) ?: currentSpot }
    }
    private val listeningState = androidx.compose.runtime.mutableStateOf(false)
    /** Nút loa trên Mic: bật/tắt Pet nói thành tiếng, lưu chung với công tắc Voice trong Settings. */
    private val voiceOnState by lazy {
        androidx.compose.runtime.mutableStateOf(runCatching { prefs?.loadVoiceSetting() }.getOrNull() != false)
    }

    private fun toggleVoiceOutside() {
        val next = !voiceOnState.value
        voiceOnState.value = next
        runCatching { prefs?.saveVoiceSetting(next) }
        if (!next) {
            cutSpokenLine()
            voice?.interruptSpeech()
            PetSpeechRuntime.store.stopSpeaking()
        }
        showBubble(if (next) "Pet nói thành tiếng" else "Pet im lặng", 2_000L)
    }
    private var bubbleClear: Runnable? = null
    private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private val uiLanguage by lazy {
        runCatching { prefs?.loadUiLanguage() }.getOrNull() ?: com.pyincc.pet.localization.UiLanguage.VIETNAMESE
    }
    private val uiPack by lazy { com.pyincc.pet.localization.UiLanguagePack.load(this, uiLanguage) }
    /** Bước 6b: chữ trên khung Pet ngoài Home theo ngôn ngữ app. */
    private val frameLabels by lazy {
        com.pyincc.pet.render3d.PetFrameLabels(
            loading = uiPack.text("Đang tải Pet local…"),
            retry = uiPack.text("Thử lại"),
            noWebView = uiPack.text("Không khởi tạo được Android System WebView."),
            tooSlow = uiPack.text("Pet 3D tải quá lâu. Nhấn Thử lại để tải lại Pet local."),
        )
    }
    private val dialogue by lazy {
        val language = uiLanguage
        val pack = uiPack
        com.pyincc.pet.voice.PetLocalDialogue(
            petName = { petName() },
            language = { language },
            translate = { key -> pack.text(key) },
        )
    }

    private fun showBubble(text: String, holdMs: Long = 5_000L) {
        bubbleClear?.let { mainHandler.removeCallbacks(it) }
        bubbleState.value = text
        bubbleClear = Runnable { if (!listeningState.value) bubbleState.value = "" }.also { mainHandler.postDelayed(it, holdMs) }
    }

    /**
     * Nghe một câu ở ngoài Home rồi Pet trả lời bằng câu nói + động tác (14/12/2026: "Pet out … mic cũng
     * không thu được"). Chỉ chạy khi người dùng bấm nút Mic cạnh Pet; không nghe nền.
     */
    private fun listenOnce(onReplyAnimation: (com.pyincc.pet.petlife.PetAnimation) -> Unit) {
        val runtime = voice ?: return
        // 17/12/2026 (chủ dự án: "Out home không tắt mic được"): bấm Mic lúc Mic đang nghe là tắt Mic.
        if (listeningState.value) {
            micHeld = false
            runtime.stopListening()
            listeningState.value = false
            onReplyAnimation(com.pyincc.pet.petlife.PetAnimation.STANDING)
            showBubble("Đã tắt Mic", 2_000L)
            return
        }
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            showBubble("Cần quyền Microphone: mở app, vào Settings để cấp quyền")
            return
        }
        if (runCatching { prefs?.loadMicSetting() }.getOrNull() == false) {
            showBubble("Mic đang tắt trong Settings")
            return
        }
        session.onUserInteraction(System.currentTimeMillis())
        // 17/12/2026: bấm Mic thì Pet thôi nói câu đang dở (Mic không thu lại giọng Pet) và quay sang nghe, kể cả lúc đang ngủ.
        if (PetSpeechRuntime.store.state.value != com.pyincc.pet.petlife.MouthSpeechState.SILENT) {
            cutSpokenLine()
            runtime.interruptSpeech()
            PetSpeechRuntime.store.stopSpeaking()
        }
        onReplyAnimation(com.pyincc.pet.petlife.PetAnimation.LISTENING)
        runtime.onListeningChanged = { listening ->
            listeningState.value = listening
            if (listening) showBubble("Pet đang nghe…", 20_000L)
            // Chạm nhanh rồi buông trước khi Mic bật: không để Mic nghe mãi.
            if (listening && !micHeld) mainHandler.post { if (!micHeld) runtime.releaseToFinish() }
            if (!listening && bubbleState.value == "Pet đang nghe…") bubbleState.value = ""
        }
        runtime.onTranscript = { heard ->
            pushTalk(com.pyincc.pet.voice.TalkLines.Speaker.USER, heard)
            showBubble(talkText(com.pyincc.pet.voice.TalkLines.current(talkLog)), 20_000L)
        }
        // Không nghe được gì thì Pet thôi tư thế nghe.
        runtime.onNoSpeech = {
            onReplyAnimation(com.pyincc.pet.petlife.PetAnimation.STANDING)
            showBubble("Pet chưa nghe thấy, bấm Mic để nói lại")
        }
        runtime.onError = { message ->
            onReplyAnimation(com.pyincc.pet.petlife.PetAnimation.STANDING)
            showBubble(message)
        }
        runtime.onRecognizedText = { heard -> answer(heard, onReplyAnimation); true }
        runtime.startListening()
    }

    /** Pet trả lời một câu người dùng nói hoặc gõ ngoài Home: động tác + câu đáp (đọc thành tiếng khi Voice bật). */
    private fun answer(heard: String, onReplyAnimation: (com.pyincc.pet.petlife.PetAnimation) -> Unit) {
        val reply = dialogue.reply(heard) ?: dialogue.fallback(heard)
        // Dòng lịch sử là câu người dùng, dòng đang nói là câu Pet; Voice bật thì câu Pet hiện dần theo giọng đọc.
        onReplyAnimation(dialogue.gesture(heard) ?: com.pyincc.pet.petlife.PetAnimation.HAPPY)
        pushTalk(com.pyincc.pet.voice.TalkLines.Speaker.USER, heard)
        pushTalk(com.pyincc.pet.voice.TalkLines.Speaker.PET, reply)
        val runtime = voice
        if (voiceOnState.value && runtime != null) {
            beginOutsideSpeech()
            startSpokenLine(reply)
            runtime.speak(reply)
        } else {
            showBubble("${petName()}: $reply", 8_000L)
        }
    }

    private fun replyAnimation(reaction: com.pyincc.pet.petlife.PetAnimation) {
        micReaction?.invoke(reaction)
        outsideActionEndsAtMs = System.currentTimeMillis() + OuthomeSession.stepMs(reaction)
    }

    /**
     * Nút bàn phím ngoài Home (17/12/2026): mở ô chat ở mép dưới màn hình. Cửa sổ này nhận bàn phím; cửa sổ Pet
     * và cửa sổ nút vẫn không giữ bàn phím, nên app bên dưới vẫn dùng được khi ô chat đóng.
     */
    private fun toggleOutsideChat() {
        if (chatView != null) { closeOutsideChat(); return }
        val wm = windowManager ?: return
        if (listeningState.value) { micHeld = false; voice?.stopListening(); listeningState.value = false }
        session.onUserInteraction(System.currentTimeMillis())
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PetPresenceService)
            setViewTreeSavedStateRegistryOwner(this@PetPresenceService)
            setViewTreeViewModelStoreOwner(this@PetPresenceService)
            setBackgroundColor(Color.TRANSPARENT)
            setContent {
                OutsideChatBox(
                    onSend = { text ->
                        session.onUserInteraction(System.currentTimeMillis())
                        if (PetSpeechRuntime.store.state.value != com.pyincc.pet.petlife.MouthSpeechState.SILENT) {
                            cutSpokenLine(); voice?.interruptSpeech(); PetSpeechRuntime.store.stopSpeaking()
                        }
                        answer(text) { reaction -> replyAnimation(reaction) }
                        closeOutsideChat()
                    },
                    onClose = { closeOutsideChat() },
                )
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching { wm.addView(view, params); chatView = view; chatOpenState.value = true }
            .onFailure { showBubble("Không mở được ô chat ngoài Home") }
    }

    private fun closeOutsideChat() {
        chatView?.let { view -> runCatching { windowManager?.removeView(view) } }
        chatView = null
        chatOpenState.value = false
    }

    /** Pet nói thành tiếng (Voice bật) và câu hiện dần bằng chữ; Voice tắt thì chỉ hiện chữ (chủ dự án 14/12/2026). */
    private fun say(line: String?) {
        if (line.isNullOrBlank() || goingHome) return
        pushTalk(com.pyincc.pet.voice.TalkLines.Speaker.PET, line)
        if (!voiceOnState.value || listeningState.value) { showBubble("${petName()}: $line", 4_000L); return }
        val runtime = voice ?: run { showBubble("${petName()}: $line", 4_000L); return }
        beginOutsideSpeech()
        startSpokenLine(line)
        runtime.speak(line)
    }

    /** Tắt màn hình = Pet tắt ngay, về Home. */
    private val screenOffReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && session.onScreenOff() == OuthomeSession.Decision.OFF_NOW) goHomeAndStop()
        }
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = serviceViewModelStore

    override fun onCreate() {
        super.onCreate()
        com.pyincc.pet.diagnostics.CrashReport.install(this)
        com.pyincc.pet.diagnostics.CrashReport.mark("outhome_create")
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        createNotificationChannel()
        startOverlayForeground()
        session.start(System.currentTimeMillis())
        // Home đã khuất khi Pet ra ngoài: câu Home đang nói dở không được giữ Pet ngoài Home đứng yên.
        PetSpeechRuntime.store.stopSpeaking()
        runCatching { registerReceiver(screenOffReceiver, android.content.IntentFilter(Intent.ACTION_SCREEN_OFF)) }
        addOverlay()
        startVoice()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    /**
     * Android 14+: dịch vụ chỉ được dùng Mic khi khai báo loại "microphone" lúc bắt đầu, và chỉ khai
     * báo được khi đã có quyền Mic. Chưa có quyền thì chạy như cũ (chỉ hiển thị Pet).
     */
    private fun startOverlayForeground() {
        if (Build.VERSION.SDK_INT >= 34) {
            val micGranted = androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
            val special = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            val withMic = special or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            if (micGranted && runCatching { startForeground(NOTIFICATION_ID, notification(), withMic) }.isSuccess) return
            startForeground(NOTIFICATION_ID, notification(), special)
        } else {
            startForeground(NOTIFICATION_ID, notification())
        }
    }

    override fun onDestroy() {
        spokenTicker?.let { mainHandler.removeCallbacks(it) }
        com.pyincc.pet.diagnostics.CrashReport.mark("outhome_stopped")
        runCatching { unregisterReceiver(screenOffReceiver) }
        voice?.release()
        voice = null
        PetSpeechRuntime.store.stopSpeaking()
        overlay?.let { view -> runCatching { windowManager?.removeView(view) } }
        overlay = null
        controlsView?.let { view -> runCatching { windowManager?.removeView(view) } }
        controlsView = null
        closeOutsideChat()
        micReaction = null
        if (PetPresenceRuntime.serviceState.value.status != PetPresenceServiceStatus.FAILED) {
            PetPresenceRuntime.stopped()
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceViewModelStore.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (overlay != null) {
            PetPresenceRuntime.visible()
        }
        // Pet không chạy nền: hệ thống dừng dịch vụ thì không tự bật lại.
        return START_NOT_STICKY
    }

    /** Nhóm động tác khi vừa ra ngoài: ngẫu nhiên 1 trong 3 nhóm, khác nhóm lần trước. */
    private fun pickEntrance(): List<com.pyincc.pet.petlife.PetAnimation> {
        val prefs = runCatching { com.pyincc.pet.persistence.PetLocalPreferences(this) }.getOrNull()
        val group = session.entranceGroup(prefs?.let { runCatching { it.loadOuthomeEntranceGroup() }.getOrNull() })
        prefs?.let { runCatching { it.saveOuthomeEntranceGroup(group) } }
        return OuthomeSession.ENTRANCE_GROUPS[group]
    }

    /** Về Home: lưu trạng thái để app mở lại thấy Pet ở Home, rồi tắt dịch vụ. */
    private fun goHomeAndStop() {
        if (goingHome) return
        goingHome = true
        runCatching {
            val prefs = com.pyincc.pet.persistence.PetLocalPreferences(this)
            prefs.savePetPresence(PetPresence.HOME)
            prefs.savePendingOutsideRequest(false)
        }
        PetPresenceRuntime.stopped()
        stopSelf()
    }

    private fun safeArea(): IntArray {
        val m = resources.displayMetrics
        val d = m.density
        return intArrayOf(m.widthPixels, m.heightPixels, (48 * d).toInt(), (96 * d).toInt(), (12 * d).toInt())
    }

    /**
     * Đi vài bước: Pet bước (clip Walk) trong lúc cửa sổ dịch sang chỗ gần đó.
     * Chủ dự án 08/12: chỉ chạy khi người dùng bật Pet ngoài Home và màn hình đang mở; tắt màn hình
     * hoặc hết giờ (5 phút thức + 5 phút ngủ không chạm) thì dừng hẳn. Không chạy nền, nên không thuộc "roaming" của hiến chương §4/§20.
     */
    /** Kéo Pet: dời cửa sổ theo ngón tay, giữ trong màn hình. */
    private fun dragBy(dx: Int, dy: Int) {
        val params = overlayParams ?: return
        if (!dragging) {
            dragging = true
            walkAnimator?.cancel()
        }
        val a = safeArea()
        val next = OuthomePlacement.clamp(OuthomePlacement.Spot(params.x + dx, params.y + dy), a[0], a[1], overlaySize, a[2], a[3], a[4], overlayHeight)
        params.x = next.x
        params.y = next.y
        overlay?.let { v -> runCatching { windowManager?.updateViewLayout(v, params) } }; refreshTalkInset()
    }

    /** Thả Pet: dạt về mép trên hoặc dưới gần hơn, rồi nhớ chỗ đó cho lần ra ngoài sau. */
    private fun finishDrag(moved: Boolean) {
        dragging = false
        if (!moved) return
        val params = overlayParams ?: return
        val a = safeArea()
        val spot = OuthomePlacement.snapToEdge(OuthomePlacement.Spot(params.x, params.y), a[0], a[1], overlaySize, a[2], a[3], a[4], overlayHeight)
        params.x = spot.x
        params.y = spot.y
        overlay?.let { v -> runCatching { windowManager?.updateViewLayout(v, params) } }; refreshTalkInset()
        currentSpot = spot
        session.onUserInteraction(System.currentTimeMillis())
        runCatching { com.pyincc.pet.persistence.PetLocalPreferences(this).saveOuthomeSpot(spot.x, spot.y) }
    }

    private fun walkFewSteps() {
        if (dragging) return
        val params = overlayParams ?: return
        val from = currentSpot ?: return
        val (w, h, top, bottom, margin) = safeArea().let { listOf(it[0], it[1], it[2], it[3], it[4]) }
        val to = OuthomePlacement.stepFrom(from, w, h, overlaySize, top, bottom, margin, maxStep = overlaySize,
            petHeight = overlayHeight, minStep = overlaySize / 3)
        android.util.Log.d("PyinccOuthome", "walk from=${from.x} to=${to.x}")
        walkAnimator?.cancel()
        walkAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            // Đi đều tay: bước dài thì đi lâu hơn (khoảng 1,4 giây cho nửa bề ngang Pet).
            duration = (700L + 1_400L * kotlin.math.abs(to.x - from.x) / overlaySize.coerceAtLeast(1)).coerceIn(900L, 2_600L)
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: android.animation.Animator) { walkingState.value = true }
                override fun onAnimationEnd(animation: android.animation.Animator) { walkingState.value = false }
                override fun onAnimationCancel(animation: android.animation.Animator) { walkingState.value = false }
            })
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                params.x = (from.x + (to.x - from.x) * f).toInt()
                params.y = (from.y + (to.y - from.y) * f).toInt()
                overlay?.let { v -> runCatching { windowManager?.updateViewLayout(v, params) } }; refreshTalkInset()
            }
            start()
        }
        currentSpot = to
    }

    private fun addOverlay() {
        if (!canDrawOverlays(this)) {
            PetPresenceRuntime.failed("Cần quyền hiển thị trên ứng dụng khác")
            stopSelf()
            return
        }
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PetPresenceService)
            setViewTreeSavedStateRegistryOwner(this@PetPresenceService)
            setViewTreeViewModelStoreOwner(this@PetPresenceService)
            setBackgroundColor(Color.TRANSPARENT)
            setContent {
                val mouthSpeechState by PetSpeechRuntime.store.state.collectAsState()
                val entrance = remember { pickEntrance() }
                var animationState by remember {
                    mutableStateOf(OverlayAnimationState(com.pyincc.pet.petlife.PetAnimation.STANDING))
                }
                var presented by remember { mutableStateOf(false) }
                androidx.compose.runtime.DisposableEffect(Unit) {
                    this@PetPresenceService.micReaction = { reaction -> animationState = animationState.next(reaction) }
                    onDispose { this@PetPresenceService.micReaction = null }
                }
                val tapScope = androidx.compose.runtime.rememberCoroutineScope()
                // 31/12/2026: chạm 2 lần liền thì Pet làm một động tác ngẫu nhiên. Câu nói của chạm đầu vẫn nói tiếp
                // song song với động tác (14/12/2026: "speak action pet lên song song").
                val onDoubleTap: () -> Unit = {
                    if (!goingHome) {
                        session.onUserInteraction(System.currentTimeMillis())
                        stopWalkHere()
                        val action = doubleTap.pick()
                        animationState = animationState.next(action)
                        val version = animationState.version
                        val step = OuthomeSession.stepMs(action)
                        outsideActionEndsAtMs = System.currentTimeMillis() + step
                        if (!com.pyincc.pet.render3d.PetAnimationPresentationPolicy.forAnimation(action).loop) {
                            tapScope.launch {
                                delay(step)
                                if (animationState.version == version) {
                                    animationState = animationState.next(com.pyincc.pet.petlife.PetAnimation.STANDING)
                                }
                            }
                        }
                    }
                }
                val onSingleTap: () -> Unit = { reactToTouchNow {
                    val woke = session.onUserInteraction(System.currentTimeMillis())
                    // Động tác và câu nói cùng lúc (14/12/2026: "speak action pet lên song song").
                    say(touchVoice.lineFor(
                        if (woke || animationState.animation == com.pyincc.pet.petlife.PetAnimation.SLEEP) com.pyincc.pet.petlife.PetAction.WAKE
                        else com.pyincc.pet.petlife.PetAction.PET,
                        petName(), System.currentTimeMillis()))
                    // Pet đang ngủ (vì không ai chạm, hay giờ ngủ): chạm là thức dậy (clip Wake).
                    animationState = if (woke || animationState.animation == com.pyincc.pet.petlife.PetAnimation.SLEEP) {
                        animationState.next(com.pyincc.pet.petlife.PetAnimation.STANDING)
                    } else {
                        animationState.next(com.pyincc.pet.petlife.PetAnimation.HAPPY)
                    }
                    outsideActionEndsAtMs = System.currentTimeMillis() + OuthomeSession.stepMs(animationState.animation)
                } }
                val onTap: () -> Unit = {
                    if (doubleTap.onTap(System.currentTimeMillis())) onDoubleTap() else onSingleTap()
                }
                val onLongPress: () -> Unit = {
                    val woke = session.onUserInteraction(System.currentTimeMillis())
                    // Chạm giữ: kéo tiếp thì dời Pet; thả tay tại chỗ thì Pet chào như trước.
                    this@PetPresenceService.overlay?.onDragEnd = { moved ->
                        finishDrag(moved)
                        if (!moved) reactToTouchNow {
                            say(touchVoice.lineFor(com.pyincc.pet.petlife.PetAction.TICKLE, petName(), System.currentTimeMillis()))
                            animationState = if (woke || animationState.animation == com.pyincc.pet.petlife.PetAnimation.SLEEP) {
                                animationState.next(com.pyincc.pet.petlife.PetAnimation.STANDING)
                            } else {
                                animationState.next(com.pyincc.pet.petlife.PetAnimation.PLAYFUL)
                            }
                            outsideActionEndsAtMs = System.currentTimeMillis() + OuthomeSession.stepMs(animationState.animation)
                        }
                    }
                    this@PetPresenceService.overlay?.arm()
                }
                LaunchedEffect(Unit) {
                    // Chờ Pet 3D hiện xong để không lỡ động tác đầu.
                    kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                        androidx.compose.runtime.snapshotFlow { presented }.first { it }
                    }
                    // Vừa được ra ngoài: chạy trọn nhóm 3 động tác; người dùng chạm thì dừng chuỗi.
                    val touches = session.interactions
                    say(OuthomeLines.entrance(petName()))
                    for (action in entrance) {
                        if (session.interactions != touches) break
                        animationState = animationState.next(action)
                        delay(OuthomeSession.stepMs(action))
                    }
                    if (session.interactions == touches) {
                        animationState = animationState.next(com.pyincc.pet.petlife.PetAnimation.STANDING)
                    }
                    var lastMove: OuthomeMove? = null
                    while (isActive) {
                        // 31/12/2026: nhịp tự nhiên, vừa ngồi/nằm thì nghỉ lâu, vừa làm động tác thì nghỉ ngắn.
                        // Đang ngủ thì xem lại mỗi 8 giây, để mốc 5 phút ngủ rồi về Home không bị trễ.
                        delay(if (session.asleep) 8_000L else session.pauseAfter(lastMove))
                        when (session.tick(System.currentTimeMillis(), PetIdleAnimationPolicy.isSleepWindow(LocalTime.now()))) {
                            OuthomeSession.Decision.FALL_ASLEEP -> {
                                // 10 phút không tương tác (giờ ngủ: 5 phút): Pet ngủ.
                                animationState = animationState.next(com.pyincc.pet.petlife.PetAnimation.SLEEP)
                            }
                            OuthomeSession.Decision.GO_HOME -> {
                                // Ngủ thêm 5 phút vẫn không ai chạm: về Home và tắt.
                                goHomeAndStop()
                                break
                            }
                            else -> {
                                if (session.asleep) continue
                                // 17/12/2026: đang nghe Mic, đang nói hay đang làm động tác thì không đổi tư thế, không đi.
                                if (outsideBusy()) continue
                                // 20/12/2026: sau nhóm lúc ra ngoài, mỗi lượt ngẫu nhiên: đi lang thang vài bước hoặc một động tác.
                                val move = session.nextMove()
                                lastMove = move
                                android.util.Log.d("PyinccOuthome", "move=${if (move is OuthomeMove.Pose) move.animation else "WALK"}")
                                when (move) {
                                    is OuthomeMove.Walk -> {
                                        val standing = com.pyincc.pet.petlife.PetAnimation.STANDING
                                        if (animationState.animation != standing) {
                                            animationState = animationState.next(standing)
                                            delay(OuthomeSession.stepMs(standing))      // đứng dậy xong rồi mới bước
                                        }
                                        if (!outsideBusy()) walkFewSteps()
                                    }
                                    is OuthomeMove.Pose -> {
                                        animationState = animationState.next(move.animation)
                                        // 31/12/2026: động tác chạy một lần (nhảy, ballet, vươn vai…) xong thì đứng lại,
                                        // không đứng đơ ở khung cuối tới lượt sau. Chạm vẫn ngắt ngay (quy tắc 22/12).
                                        if (!com.pyincc.pet.render3d.PetAnimationPresentationPolicy.forAnimation(move.animation).loop) {
                                            val version = animationState.version
                                            val step = OuthomeSession.stepMs(move.animation)
                                            outsideActionEndsAtMs = System.currentTimeMillis() + step
                                            delay(step)
                                            if (animationState.version == version) {
                                                animationState = animationState.next(com.pyincc.pet.petlife.PetAnimation.STANDING)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val homePet = remember { prefs?.loadHomePet() ?: com.pyincc.pet.render3d.PetModels.DEFAULT }
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                WebViewPet(
                    animation = animationState.animation,
                    interactionVersion = animationState.version,
                    surface = "outside",
                    mouthSpeechState = mouthSpeechState,
                    modifier = Modifier.fillMaxSize(),
                    onPetTapped = onTap,
                    onPetLongPressed = onLongPress,
                    roam = false,
                    // 14/12/2026: Pet 3D ngoài Home cũng kéo xoay 360° như trong Home.
                    allowInspection = true,
                    minimumVisibleState = Lifecycle.State.STARTED,
                    walking = walkingState.value,
                    onPresented = { presented = true },
                    // Ngoài Home dùng đúng Pet và skin đang chọn ở Home.
                    petId = homePet.petId,
                    skin = homePet.skin,
                    labels = frameLabels,
                )
                // Lúc chờ giọng Pet bắt đầu, dòng đang hiện là câu người dùng, trùng dòng lịch sử: chỉ hiện một lần.
                OutsideTalkLayer(history = if (bubbleState.value.isBlank() || bubbleState.value == historyState.value) "" else historyState.value,
                    bubble = bubbleState.value,
                    endInset = with(androidx.compose.ui.platform.LocalDensity.current) { talkEndInsetPx.intValue.toDp() })
                }
            }
        }
        val displayMetrics = resources.displayMetrics
        val size = PetOverlaySizing.sizePx(
            shortEdgePx = minOf(displayMetrics.widthPixels, displayMetrics.heightPixels),
            density = displayMetrics.density,
        )
        val height = PetOverlaySizing.heightPx(size)
        val params = WindowManager.LayoutParams(
            size,
            height,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            // 14/12/2026: đứng ở chỗ người dùng kéo tới lần trước, chưa có thì góc dưới bên phải.
            gravity = Gravity.TOP or Gravity.START
            val a = safeArea()
            val saved = runCatching { com.pyincc.pet.persistence.PetLocalPreferences(this@PetPresenceService).loadOuthomeSpot() }
                .getOrNull()?.let { OuthomePlacement.Spot(it.first, it.second) }
            val spot = OuthomePlacement.startSpot(saved, a[0], a[1], size, a[2], a[3], a[4], height)
            x = spot.x
            y = spot.y
            currentSpot = spot
        }
        overlaySize = size
        overlayHeight = height
        overlayParams = params
        windowManager = getSystemService(WindowManager::class.java)
        runCatching {
            com.pyincc.pet.diagnostics.CrashReport.mark("outhome_add_window")
            val host = OverlayDragHost(this).apply {
                // uat-25 crash 14/12/2026 (SM-A115F): khung kéo là gốc cửa sổ, Compose tìm lifecycle từ gốc này.
                // Thiếu thì app đóng ngay khi Pet ra ngoài Home ("ViewTreeLifecycleOwner not found").
                setViewTreeLifecycleOwner(this@PetPresenceService)
                setViewTreeSavedStateRegistryOwner(this@PetPresenceService)
                setViewTreeViewModelStoreOwner(this@PetPresenceService)
                addView(view, android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
                onDragBy = { dx, dy -> dragBy(dx, dy) }
            }
            windowManager?.addView(host, params)
                ?: error("WindowManager unavailable")
            overlay = host
            addControls()
            PetPresenceRuntime.visible()
        }.onFailure {
            PetPresenceRuntime.failed("Không thể hiển thị Pet ngoài Home")
            stopSelf()
        }
    }

    /**
     * 16/12/2026 (chủ dự án: "khi out home cố định bên góc phải không để sát pet"): nút loa và Mic bấm giữ
     * nằm ở cửa sổ nhỏ riêng, giữa mép phải màn hình. Pet kéo đi đâu (và dạt về mép trên/dưới) thì nút vẫn đứng yên.
     */
    private fun addControls() {
        val wm = windowManager ?: return
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PetPresenceService)
            setViewTreeSavedStateRegistryOwner(this@PetPresenceService)
            setViewTreeViewModelStoreOwner(this@PetPresenceService)
            setBackgroundColor(Color.TRANSPARENT)
            setContent {
                com.pyincc.pet.PetTalkControls(
                    // 17/12/2026 (chủ dự án: "Out home không tắt mic được, bàn phím không hiển thị"): như Home,
                    // nút bàn phím tắt Mic và mở ô chat chữ; đang chat thì chạm bàn phím để quay lại nói bằng Mic.
                    micOn = !chatOpenState.value, listening = listeningState.value, voiceOn = voiceOnState.value,
                    onVoiceToggle = { toggleVoiceOutside() },
                    // Bấm giữ Mic để nói, buông tay thì Pet trả lời (giống Home).
                    // Động tác trả lời Mic cũng vào hàng chờ: chạm lúc Pet đang làm thì chờ xong (17/12/2026).
                    onMicPress = { micHeld = true; closeOutsideChat(); listenOnce { reaction -> replyAnimation(reaction) } },
                    onMicRelease = { micHeld = false; voice?.releaseToFinish() },
                    // 17/12/2026 (chủ dự án): ngoài Home cũng có nút bàn phím để chat bằng chữ.
                    onChatMode = { toggleOutsideChat() }, onVoiceMode = { closeOutsideChat() }, showChatSwitch = true,
                    modifier = Modifier.padding(4.dp).testTag("outside_talk_controls"),
                )
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = (8 * resources.displayMetrics.density).toInt()
            y = 0
        }
        runCatching { wm.addView(view, params); controlsView = view }
        // Đo bề ngang cột nút sau khi vẽ xong rồi tính lại chỗ chừa cho chữ thoại.
        view.post { refreshTalkInset() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pet ngoài Home", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(com.pyincc.pet.R.drawable.ic_stat_pet)
            .setContentTitle("Pet đang ở ngoài Home")
            .setContentText("5 phút không chạm Pet ngủ, ngủ 5 phút thì về Home; tắt màn hình là tắt")
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "pet_presence"
        private const val NOTIFICATION_ID = 4108

        fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

        fun start(context: Context): PetPresenceLaunch {
            if (!canDrawOverlays(context)) return PetPresenceLaunch.PERMISSION_REQUIRED
            PetPresenceRuntime.starting()
            val intent = Intent(context, PetPresenceService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
                else context.startService(intent)
            }.onFailure {
                PetPresenceRuntime.failed("Không thể khởi động Pet ngoài Home")
                return PetPresenceLaunch.PERMISSION_REQUIRED
            }
            return PetPresenceLaunch.START_REQUESTED
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PetPresenceService::class.java))
        }
    }
}
