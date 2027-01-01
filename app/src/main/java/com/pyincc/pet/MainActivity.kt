package com.pyincc.pet

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VoiceOverOff
import com.pyincc.pet.render3d.RoomBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pyincc.pet.ai.PetCoreAiOrchestrator
import com.pyincc.pet.core.PetId
import com.pyincc.pet.core.PetMode
import com.pyincc.pet.petlife.PetAction
import com.pyincc.pet.petlife.PetDailyState
import com.pyincc.pet.petlife.PetInteractionService
import com.pyincc.pet.petlife.PetLifeController
import com.pyincc.pet.petlife.PetAnimation
import com.pyincc.pet.petlife.MouthSpeechState
import com.pyincc.pet.petlife.PetSpeechRuntime
import com.pyincc.pet.petlife.HomePetBehaviorController
import com.pyincc.pet.petlife.HomePetBehaviorState
import com.pyincc.pet.petlife.HomePetNow
import com.pyincc.pet.petlife.HomePetPhase
import com.pyincc.pet.petlife.HomePetRuntimeGate
import com.pyincc.pet.render3d.WebViewPet
import com.pyincc.pet.render3d.PetAnimationPresentationPolicy
import com.pyincc.pet.voice.VoiceRuntime
import com.pyincc.pet.voice.PetLocalDialogue
import com.pyincc.pet.localization.UiLanguage
import com.pyincc.pet.localization.UiLanguagePack
import com.pyincc.pet.localization.LocalUiLanguagePack
import com.pyincc.pet.localization.uiText
import com.pyincc.pet.presence.PetPresence
import com.pyincc.pet.presence.PetPresenceLaunch
import com.pyincc.pet.presence.PetPresenceRenderPolicy
import com.pyincc.pet.presence.PetPresenceRuntime
import com.pyincc.pet.presence.PetPresenceServiceStatus
import com.pyincc.pet.presence.PetPresenceService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.max

private val PetCream = Color(0xFFF7F3FC)
private val PetInk = Color(0xFF203D36)
private val PetMuted = Color(0xFF6A748B)
private val PetSoft = Color(0xFFE8DFF0)
private val PetLavender = Color(0xFFDFCEEF)
private val PetLavenderStrong = Color(0xFF5E60CE)
private val PetGreen = Color(0xFF4EA8DE)
private val RoomWood = Color(0xFFA86D45)
private val RoomDark = Color(0xFF463A33)
private val RoomGreen = Color(0xFF78966F)

internal enum class AppPage { HOME, STORE, SETTINGS }
private enum class AppIcon { HOME, STORE, VOICE, SETTINGS, TOUCH, PLAY, FEED, REST, WAKE, LAMP, MUSIC, TV, SHOP }
private data class TransientNotice(val id: Int, val icon: AppIcon, val text: String, val accent: Color)
/** 01/01/2027 bước V5, V6: Store theo bản máy của APK này (3 GB hay 6 GB). */
private val storeOffer = com.pyincc.pet.store.StoreOffer.forBuild(BuildConfig.KITTY_STORE_TIER)

private enum class RoomDecor(val title: String, val icon: String) {
    RUG("Thảm", "▰"),
    BED("Giường", "⌂"),
    LAMP("Đèn ngủ", "☼"),
    MUSIC("Máy nhạc", "♫"),
    TV("Tivi", "▣"),
    PLANT("Cây", "♧"),
    // 28/12/2026 (chủ dự án: "bỏ chế độ noel và toàn bộ noel", Android chọn "Chỉ bỏ Noel trước"): bỏ cây thông, hộp quà,
    // vòng hoa, người tuyết (như iPhone 0.5.7).
}

class MainActivity : ComponentActivity() {
    override fun onStart() { super.onStart(); com.pyincc.pet.diagnostics.CrashReport.mark("started") }
    override fun onStop() { com.pyincc.pet.diagnostics.CrashReport.mark("stopped"); super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        com.pyincc.pet.diagnostics.CrashReport.install(this)
        val crash = com.pyincc.pet.diagnostics.CrashReport.takeLastReport(this)
        com.pyincc.pet.diagnostics.CrashReport.mark("activity_create")
        if (crash != null) {
            // Lần trước app bị đóng vì lỗi: Pet về Home (không tự ra ngoài lại) và hiện lỗi để người kiểm chụp gửi.
            runCatching { com.pyincc.pet.persistence.PetLocalPreferences(applicationContext).savePetPresence(PetPresence.HOME) }
            runCatching { com.pyincc.pet.persistence.PetLocalPreferences(applicationContext).savePendingOutsideRequest(false) }
        }
        // Bước 3 (18/12/2026, hạ mốc 28/12): máy dưới RAM 3 GB chỉ hiện màn báo, không chạy Pet và không bật Pet ngoài Home.
        val device = com.pyincc.pet.diagnostics.DeviceRequirements.read(applicationContext)
        android.util.Log.i("PyinccDevice", "sdk=${device.sdk} ram=${device.totalRamBytes} ok=${device.ok}")
        if (!device.ok) {
            setContent { com.pyincc.pet.diagnostics.DeviceTooWeakScreen(device) }
            return
        }
        // Gemini qua Firebase (23/12/2026): chỉ bật khi bản build có google-services.json; không có thì Pet chạy offline.
        com.pyincc.pet.ai.PetCloudAi.init(applicationContext)
        setContent {
            var report by remember { mutableStateOf(crash) }
            val shown = report
            if (shown != null) com.pyincc.pet.diagnostics.CrashReportScreen(shown) { report = null }
            else PyinccStartup { remember { com.pyincc.pet.diagnostics.CrashReport.mark("home_compose"); true }; PyinccPetApp() }
        }
    }
}

@Composable
private fun PyinccPetApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var appForeground by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    val haptics = LocalHapticFeedback.current
    val localPreferences = remember { com.pyincc.pet.persistence.PetLocalPreferences(context.applicationContext) }
    var uiLanguage by remember { mutableStateOf(localPreferences.loadUiLanguage()) }
    val languagePack = remember(uiLanguage) { UiLanguagePack.load(context, uiLanguage) }
    val life = remember {
        PetLifeController(localPreferences.loadPet(PetId("local-pet"), System.currentTimeMillis())).also { it.advanceIdle() }
    }
    val interactionService = remember { PetInteractionService(life) }
    var state by remember { mutableStateOf(life.snapshot()) }
    LaunchedEffect(state) { localPreferences.savePet(state) }
    val persistedPetPresence = remember { localPreferences.loadPetPresence() }
    var petPresence by remember { mutableStateOf(PetPresence.HOME) }
    var pendingOutsideRequest by remember {
        mutableStateOf(localPreferences.loadPendingOutsideRequest() || persistedPetPresence == PetPresence.OUTSIDE)
    }
    val presenceServiceState by PetPresenceRuntime.serviceState.collectAsState()
    // petName: chữ trong ô nhập. effectivePetName: tên Pet thật sự dùng (không trống, tối đa 24 ký tự).
    var petName by remember { mutableStateOf(localPreferences.loadPetName()) }
    // 17/12/2026, chủ dự án: "Bỏ pet 2D gộp lại 3D thôi" — chỉ còn Pet 3D trên mọi máy.
    val effectivePetName = com.pyincc.pet.core.PetNamePolicy.effective(petName)
    val currentPetName = rememberUpdatedState(effectivePetName)
    val currentUiLanguage = rememberUpdatedState(uiLanguage)
    val currentLanguagePack = rememberUpdatedState(languagePack)
    val homeBehaviorController = remember {
        HomePetBehaviorController(
            petName = { currentPetName.value },
            initialRoutineState = localPreferences.loadHomePetRoutineState(),
            language = { currentUiLanguage.value },
            initialGreetingState = localPreferences.loadHomeGreetingState(),
        )
    }
    var homeBehavior by remember { mutableStateOf(homeBehaviorController.state) }
    var page by remember { mutableStateOf(AppPage.HOME) }
    // Voice và Mic: một cài đặt chung cho mọi trang, lưu cho các lần mở sau (chỉnh trong Settings).
    var voiceOn by rememberSaveable { mutableStateOf(localPreferences.loadVoiceSetting()) }
    var micOn by rememberSaveable { mutableStateOf(localPreferences.loadMicSetting()) }
    // Lỗi giọng đọc (thiếu giọng offline…) chỉ báo một lần và hiện trong Settings, không lặp ở Home.
    var ttsIssue by remember { mutableStateOf<String?>(null) }
    var ttsIssueShown by remember { mutableStateOf(false) }
    val uiScope = androidx.compose.runtime.rememberCoroutineScope()
    // Hiến chương §13 + quyết định 08/12: xin quyền cần thiết MỘT lần ở lần chạy đầu sau cài, có giải thích
    // mục đích. Sau đó không tự hỏi lại; muốn đổi thì vào Settings → Quyền ứng dụng.
    var showInitialMicSetup by rememberSaveable { mutableStateOf(localPreferences.shouldAskInitialMicrophonePermission()) }
    val touchVoice = remember { com.pyincc.pet.petlife.TouchVoicePolicy() }
    // Chạm Pet: mỗi lần một động tác vui khác nhau (cười / Hello / vỗ tay), không chỉ nảy lên (UAT-19).
    val touchGesture = remember { com.pyincc.pet.petlife.TouchGesturePolicy() }
    // Nhật ký Mic/giọng đọc trong RAM, hiện ở Settings để chụp màn hình khi báo lỗi (UAT-19).
    val voiceTurnLog = remember { com.pyincc.pet.voice.VoiceTurnLog(capacity = 24) }
    var voiceLogVersion by remember { mutableIntStateOf(0) }
    fun logVoice(event: String) {
        voiceTurnLog.add(SystemClock.elapsedRealtime(), event)
        voiceLogVersion++
    }
    var initialMicPermissionPending by rememberSaveable { mutableStateOf(false) }
    var voiceListening by remember { mutableStateOf(false) }
    var pendingMicStart by rememberSaveable { mutableStateOf(false) }
    var petReply by remember { mutableStateOf("") }
    var voiceTranscript by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf("Voice sẵn sàng · ưu tiên trên máy") }
    val voiceSession = remember { com.pyincc.pet.voice.VoiceInteractionSession() }
    val voiceRuntime = remember { VoiceRuntime(context, uiLanguage) }
    // Bản 1 chỉ Home: Kitty học bằng lời ngay lúc trò chuyện (bộ não Kitty, KittyMemory).
    val localDialogue = remember {
        PetLocalDialogue(
            petName = { currentPetName.value },
            language = { currentUiLanguage.value },
            translate = { key -> currentLanguagePack.value.text(key) },
        )
    }
    val coreAi = remember { PetCoreAiOrchestrator(localDialogue, freeCloudReady = { com.pyincc.pet.ai.PetCloudAi.ready() }) }
    var petAnimation by remember { mutableStateOf(homeBehavior.animation) }
    val speechStore = remember { PetSpeechRuntime.store }
    val mouthSpeechState by speechStore.state.collectAsState()
    // Chữ câu Pet hiện dần theo giọng đọc (14/12/2026): vị trí từ máy báo, hoặc ước theo thời gian.
    var speechRangeEnd by remember { mutableIntStateOf(-1) }
    var speechStartedAtMs by remember { mutableStateOf(0L) }
    var speechRevealElapsedMs by remember { mutableStateOf(0L) }
    LaunchedEffect(mouthSpeechState, petReply) {
        while (mouthSpeechState == MouthSpeechState.SPEAKING) {
            speechRevealElapsedMs = SystemClock.elapsedRealtime() - speechStartedAtMs
            delay(100L)
        }
    }
    var activeHomeSpeechToken by remember { mutableIntStateOf(0) }
    var interactionVersion by remember { mutableIntStateOf(0) }
    var reactionVersion by remember { mutableIntStateOf(0) }
    var reactionEmoji by remember { mutableStateOf("♡") }
    // 17/12/2026 (chủ dự án: "decor phòng sẽ được thay đổi free"): đồ trang trí phòng miễn phí, ai cũng có,
    // đổi trong hộp Trang trí. Store không bán đồ trang trí.
    val ownedDecor = remember { RoomDecor.values().toSet() }
    // 28/12/2026: phụ kiện phòng 3D bật/tắt trong hộp Trang trí, miễn phí; mặc định hiện hết, lưu món đã tắt.
    var hiddenRoomDecor by remember { mutableStateOf(localPreferences.loadHiddenRoomDecor()) }
    // Pet và skin ở Home, chọn trong hộp Trang trí (18/12/2026, Bước 2). Ngoài Home dùng cùng lựa chọn.
    // 01/01/2027 Version 1 bước V5: Pet đã lưu mà bản máy này không có (bản 3 GB chỉ có Mèo Cam) thì dùng Pet mặc định.
    var homePet by remember {
        val saved = localPreferences.loadHomePet()
        mutableStateOf(if (storeOffer.offersPet(saved.key)) saved
            else com.pyincc.pet.render3d.PetModels.parse(storeOffer.defaultPet))
    }
    // Bước 6b (21/12/2026): máy mạnh (RAM từ 6 GB, WebView từ Chrome 100) vẽ Pet đẹp hơn; người dùng tắt được trong Cài đặt.
    val highGraphicsCapable = remember {
        com.pyincc.pet.render3d.PetRenderQualityPolicy.deviceSupportsHigh(
            com.pyincc.pet.diagnostics.DeviceRequirements.read(context).totalRamBytes,
            com.pyincc.pet.render3d.PetRenderQualityPolicy.webViewMajor(
                runCatching { androidx.webkit.WebViewCompat.getCurrentWebViewPackage(context)?.versionName }.getOrNull()))
    }
    var highGraphics by remember { mutableStateOf(localPreferences.loadHighGraphics()) }
    val homePetQuality = com.pyincc.pet.render3d.PetRenderQualityPolicy.choose(highGraphicsCapable, highGraphics)
    // Bước 6b: giữ Pet Home đã tải khi sang tab khác; thả khi app ẩn mà Pet không hiện, hoặc Android báo thiếu bộ nhớ.
    val homePetKeeper = remember { com.pyincc.pet.render3d.PetWebViewKeeper() }
    DisposableEffect(context) {
        val callbacks = object : android.content.ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) homePetKeeper.releaseIfHidden()
            }
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {}
            @Deprecated("Deprecated in Android")
            override fun onLowMemory() { homePetKeeper.releaseIfHidden() }
        }
        context.registerComponentCallbacks(callbacks)
        onDispose { context.unregisterComponentCallbacks(callbacks); homePetKeeper.release() }
    }
    // Pet ra ngoài Home thì cửa sổ nổi tự tải Pet riêng: thả Pet Home đang giữ để máy 4 GB không giữ hai trang 3D.
    LaunchedEffect(petPresence) { if (petPresence != PetPresence.HOME) homePetKeeper.release() }
    // Phòng chọn trong hộp Trang trí (17/12/2026). 01/01/2027 bản 1: lần đầu mở vào Phòng Tết
    // ("dùng Home Tết cho tất cả phiên bản Home 1"), sau đó giữ phòng người dùng chọn.
    var roomTheme by remember {
        val saved = localPreferences.loadHomeRoomTheme()
        val tetApplied = localPreferences.loadTetRoomApplied()
        // 01/01/2027 bước V5: phòng bản máy này không có trong Store thì về phòng mặc định.
        val first = com.pyincc.pet.render3d.HomeRoomTheme.initial(saved, tetApplied)
            .takeIf { storeOffer.offersRoom(it.name) }
            ?: com.pyincc.pet.render3d.HomeRoomTheme.DEFAULT
        // 28/12/2026 (như iPhone 0.5.7): phòng đã lưu không còn (Phòng Noel đã bỏ) thì lưu lại phòng mặc định.
        if (!tetApplied || saved != first.name) {
            localPreferences.saveHomeRoomTheme(first.name); localPreferences.saveTetRoomApplied()
        }
        localPreferences.clearOldNoelDecor()
        mutableStateOf(first)
    }
    // 17/12/2026 (chủ dự án): chữ nói chuyện trên nền phòng chỉ 1 dòng lịch sử + 1 dòng đang nói, tắt app là xóa.
    // Chỉ giữ trong bộ nhớ (remember), không lưu xuống máy.
    var talkLog by remember { mutableStateOf(emptyList<com.pyincc.pet.voice.TalkLines.Line>()) }
    val talkSeen = remember { arrayOf("", "") }
    // Người dùng nói (chữ Mic) và Pet đáp: thêm vào 2 dòng theo đúng thứ tự. Chỉ tính lời nói ở Home.
    LaunchedEffect(voiceTranscript, petReply) {
        if (voiceTranscript != talkSeen[0]) {
            talkSeen[0] = voiceTranscript
            if (page == AppPage.HOME) talkLog = com.pyincc.pet.voice.TalkLines.push(talkLog, com.pyincc.pet.voice.TalkLines.Speaker.USER, voiceTranscript)
        }
        if (petReply != talkSeen[1]) {
            talkSeen[1] = petReply
            if (page == AppPage.HOME) talkLog = com.pyincc.pet.voice.TalkLines.push(talkLog, com.pyincc.pet.voice.TalkLines.Speaker.PET, petReply)
        }
    }
    // 26/12/2026 (giống iPhone 0.5.6, chủ dự án 24/12: "text thoại hiển thị góc trái màn hình, chữ không nền, tự động xóa
    // câu thoại sau 2 giây chạy"): câu của chủ xóa 2 giây sau khi hiện; câu của Kitty xóa 2 giây sau khi Kitty nói xong.
    LaunchedEffect(talkLog, mouthSpeechState) {
        val shown = talkLog
        val last = shown.lastOrNull() ?: return@LaunchedEffect
        if (last.speaker == com.pyincc.pet.voice.TalkLines.Speaker.PET) {
            delay(400L)
            var waited = 0
            while (speechStore.state.value != MouthSpeechState.SILENT && waited < 240) { delay(250L); waited++ }
            // Giọng đọc tắt: chờ thêm khoảng thời gian đọc câu (14 chữ mỗi giây, 1,2 đến 7 giây) như bản iPhone.
            if (!voiceOn) delay((last.text.length / 14.0 * 1000).toLong().coerceIn(1_200L, 7_000L))
        }
        delay(2_000L)
        if (talkLog === shown && speechStore.state.value == MouthSpeechState.SILENT) talkLog = emptyList()
    }
    var transientNotice by remember { mutableStateOf<TransientNotice?>(null) }
    var noticeId by remember { mutableIntStateOf(0) }

    fun showNotice(icon: AppIcon, text: String, accent: Color = PetLavenderStrong) {
        noticeId += 1
        transientNotice = TransientNotice(noticeId, icon, text.trim(), accent)
    }

    fun homeNow(): HomePetNow = HomePetNow(System.currentTimeMillis(), LocalTime.now())

    fun applyHomeBehavior(next: HomePetBehaviorState) {
        homeBehavior = next
        petAnimation = next.animation
        interactionVersion = next.version
        if (homeBehavior.phase != HomePetPhase.INACTIVE)
            homeBehaviorController.routineState()?.let(localPreferences::saveHomePetRoutineState)
        homeBehaviorController.greetingState()?.let(localPreferences::saveHomeGreetingState)
    }

    fun beginPetTalk() { speechStore.startSpeaking() }

    fun finishPetTalk() {
        coreAi.finish(PetCoreAiOrchestrator.Task.PET_SPEECH)
        speechStore.stopSpeaking()
    }

    fun finishHomeSpeech() {
        val token = activeHomeSpeechToken
        activeHomeSpeechToken = 0
        if (token != 0) applyHomeBehavior(homeBehaviorController.speechFinished(token, homeNow()))
        finishPetTalk()
    }

    fun speakImmediateLocal(text: String): Boolean {
        if (!voiceOn || !appForeground || voiceListening || text.isBlank()) {
            if (text.isNotBlank()) logVoice(
                when {
                    !voiceOn -> "Không đọc trả lời: Pet nói thành tiếng đang tắt"
                    !appForeground -> "Không đọc trả lời: app không ở màn hình chính"
                    else -> "Không đọc trả lời: Mic còn đang nghe"
                },
            )
            return false
        }
        // User replies use the audio owner immediately; body gestures still use
        // their one-slot queue and do not delay the acknowledgment.
        voiceRuntime.interruptSpeech()
        if (coreAi.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH)) {
            voiceStatus = "Pet đang trả lời…"
            beginPetTalk()
            voiceRuntime.speak(currentLanguagePack.value.text(text))
            return true
        }
        return false
    }

    fun openDeviceSpeechSettings(action: String) {
        runCatching { context.startActivity(Intent(action)) }.onFailure {
            showNotice(AppIcon.VOICE, "Thiết bị không có mục cài đặt giọng nói này", PetMuted)
        }
    }

    /**
     * Một Mic cho toàn bộ (chủ dự án 14/12/2026): Pet đổi chỗ (ra ngoài hoặc về Home) thì lượt nghe
     * đang chạy dừng hẳn, không tự nghe tiếp. Người dùng bấm giữ nút Mic để nói lại.
     */
    fun stopListeningForPresenceChange() {
        pendingMicStart = false
        if (voiceListening) voiceRuntime.stopListening()
        coreAi.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
    }

    /**
     * Chủ dự án 15/12/2026: Pet đang ở ngoài mà người dùng mở Home thì Pet thôi ở ngoài và về Home.
     * Settings không gọi Pet về (bật/tắt Pet ngoài Home nằm ở đây).
     */
    fun openPage(target: AppPage) {
        if (target != AppPage.SETTINGS && (petPresence == PetPresence.OUTSIDE || pendingOutsideRequest)) {
            stopListeningForPresenceChange()
            pendingOutsideRequest = false
            localPreferences.savePendingOutsideRequest(false)
            PetPresenceService.stop(context)
            PetPresenceRuntime.stopped()
            petPresence = PetPresence.HOME
            localPreferences.savePetPresence(PetPresence.HOME)
            showNotice(AppIcon.HOME, "Pet về " + pageLabel(target), PetGreen)
        }
        page = target
    }

    fun togglePetPresence() {
        stopListeningForPresenceChange()
        if (petPresence == PetPresence.OUTSIDE || pendingOutsideRequest) {
            pendingOutsideRequest = false
            localPreferences.savePendingOutsideRequest(false)
            PetPresenceService.stop(context)
            PetPresenceRuntime.stopped()
            petPresence = PetPresence.HOME
            localPreferences.savePetPresence(PetPresence.HOME)
            page = AppPage.HOME
            showNotice(AppIcon.HOME, "Pet OFF · về Home", PetMuted)
            return
        }
        val request = PetPresenceRuntime.requestOutside(PetPresenceService.canDrawOverlays(context))
        pendingOutsideRequest = request.state.pendingOutside
        localPreferences.savePendingOutsideRequest(true)
        petPresence = PetPresence.HOME
        localPreferences.savePetPresence(PetPresence.HOME)
        when (request.launch) {
            PetPresenceLaunch.START_REQUESTED -> {
                showNotice(AppIcon.HOME, "Đang đưa Pet ra ngoài…", PetGreen)
            }
            PetPresenceLaunch.PERMISSION_REQUIRED -> {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                }
                showNotice(AppIcon.SETTINGS, "Bật quyền để Pet ra ngoài", PetMuted)
            }
        }
    }

    LaunchedEffect(presenceServiceState) {
        when (presenceServiceState.status) {
            PetPresenceServiceStatus.VISIBLE -> {
                stopListeningForPresenceChange()
                petPresence = PetPresence.OUTSIDE
                pendingOutsideRequest = false
                localPreferences.savePetPresence(PetPresence.OUTSIDE)
                localPreferences.savePendingOutsideRequest(false)
                showNotice(AppIcon.HOME, "Pet ON · đang ở ngoài", PetGreen)
            }
            PetPresenceServiceStatus.FAILED -> {
                petPresence = PetPresence.HOME
                pendingOutsideRequest = false
                localPreferences.savePetPresence(PetPresence.HOME)
                localPreferences.savePendingOutsideRequest(false)
                showNotice(
                    AppIcon.HOME,
                    presenceServiceState.failure ?: "Pet chưa thể ra ngoài",
                    PetMuted,
                )
            }
            PetPresenceServiceStatus.STOPPED -> if (petPresence == PetPresence.OUTSIDE) {
                // Pet ngoài Home về Home: Mic dừng, chờ người dùng chạm nút Mic.
                stopListeningForPresenceChange()
                petPresence = PetPresence.HOME
                localPreferences.savePetPresence(PetPresence.HOME)
            }
            PetPresenceServiceStatus.STARTING -> Unit
        }
    }

    LaunchedEffect(transientNotice?.id) {
        val id = transientNotice?.id ?: return@LaunchedEffect
        delay(1500)
        if (transientNotice?.id == id) transientNotice = null
    }

    LaunchedEffect(page, petPresence, appForeground) {
        val homeIsVisible = HomePetRuntimeGate.isActive(
            homeSelected = page == AppPage.HOME,
            appForeground = appForeground,
            petAtHome = petPresence == PetPresence.HOME,
            homeSurfaceMounted = page == AppPage.HOME,
        )
        if (homeIsVisible) {
            if (homeBehavior.phase == HomePetPhase.INACTIVE) {
                applyHomeBehavior(homeBehaviorController.enterHome(homeNow(), localPreferences.loadHomePetRoutineState()))
            }
        } else if (homeBehavior.phase != HomePetPhase.INACTIVE) {
            voiceRuntime.interruptSpeech()
            activeHomeSpeechToken = 0
            finishPetTalk()
            applyHomeBehavior(homeBehaviorController.leaveHome())
        }
    }

    LaunchedEffect(homeBehavior.deadlineAtMs, homeBehavior.transitionToken) {
        val deadline = homeBehavior.deadlineAtMs ?: return@LaunchedEffect
        val token = homeBehavior.transitionToken
        delay((deadline - System.currentTimeMillis()).coerceAtLeast(0L))
        applyHomeBehavior(homeBehaviorController.inactivityElapsed(token, homeNow(), voiceOn))
    }

    // Động tác lẻ khi Pet đứng chờ ở Home (14/12/2026). Không chạy khi Mic đang nghe hoặc Pet đang nói.
    val homeIdleActions = remember { com.pyincc.pet.petlife.HomeIdleActions() }
    LaunchedEffect(homeBehavior.phase, homeBehavior.actionInProgress, homeBehavior.transitionToken, voiceListening) {
        if (homeBehavior.phase != HomePetPhase.ACTIVE || homeBehavior.actionInProgress || voiceListening) return@LaunchedEffect
        delay(homeIdleActions.delayMs())
        if (voiceListening || speechStore.state.value != MouthSpeechState.SILENT) return@LaunchedEffect
        applyHomeBehavior(homeBehaviorController.idleAction(homeIdleActions.next(), homeNow()))
    }

    LaunchedEffect(homeBehavior.speech?.token, voiceOn, voiceListening) {
        val speech = homeBehavior.speech ?: return@LaunchedEffect
        petReply = speech.text
        if (voiceListening) return@LaunchedEffect
        if (speech.audible && voiceOn && coreAi.tryStart(PetCoreAiOrchestrator.Task.PET_SPEECH)) {
            activeHomeSpeechToken = speech.token
            beginPetTalk()
            logVoice("Pet nói: \"${speech.text.take(30)}\"")
            voiceRuntime.speak(currentLanguagePack.value.text(speech.text))
        } else {
            if (speech.audible) logVoice(
                if (!voiceOn) "Không nói câu: Pet nói thành tiếng đang tắt"
                else "Không nói câu: đang bận ${coreAi.activeTask() ?: ""}",
            )
            applyHomeBehavior(homeBehaviorController.speechFinished(speech.token, homeNow()))
        }
    }

    LaunchedEffect(pendingOutsideRequest, appForeground) {
        if (pendingOutsideRequest && appForeground && PetPresenceService.canDrawOverlays(context)) {
            PetPresenceService.start(context)
        }
    }

    fun beginPermittedCapture() {
        if (!appForeground || !micOn) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            voiceStatus = "Cần bật quyền Microphone trong cài đặt ứng dụng"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            return
        }
        voiceRuntime.microphoneProblem()?.let { problem ->
            voiceStatus = problem
            showNotice(AppIcon.VOICE, problem, PetMuted)
            return
        }
        voiceRuntime.resumeAudio()
        if (!voiceRuntime.isAvailable()) {
            voiceStatus = "Thiết bị chưa có dịch vụ nhận giọng nói"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            return
        }
        voiceRuntime.interruptSpeech()
        // Discard deferred routine speech before capture, including speech that
        // never started. It cannot jump ahead of the user's next reply.
        homeBehavior.speech?.let { speech ->
            applyHomeBehavior(homeBehaviorController.speechFinished(speech.token, homeNow()))
        }
        if (!coreAi.tryStart(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)) {
            voiceStatus = "Mic đang nghe hoặc một tác vụ đang xử lý"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            return
        }
        voiceStatus = "Đang nghe…"
        voiceRuntime.startListening()
    }

    val requestMicPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (initialMicPermissionPending) {
            initialMicPermissionPending = false
            if (granted && micOn) {
                voiceStatus = "Nói bằng giọng · bấm giữ nút Mic để nói"
                showNotice(AppIcon.VOICE, "Bấm giữ nút Mic để nói", PetGreen)
            } else {
                micOn = false
                localPreferences.saveMicSetting(false)
                pendingMicStart = false
                voiceStatus = "Mic OFF · cần quyền Microphone để nói"
                showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            }
        } else if (!granted) {
            micOn = false
            localPreferences.saveMicSetting(false)
            pendingMicStart = false
            voiceStatus = "Mic OFF · cần quyền Microphone để nghe"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
        }
    }

    // 26/12/2026: trạng thái Kitty giống bản iPhone 0.5.6 (dùng ở Mic, vòng đời app và màn Home).
    val kittyAddress = remember { com.pyincc.pet.petlife.KittyAddress(localPreferences.kittyAddressStore()) }
    val kittyMemory = remember {
        com.pyincc.pet.learning.KittyMemory(kittyAddress, localPreferences.loadKittyMemory(), save = { localPreferences.saveKittyMemory(it) })
    }
    val kittyBrain = remember { com.pyincc.pet.voice.KittyBrain(kittyMemory) }
    val kittyTouch = remember { com.pyincc.pet.petlife.KittyTouchPolicy() }
    val kittyAware = remember { com.pyincc.pet.petlife.KittyAwareness() }
    val kittyDevice = remember { com.pyincc.pet.petlife.KittyDevice(context) }
    var petWear by remember {
        // 28/12/2026 (như iPhone 0.5.7): bỏ món đã gỡ khỏi Store (mũ Noel) trong đồ đã lưu của bản cũ.
        val saved = localPreferences.loadPetWear()
        val clean = com.pyincc.pet.voice.KittyWear.encode(com.pyincc.pet.voice.KittyWear.decode(saved))
        if (clean != saved) localPreferences.savePetWear(clean)
        mutableStateOf(clean)
    }
    var kittyIntroAsks by remember { mutableIntStateOf(0) }
    var kittyConversing by remember { mutableStateOf(false) }
    var kittySongPlaying by remember { mutableStateOf(false) }
    var kittyLastUserAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var kittyDimmed by remember { mutableStateOf(false) }
    var kittyAutoPlay by remember { mutableStateOf(localPreferences.loadAutoPlay()) }
    var kittyDataVersion by remember { mutableIntStateOf(0) }
    var kittyTimerJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    appForeground = false
                    // 26/12/2026 (giống iPhone): rời app thì thôi hát, trả độ sáng, nhớ giờ Sen rời đi để lần sau chào mừng.
                    kittyConversing = false
                    if (kittySongPlaying) { kittyDevice.stopSong(); kittySongPlaying = false }
                    if (kittyDimmed) { kittyDevice.restoreBrightness(); kittyDimmed = false }
                    localPreferences.saveLastSeenMs(System.currentTimeMillis())
                    // Xuống nền hoặc tắt màn hình: tắt hết như lúc chưa mở app (chủ dự án 14/12/2026).
                    // Không nghe, không nói, không tự mở Mic lại khi quay vào.
                    voiceRuntime.suspendAudio()
                    coreAi.reset()
                }
                Lifecycle.Event.ON_STOP -> {
                    // Tắt màn hình hoặc rời app hẳn (không phải hộp xin quyền Mic, hộp đó chỉ làm ON_PAUSE):
                    // bỏ lượt Mic đang chờ để mở lại app không tự nghe.
                    pendingMicStart = false
                    // 17/12/2026 (chủ dự án: "xóa chat khi tắt app"): rời app thì xóa chữ nói chuyện.
                    talkLog = emptyList()
                    voiceTranscript = ""
                    petReply = ""
                    talkSeen[0] = ""
                    talkSeen[1] = ""
                }
                Lifecycle.Event.ON_RESUME -> {
                    appForeground = true
                    // Nút loa của Pet ngoài Home có thể đã đổi Voice: đọc lại cài đặt chung.
                    voiceOn = localPreferences.loadVoiceSetting()
                    voiceRuntime.resumeAudio()
                    if (pendingMicStart && micOn) {
                        pendingMicStart = false
                        beginPermittedCapture()
                    }
                    life.resumeHome()
                    state = life.snapshot()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun react(action: PetAction, emoji: String, text: String, sound: Int? = null, tickle: Boolean = false, speak: Boolean = true, source: PetCoreAiOrchestrator.Source = PetCoreAiOrchestrator.Source.TOUCH, animationOverride: PetAnimation? = null) {
        if (voiceOn) voiceSession.touch(System.currentTimeMillis())
        val decision = coreAi.dispatch(
            PetCoreAiOrchestrator.Request(
                source = source,
                action = action,
            ),
        )
        if (decision.route != PetCoreAiOrchestrator.Route.LOCAL_ACTION) return
        val outcome = interactionService.interact(action) ?: return
        state = outcome.state
        val reactAnimation = animationOverride ?: outcome.interaction.animation
        val homeInteraction = page == AppPage.HOME && petPresence == PetPresence.HOME && appForeground
        if (homeInteraction) {
            // Chủ dự án 21/12/2026: thao tác của người dùng luôn ưu tiên. Chạm hay lệnh giọng nói đều cắt câu Pet đang nói
            // và động tác đang chạy để phản ứng ngay, không xếp hàng.
            voiceRuntime.interruptSpeech()
            applyHomeBehavior(
                homeBehaviorController.interact(
                    animation = reactAnimation,
                    now = homeNow(),
                    text = text.takeIf { speak && source != PetCoreAiOrchestrator.Source.VOICE },
                    audible = speak && voiceOn && source != PetCoreAiOrchestrator.Source.VOICE,
                ),
            )
        } else {
            petAnimation = reactAnimation
            interactionVersion++
        }
        reactionEmoji = emoji
        reactionVersion++
        haptics.performHapticFeedback(if (tickle) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        sound?.let { playOneShot(context, it) }
        if (!homeInteraction && text.isNotBlank()) showNotice(AppIcon.TOUCH, text)
        if (speak && voiceOn && (!homeInteraction || source == PetCoreAiOrchestrator.Source.VOICE)) {
            speakImmediateLocal(text)
        }
    }

    fun wakePet(speak: Boolean = true, source: PetCoreAiOrchestrator.Source = PetCoreAiOrchestrator.Source.TOUCH) = react(PetAction.WAKE, "☀", "Mèo tỉnh rồi — nhìn Sen nè", speak = speak, source = source)
    fun restPet(source: PetCoreAiOrchestrator.Source = PetCoreAiOrchestrator.Source.TOUCH) = react(PetAction.REST, "☾", "Mèo nằm nghỉ một chút", source = source)

    fun startVoice() {
        if (!appForeground) return
        if (!micOn) {
            voiceStatus = "Mic đang OFF · chạm Mic để bật"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            return
        }
        val now = System.currentTimeMillis()
        if (voiceSession.isEnabled()) voiceSession.touch(now) else voiceSession.enable(now)
        if (voiceListening) {
            voiceSession.touch(System.currentTimeMillis())
            voiceRuntime.stopListening()
            coreAi.reset()
            voiceStatus = "Mic đã dừng · Voice ${if (voiceOn) "ON" else "OFF"}"
            showNotice(AppIcon.VOICE, "Mic đã dừng", PetMuted)
            return
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginPermittedCapture()
        } else {
            // Quyền chỉ được hỏi một lần ở lần chạy đầu; không bật hộp xin quyền lại.
            voiceStatus = "Chưa có quyền Microphone · bật trong Settings → Quyền ứng dụng"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
        }
    }

    /**
     * Chạm Pet lúc Mic đang nghe: câu đáp khi chạm trước đây bị bỏ vì Pet chỉ nói khi Mic không nghe
     * (UAT-19, 14/12/2026). Dừng lượt nghe này để Pet nói; muốn nói tiếp thì bấm giữ Mic lần nữa.
     */
    fun pauseListeningForTouchLine(line: String?) {
        if (line == null || !voiceOn || !voiceListening) return
        logVoice("Chạm Pet: tạm dừng nghe để Pet nói")
        voiceRuntime.stopListening()
    }

    /** Dừng lượt nghe đang chạy (đổi ngôn ngữ, đổi trang, chuyển sang chat chữ). */
    fun stopConversation(status: String? = null) {
        if (voiceListening) voiceRuntime.stopListening()
        coreAi.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
        status?.let { voiceStatus = it }
    }

    /** Sau khi Pet có câu trả lời: nói ra nếu Voice bật. Mic bấm giữ nên không tự nghe tiếp. */
    fun replyInConversation(reply: String) {
        speakImmediateLocal(reply)
    }

    /**
     * Nút Mic bấm giữ (chủ dự án 14/12/2026): bấm thì Pet nghe một câu, buông tay thì Mic tắt và
     * Pet trả lời. Không còn nghe liên tục.
     */
    fun onHomeMicPress() {
        // 26/12/2026 (giống iPhone 0.5.6): chạm Mic để nói chuyện; chạm lại lúc đang nghe thì tắt Mic.
        if (voiceListening) {
            kittyConversing = false
            logVoice("Chạm Mic: tắt nói chuyện")
            voiceRuntime.releaseToFinish()
            return
        }
        kittyConversing = true
        if (kittySongPlaying) { kittyDevice.stopSong(); kittySongPlaying = false }
        if (kittyDimmed) { kittyDevice.restoreBrightness(); kittyDimmed = false }
        kittyLastUserAt = System.currentTimeMillis()
        voiceTurnLog.startTurn(
            SystemClock.elapsedRealtime(),
            "Bấm giữ Mic · Pet 3D · giọng Pet ${if (voiceOn) "bật" else "tắt"}",
        )
        voiceLogVersion++
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            voiceStatus = "Chưa có quyền Microphone · bật trong Settings → Quyền ứng dụng"
            showNotice(AppIcon.VOICE, voiceStatus, PetMuted)
            return
        }
        if (!micOn) {
            micOn = true
            localPreferences.saveMicSetting(true)
        }
        startVoice()
    }

    fun onHomeMicRelease() {
        logVoice("Buông nút Mic")
        voiceRuntime.releaseToFinish()
    }

    /** Chuyển giữa chat bằng chữ (Mic tắt) và nói bằng giọng (Mic bấm giữ). Bật không tự ghi âm. */
    fun toggleMic() {
        if (micOn) {
            micOn = false
            localPreferences.saveMicSetting(false)
            pendingMicStart = false
            voiceRuntime.stopListening()
            stopConversation("Chat bằng chữ · Mic tắt")
            showNotice(AppIcon.VOICE, "Chat bằng chữ · Mic đã tắt", PetMuted)
        } else {
            micOn = true
            localPreferences.saveMicSetting(true)
            voiceStatus = "Nói bằng giọng · bấm giữ nút Mic để nói"
            showNotice(AppIcon.VOICE, "Bấm giữ nút Mic để nói", PetGreen)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                // Không bật hộp xin quyền lần nữa; người dùng tự bật ở trang quyền của Android.
                showNotice(AppIcon.VOICE, "Chưa có quyền Microphone · vào Settings → Quyền ứng dụng", PetMuted)
            }
        }
    }

    fun toggleVoice() {
        if (voiceOn) {
            voiceOn = false
            localPreferences.saveVoiceSetting(false)
            voiceRuntime.interruptSpeech()
            if (activeHomeSpeechToken != 0) finishHomeSpeech() else finishPetTalk()
            voiceStatus = "Voice đã tắt"
            showNotice(AppIcon.VOICE, "Voice OFF", PetMuted)
        } else {
            voiceOn = true
            localPreferences.saveVoiceSetting(true)
            if (appForeground) voiceRuntime.resumeAudio()
            voiceStatus = "Voice đã bật"
            showNotice(AppIcon.VOICE, "Voice ON", PetGreen)
        }
    }

    // ===== 26/12/2026: Kitty giống bản iPhone 0.5.6 (chủ dự án: "chuyển qua build repo android y như bản iphone") =====
    // Một đường động tác duy nhất: mọi câu Kitty nói và động tác đều đi qua homeBehaviorController.interact (PROJECT_LOCK).
    fun kittyAtHome(): Boolean = page == AppPage.HOME && petPresence == PetPresence.HOME && appForeground

    fun kittyUndim() {
        if (kittyDimmed) { kittyDevice.restoreBrightness(); kittyDimmed = false }
    }

    fun kittyStopSong() {
        if (kittySongPlaying) { kittyDevice.stopSong(); kittySongPlaying = false }
    }

    /** Kitty làm một động tác kèm một câu (có giọng nếu Voice bật). [address]: thay "Sen" bằng cách gọi chủ đã chọn. */
    fun kittyPlay(animation: PetAnimation, line: String, effect: String = "", address: Boolean = true,
                  encore: com.pyincc.pet.petlife.KittyMove? = null) {
        val text = (if (address) kittyAddress.apply(line) else line).trim()
        if (!kittyAtHome()) {
            if (text.isNotEmpty()) { petReply = text; showNotice(AppIcon.TOUCH, text) }
            return
        }
        voiceRuntime.interruptSpeech()
        activeHomeSpeechToken = 0
        finishPetTalk()
        applyHomeBehavior(homeBehaviorController.interact(animation, homeNow(), text = text.ifEmpty { null }, audible = voiceOn && text.isNotEmpty()))
        if (effect.isNotEmpty()) { reactionEmoji = effect; reactionVersion++ }
        if (text.isNotEmpty()) kittyMemory.addDiary(false, text)
        encore?.let { next ->
            uiScope.launch {
                delay(2_600L)
                if (kittyAtHome()) applyHomeBehavior(homeBehaviorController.interact(next.animation, homeNow()))
            }
        }
    }

    fun kittyMove(move: com.pyincc.pet.petlife.KittyMove, line: String, address: Boolean = true, encore: com.pyincc.pet.petlife.KittyMove? = null) =
        kittyPlay(move.animation, line, move.effect, address, encore)

    fun kittyBeat(beat: com.pyincc.pet.petlife.KittyBeat?) {
        beat ?: return
        if (beat.log.isNotEmpty()) logVoice(beat.log)
        kittyMove(beat.move, beat.line, beat.address)
    }

    fun kittySetWear(item: com.pyincc.pet.voice.KittyWear?, on: Boolean) {
        petWear = com.pyincc.pet.voice.KittyWear.apply(petWear, com.pyincc.pet.voice.KittyCommand.Wear(item?.id, on))
        localPreferences.savePetWear(petWear)
    }

    /** Lệnh máy (mở app, đèn pin, độ sáng, hẹn giờ, đồ mặc). Kitty nói xong câu rồi mới rời app. */
    fun kittyPerform(command: com.pyincc.pet.voice.KittyCommand) {
        when (command) {
            is com.pyincc.pet.voice.KittyCommand.OpenLink -> {
                kittyConversing = false
                uiScope.launch {
                    delay(1_200L)
                    var waited = 0
                    while (speechStore.state.value != MouthSpeechState.SILENT && waited < 38) { delay(100L); waited++ }
                    if (!kittyDevice.open(command)) kittyMove(com.pyincc.pet.petlife.KittyMove.SORRY,
                        "${currentPetName.value} chưa mở được ${command.name}. Sen thử lại sau nhé.")
                }
            }
            com.pyincc.pet.voice.KittyCommand.OpenSettings -> kittyDevice.openAppSettings()
            com.pyincc.pet.voice.KittyCommand.ScreenOff -> {
                kittyConversing = false
                uiScope.launch { delay(3_500L); if (kittyAtHome()) { kittyDevice.dim(); kittyDimmed = true } }
            }
            is com.pyincc.pet.voice.KittyCommand.Brightness -> kittyDevice.brightness(command.up)
            is com.pyincc.pet.voice.KittyCommand.Torch -> if (!kittyDevice.torch(command.on))
                showNotice(AppIcon.SETTINGS, "Máy này không bật được đèn pin", PetMuted)
            is com.pyincc.pet.voice.KittyCommand.Timer -> {
                kittyTimerJob?.cancel()
                kittyTimerJob = uiScope.launch {
                    delay(command.minutes * 60_000L)
                    kittyMove(com.pyincc.pet.petlife.KittyMove.CLAP, "Sen ơi, hết ${command.minutes} phút rồi nè!")
                    if (!kittyAtHome()) showNotice(AppIcon.TOUCH, "Hết ${command.minutes} phút rồi", PetGreen)
                }
            }
            is com.pyincc.pet.voice.KittyCommand.Wear -> {
                petWear = com.pyincc.pet.voice.KittyWear.apply(petWear, command)
                localPreferences.savePetWear(petWear)
            }
        }
    }

    /** Hát: tìm đoạn nghe thử 30 giây (iTunes), Gemini giới thiệu một câu (chờ tối đa 3 giây), rồi Kitty nhún theo nhạc. */
    fun kittySing(title: String) {
        val name = currentPetName.value
        kittyConversing = false  // Mic không nghe lẫn tiếng nhạc
        kittyPlay(PetAnimation.THINKING, "")
        uiScope.launch {
            val song = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.pyincc.pet.ai.KittySongSearch.search(title) }
            if (song == null) {
                kittyMove(com.pyincc.pet.petlife.KittyMove.THINK, "$name chưa tìm thấy bài \"$title\". Sen kiểm tra mạng hoặc nói thêm tên ca sĩ nha.")
                return@launch
            }
            val about = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                com.pyincc.pet.ai.PetCloudAi.ask(com.pyincc.pet.voice.KittyBrain.songQuestion(song.title, song.artist), name, kittyAddress)
            }
            kittyMove(com.pyincc.pet.petlife.KittyMove.GROOVE, "$name mở bài ${song.title} của ${song.artist} nè! " +
                (about?.let { "$it " } ?: "") + "Đoạn nghe thử 30 giây giọng ca sĩ thật, từ Apple Music.")
            // Kitty giới thiệu xong mới phát nhạc, không nói chồng lên tiếng hát.
            delay(800L)
            var waited = 0
            while (speechStore.state.value != MouthSpeechState.SILENT && waited < 60) { delay(250L); waited++ }
            if (!kittyAtHome()) return@launch
            kittySongPlaying = true
            kittyDevice.play(song.preview, onEnded = {
                kittySongPlaying = false
                kittyMove(com.pyincc.pet.petlife.KittyMove.CLAP, "Hay quá! Muốn nghe bài khác thì Sen nói \"Kitty hát bài\" rồi tên bài nha.")
            }, onFailed = {
                kittySongPlaying = false
                kittyMove(com.pyincc.pet.petlife.KittyMove.SORRY, "$name chưa phát được bài này. Sen thử lại sau nha.")
            })
            // Nhảy theo nhạc suốt 30 giây (5 lượt); Sen chạm là dừng cả nhạc lẫn động tác.
            repeat(5) {
                if (!kittySongPlaying || !kittyAtHome()) return@launch
                applyHomeBehavior(homeBehaviorController.interact(PetAnimation.DANCING, homeNow()))
                reactionEmoji = "♪"; reactionVersion++
                delay(6_000L)
            }
        }
    }

    /** Tra cứu qua Gemini có internet, trong giới hạn câu Gemini mỗi ngày. Không được thì Pet trả lời offline như cũ. */
    fun kittyLookup(query: String, original: String) {
        val name = currentPetName.value
        applyHomeBehavior(homeBehaviorController.interact(PetAnimation.THINKING, homeNow()))
        uiScope.launch {
            val fact = com.pyincc.pet.ai.PetCloudAi.ask(com.pyincc.pet.voice.KittyBrain.lookupQuestion(query), name, kittyAddress)
            logVoice("Tra cứu Gemini: ${if (fact != null) "được" else "không được"}")
            kittyMove(com.pyincc.pet.petlife.KittyMove.THINK, fact ?: localDialogue.fallback(original))
        }
    }

    /**
     * Câu Sen nói hoặc gõ ở Home: chào làm quen, lệnh máy, dạy chiêu, nhớ điều Sen kể, hát, tra cứu (bộ não bản iPhone).
     * false = bộ não Kitty không nhận, để PyinccCore AI trả lời như cũ (câu có sẵn, rồi Gemini).
     */
    fun kittyHandle(raw: String, fromVoice: Boolean = true): Boolean {
        val text = raw.trim()
        if (text.isEmpty() || !kittyAtHome()) return false
        kittyLastUserAt = System.currentTimeMillis()
        kittyUndim()
        kittyStopSong()  // Sen nói câu mới thì thôi hát, Kitty không nói chồng lên nhạc
        val name = currentPetName.value
        if (kittyIntroAsks > 0) {
            val answered = com.pyincc.pet.petlife.KittyGreeting.answer(text, kittyIntroAsks, kittyAddress, name)
            if (answered != null) {
                kittyIntroAsks = answered.second
                kittyDataVersion++
                if (fromVoice) voiceTranscript = text
                kittyBeat(answered.first)
                return true
            }
            // Câu hỏi hay câu ra lệnh cho Kitty không phải câu trả lời: thôi hỏi, Kitty trả lời như thường.
            kittyIntroAsks = 0
        }
        val normalized = com.pyincc.pet.voice.KittyText.normalize(text)
        kittyMemory.addDiary(true, text)
        com.pyincc.pet.voice.KittyBrain.mood(normalized)?.let { kittyMemory.noteMood(it) }
        val reply = kittyBrain.respond(text, name)
        if (reply == null) {
            val query = com.pyincc.pet.voice.KittyBrain.implicitLookup(text, name) ?: return false
            if (fromVoice) voiceTranscript = text
            kittyLookup(query, text)
            return true
        }
        if (fromVoice) voiceTranscript = text
        logVoice("Kitty: ${reply.source.title}")
        when (val needs = reply.needs) {
            is com.pyincc.pet.voice.KittyReply.Needs.Song -> { kittySing(needs.title); kittyDataVersion++; return true }
            is com.pyincc.pet.voice.KittyReply.Needs.Lookup -> { kittyLookup(needs.query, text); return true }
            null -> Unit
        }
        var said = reply.text
        var encore = reply.encore
        val move = reply.move
        if (move != null && reply.source == com.pyincc.pet.voice.KittyReply.Source.COMMAND && reply.command == null) {
            // Chỉ đếm động tác Sen bảo bằng lời ("Kitty nhảy đi"); tập nhiều ngày thì lên cấp, cấp 3 làm thêm một động tác.
            val (level, leveledUp) = kittyMemory.practice(move)
            if (leveledUp) said += " ${move.title} của $name lên cấp $level rồi nè!"
            if (level >= 3 && encore == null) encore = if (move == com.pyincc.pet.petlife.KittyMove.CLAP) com.pyincc.pet.petlife.KittyMove.EXCITED else com.pyincc.pet.petlife.KittyMove.CLAP
        }
        if (move != null) kittyMove(move, said, encore = encore)
        else kittyPlay(PetAnimation.LISTENING, said)
        if (move == com.pyincc.pet.petlife.KittyMove.SLEEP) kittyConversing = false
        reply.command?.let { kittyPerform(it) }
        kittyDataVersion++
        return true
    }

    /**
     * Câu chào khi mở Home (giống iPhone 0.5.6): lần đầu sau cài thì Kitty tự giới thiệu và hỏi cách gọi (một lần duy nhất);
     * Sen quay lại sau hơn 3 tiếng thì mừng rỡ; lần mở đầu tiên trong ngày dùng điều Kitty đã học. null = câu chào thường.
     */
    fun kittyOpeningGreeting(): Pair<PetAnimation, String>? {
        val name = currentPetName.value
        val now = System.currentTimeMillis()
        kittyMemory.noteDay()
        val lastSeen = localPreferences.loadLastSeenMs()
        localPreferences.saveLastSeenMs(now)
        if (!kittyAddress.introDone) {
            kittyAddress.markIntroDone()
            kittyIntroAsks = 2
            kittyDataVersion++
            logVoice("Kitty: chào làm quen lần đầu")
            // Hỏi xong thì Kitty nghe câu trả lời (chỉ khi đã có quyền Mic; không hỏi quyền lại).
            if (micOn && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) kittyConversing = true
            // Câu này nói nguyên văn ("Sen" ở đây là một gợi ý cách gọi), không thay chữ.
            return com.pyincc.pet.petlife.KittyMove.HELLO.animation to com.pyincc.pet.petlife.KittyGreeting.introLine(name)
        }
        val hour = java.time.LocalTime.now().hour
        val sleepHour = hour >= 23 || hour < 6
        kittyAware.welcomeBack(now, lastSeen, sleepHour, name)?.let { beat ->
            logVoice(beat.log)
            return beat.move.animation to kittyAddress.apply(beat.line)
        }
        val today = java.time.LocalDate.now().toString()
        if (localPreferences.loadLearnedGreetingDay() != today) {
            localPreferences.saveLearnedGreetingDay(today)
            com.pyincc.pet.petlife.KittyGreeting.learned(kittyMemory, name)?.let { beat ->
                return beat.move.animation to (if (beat.address) kittyAddress.apply(beat.line) else beat.line)
            }
        }
        return null
    }

    /** Chạm Pet theo vùng (đầu, bụng, chân) và theo số lần chạm (chọc 6 lần thì giận, 10 lần thì khóc). */
    fun kittyTap(height: Double?) {
        kittyLastUserAt = System.currentTimeMillis()
        kittyUndim()
        if (kittySongPlaying) { kittyStopSong(); applyHomeBehavior(homeBehaviorController.interact(PetAnimation.STANDING, homeNow())); return }
        val sleeping = homeBehavior.animation == PetAnimation.SLEEP || state.mode == PetMode.OFF
        if (sleeping && state.mode == PetMode.OFF) { wakePet(speak = false); return }
        val beat = kittyTouch.tap(System.currentTimeMillis(), height, sleeping, currentPetName.value) ?: return
        if (voiceListening) voiceRuntime.stopListening()
        kittyBeat(beat)
    }

    // Kitty tự biết: sạc pin, pin yếu, khuya thì ngáp, lâu không chơi thì buồn chán, có nhạc từ app khác thì nhún theo.
    LaunchedEffect(page, petPresence, appForeground, kittyAutoPlay) {
        if (!kittyAtHome()) return@LaunchedEffect
        var grooved = false
        while (true) {
            delay(30_000L)
            if (!kittyAtHome() || voiceListening || kittySongPlaying || speechStore.state.value != MouthSpeechState.SILENT) continue
            if (homeBehavior.animation == PetAnimation.SLEEP) continue
            val now = System.currentTimeMillis()
            val today = java.time.LocalDate.now().toString()
            val battery = kittyDevice.battery()
            val beat = kittyAware.check(now, java.time.LocalTime.now().hour, battery?.first, battery?.second,
                localPreferences.loadYawnDay() == today, kittyLastUserAt, kittyAutoPlay, currentPetName.value)
            if (beat != null) {
                if (beat.move == com.pyincc.pet.petlife.KittyMove.YAWN) localPreferences.saveYawnDay(today)
                kittyBeat(beat)
                continue
            }
            val music = kittyDevice.otherMusicPlaying()
            if (music && !grooved && kittyAutoPlay) {
                kittyMove(com.pyincc.pet.petlife.KittyMove.GROOVE, com.pyincc.pet.petlife.KittyGreeting.musicIntro(currentPetName.value))
            }
            grooved = music
        }
    }

    // Lắc máy mạnh thì Kitty chóng mặt; chỉ nghe gia tốc kế khi Home đang mở.
    DisposableEffect(page, petPresence, appForeground) {
        if (kittyAtHome()) kittyDevice.startShake { kittyBeat(kittyAware.shaken(System.currentTimeMillis(), currentPetName.value)) }
        onDispose { kittyDevice.stopShake() }
    }
    // ===== hết phần Kitty giống bản iPhone =====

    LaunchedEffect(micOn, voiceListening, interactionVersion, reactionVersion, petReply, voiceTranscript) {
        if (!micOn) {
            voiceSession.disable()
            return@LaunchedEffect
        }
        val now = System.currentTimeMillis()
        if (!voiceSession.isActive(now)) voiceSession.enable(now) else voiceSession.touch(now)
        delay(5 * 60_000L + 100L)
        if (micOn && voiceSession.shouldStopListening(System.currentTimeMillis())) {
            // Lâu không tương tác chỉ kết thúc lượt nghe; Voice giữ nguyên.
            voiceRuntime.stopListening()
            stopConversation("Mic nghỉ · chạm Mic để nói tiếp")
        }
    }

    DisposableEffect(voiceRuntime) {
        voiceRuntime.onReply = { petReply = it; speechRangeEnd = -1; speechStartedAtMs = SystemClock.elapsedRealtime(); speechRevealElapsedMs = 0L }
        voiceRuntime.onSpeechProgress = { end -> speechRangeEnd = end }
        voiceRuntime.speechProblem()?.let { ttsIssue = it }
        voiceRuntime.onTrace = { logVoice(it) }
        voiceRuntime.onListeningChanged = { listening ->
            // Chỉ ghi khi đổi trạng thái: app ra nền nhiều lần không còn để lại hàng loạt dòng "Dừng nghe".
            if (listening != voiceListening) {
                logVoice(if (listening) "Bắt đầu nghe · ${if (voiceRuntime.isOnDevice()) "trên máy" else "Android"}" else "Dừng nghe")
            }
            voiceListening = listening
            if (listening) coreAi.tryStart(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
            else coreAi.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
            if (listening) {
                voiceStatus = if (voiceRuntime.isOnDevice()) "Đang nghe · trên máy…" else "Đang nghe · Android…"
            } else if (voiceStatus.startsWith("Đang nghe")) {
                voiceStatus = if (voiceRuntime.isOnDevice()) "Voice sẵn sàng · trên máy" else "Voice sẵn sàng · Android"
            }
        }
        voiceRuntime.onAvailabilityChanged = { availability ->
            voiceStatus = availability
            logVoice(availability)
        }
        voiceRuntime.onTranscript = { transcript ->
            if (micOn) voiceSession.touch(System.currentTimeMillis())
            voiceTranscript = transcript
        }
        voiceRuntime.onSpeechDone = {
            logVoice("Pet nói xong")
            coreAi.finish(PetCoreAiOrchestrator.Task.PET_SPEECH)
            if (activeHomeSpeechToken != 0) finishHomeSpeech() else finishPetTalk()
            // 26/12/2026 (giống iPhone 0.5.6): đang nói chuyện thì Kitty nói xong là nghe tiếp, không cần bấm Mic lại.
            if (kittyConversing && kittyAtHome() && micOn && !kittySongPlaying && homeBehavior.animation != PetAnimation.SLEEP) {
                uiScope.launch {
                    delay(400L)
                    if (kittyConversing && kittyAtHome() && !voiceListening && speechStore.state.value == MouthSpeechState.SILENT) startVoice()
                }
            }
        }
        voiceRuntime.onSpeechError = { message ->
            // Lỗi giọng đọc không làm dừng Mic. Báo một lần; chi tiết nằm trong Settings.
            logVoice("Lỗi giọng đọc: $message")
            ttsIssue = message
            if (!ttsIssueShown) {
                ttsIssueShown = true
                showNotice(AppIcon.VOICE, "Pet trả lời bằng chữ · xem Giọng đọc trong Settings", PetMuted)
            }
        }
        voiceRuntime.onNoSpeech = {
            logVoice("Không nghe thấy câu nói")
            // Im 5 giây thì tắt Mic, không hỏi lại (chủ dự án 24/12/2026: "mic sẽ tắt sau 5 giây nếu không voice").
            kittyConversing = false
            coreAi.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
            voiceStatus = "Mic nghỉ · chạm Mic để nói"
            showNotice(AppIcon.VOICE, "Pet chưa nghe thấy, chạm Mic để nói lại", PetMuted)
        }
        voiceRuntime.onError = { message ->
            // Lỗi thật của dịch vụ nhận giọng nói: dừng phiên nói chuyện, cài đặt Mic giữ nguyên.
            logVoice("Lỗi nhận giọng: $message")
            coreAi.finish(PetCoreAiOrchestrator.Task.VOICE_CAPTURE)
            // A recognizer error belongs to Mic only; an independent TTS reply
            // retains its speech owner until Voice is turned off or TTS finishes.
            voiceStatus = message
            showNotice(AppIcon.VOICE, message, PetMuted)
        }
        voiceRuntime.onMicFreed = {
            // 21/12/2026: ứng dụng khác vừa nhả mic. Không tự nghe (Mic bấm giữ), chỉ báo để người dùng chạm Mic.
            logVoice("Mic đã rảnh")
            if (appForeground) showNotice(AppIcon.VOICE, currentLanguagePack.value.text("Mic rảnh rồi, chạm Mic để nói với Pet"), PetGreen)
        }
        voiceRuntime.onRecognizedText = { text ->
            if (micOn && kittyAtHome()) {
                // 26/12/2026: bộ não Kitty (bản iPhone) nghe trước, để "tớ thích ăn cá" là điều Kitty nhớ chứ không phải lệnh Cho ăn.
                logVoice("Nghe được: \"${text.take(30)}\"")
                if (kittyHandle(text)) {
                    true
                } else false
            } else false
        }
        voiceRuntime.onCommand = command@{ intent ->
            logVoice("Nghe được lệnh: ${intent.actionId}")
            if (!micOn || !appForeground) return@command
            val action = when (intent.actionId) {
                "PET" -> PetAction.PET
                "TICKLE" -> PetAction.TICKLE
                "TEASE" -> PetAction.TEASE
                "PLAY" -> PetAction.PLAY
                "FEED" -> PetAction.FEED
                "WAKE" -> PetAction.WAKE
                "REST" -> PetAction.REST
                else -> null
            }
            if (action != null) {
                when (action) {
                    PetAction.PET -> if (homeBehavior.animation == PetAnimation.SLEEP || state.mode == PetMode.OFF) wakePet(speak = true, source = PetCoreAiOrchestrator.Source.VOICE) else react(PetAction.PET, "♡", "Mèo rất thích được Sen vuốt ve", source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.TICKLE -> react(PetAction.TICKLE, "😂", "Á, nhột quá!", R.raw.pet_laugh, true, source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.TEASE -> react(PetAction.TEASE, "😝", "Mèo bị Sen trêu rồi", source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.PLAY -> react(PetAction.PLAY, "✦", "Mèo chơi cùng Sen nào", source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.FEED -> react(PetAction.FEED, "♡", "Mèo vừa được Sen cho ăn", source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.WAKE -> wakePet(source = PetCoreAiOrchestrator.Source.VOICE)
                    PetAction.REST -> restPet(source = PetCoreAiOrchestrator.Source.VOICE)
                }
            }
        }
        voiceRuntime.onUnrecognized = unrecognized@{ transcript ->
            logVoice("Nghe được: \"${transcript.take(30)}\"")
            if (!micOn || !appForeground) return@unrecognized
            voiceTranscript = transcript
            run {
                val decision = coreAi.dispatch(
                    PetCoreAiOrchestrator.Request(
                        source = PetCoreAiOrchestrator.Source.VOICE,
                        text = transcript,
                        explicitCloudRequest = false,
                    ),
                )
                when (decision.route) {
                    PetCoreAiOrchestrator.Route.LOCAL_DIALOGUE -> {
                        val answer = decision.localReply.orEmpty()
                        Log.d("VoiceRuntime", "VoiceMetrics stage=local_reply readyAtMs=${SystemClock.elapsedRealtime()} route=local")
                        // 21/12/2026: câu trả lời dài thì Pet mở đầu bằng một câu "giải thích" và làm động tác Ngẫm nghĩ.
                        val lead = com.pyincc.pet.petlife.PetThinkingLines.lead(true, answer, currentPetName.value, currentUiLanguage.value)
                        val reply = if (lead == null) answer else "$lead $answer"
                        petReply = reply
                        voiceStatus = "Pet trả lời · PyinccCore AI"
                        if (page == AppPage.HOME && petPresence == PetPresence.HOME) {
                            applyHomeBehavior(
                                homeBehaviorController.interact(
                                    localDialogue.gesture(transcript) ?: if (lead != null) PetAnimation.THINKING else PetAnimation.LISTENING,
                                    homeNow(),
                                    text = null,
                                    audible = false,
                                ),
                            )
                        }
                        replyInConversation(reply)
                    }
                    PetCoreAiOrchestrator.Route.CLOUD_AI -> {
                        // 23/12/2026: câu có sẵn không trả lời được thì hỏi Gemini (miễn phí, giới hạn 50 câu/ngày); Pet ngẫm
                        // nghĩ trong lúc chờ. Gemini không trả lời được thì Pet nói câu offline như cũ.
                        voiceStatus = "Pet đang suy nghĩ · Gemini"
                        if (page == AppPage.HOME && petPresence == PetPresence.HOME) {
                            applyHomeBehavior(homeBehaviorController.interact(PetAnimation.THINKING, homeNow(), text = null, audible = false))
                        }
                        uiScope.launch {
                            val cloud = com.pyincc.pet.ai.PetCloudAi.ask(transcript, currentPetName.value)
                            coreAi.finish(PetCoreAiOrchestrator.Task.CLOUD_AI)
                            val reply = cloud ?: localDialogue.fallback(transcript)
                            petReply = reply
                            voiceStatus = if (cloud != null) "Pet trả lời · Gemini" else "Pet đang suy nghĩ · thử hỏi ngắn hơn"
                            replyInConversation(reply)
                        }
                    }
                    else -> {
                        val answer = localDialogue.fallback(transcript)
                        // 21/12/2026: Pet chưa biết thì nói câu "đang suy nghĩ" trước, kèm động tác Ngẫm nghĩ.
                        val lead = com.pyincc.pet.petlife.PetThinkingLines.lead(false, answer, currentPetName.value, currentUiLanguage.value)
                        val reply = if (lead == null) answer else "$lead $answer"
                        petReply = reply
                        voiceStatus = "Pet đang suy nghĩ · thử hỏi ngắn hơn"
                        if (page == AppPage.HOME && petPresence == PetPresence.HOME) {
                            applyHomeBehavior(
                                homeBehaviorController.interact(
                                    PetAnimation.THINKING,
                                    homeNow(),
                                    text = null,
                                    audible = false,
                                ),
                            )
                        }
                        replyInConversation(reply)
                    }
                }
            }
        }
        onDispose { voiceRuntime.release() }
    }

    LaunchedEffect(page) {
        // Đổi trang thì lượt nghe đang chạy dừng lại.
        if (voiceListening) stopConversation()
    }

    CompositionLocalProvider(LocalUiLanguagePack provides languagePack) {
    MaterialTheme(colorScheme = lightColorScheme(
        primary = PetLavenderStrong, onPrimary = Color.White,
        primaryContainer = PetLavender, onPrimaryContainer = PetInk,
        background = PetCream, onBackground = PetInk,
        surface = PetCream, onSurface = PetInk,
        surfaceVariant = PetSoft, onSurfaceVariant = PetMuted,
        outline = PetMuted,
    )) {
        Surface(Modifier.fillMaxSize(), color = PetCream) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                var largestHeight by remember(maxWidth) { mutableStateOf(maxHeight) }
                SideEffect { if (maxHeight > largestHeight) largestHeight = maxHeight }
                val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0 ||
                    largestHeight - maxHeight > 112.dp
            // Nút Back của máy ở Cài đặt về Home, không thoát app.
            androidx.activity.compose.BackHandler(enabled = page != AppPage.HOME) { openPage(AppPage.HOME) }
            Scaffold(
                containerColor = PetCream,
                topBar = {
                    if (page != AppPage.HOME) {
                        Row(
                            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // Bản 1 chỉ Home (31/12/2026): trang Cài đặt có nút về Home ở góc trái.
                            val backHomeLabel = uiText("Về Home")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(CircleShape)
                                    .semantics { contentDescription = backHomeLabel }
                                    .testTag("pet_nav_back_home").clickable { openPage(AppPage.HOME) },
                                    contentAlignment = Alignment.Center) { NavMenuIcon(AppIcon.HOME, true) }
                                Spacer(Modifier.width(8.dp))
                                Image(painterResource(R.drawable.pyincc_launcher), "PYINCC", Modifier.size(48.dp), contentScale = ContentScale.Fit)
                            }
                            if (page != AppPage.SETTINGS) OriginalIconButton(R.drawable.pyincc_setting_round, uiText("Settings"),
                                onClick = { openPage(AppPage.SETTINGS) }, modifier = Modifier.testTag("pet_nav_Settings"), size = 44.dp)
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.fillMaxSize()) {
                    when (page) {
                        AppPage.HOME -> HomeScreen(
                            petName = effectivePetName,
                            micOn = micOn,
                            // Pet nói đến đâu chữ hiện đến đó; không đọc thì hiện cả câu.
                            replyText = com.pyincc.pet.voice.SpokenTextReveal.visible(
                                petReply, mouthSpeechState == MouthSpeechState.SPEAKING, speechRangeEnd, speechRevealElapsedMs),
                            talkLog = talkLog, petReplyFull = petReply,
                            homePet = homePet,
                            homePetQuality = homePetQuality,
                            homePetKeeper = homePetKeeper,
                            onHomePet = { choice ->
                                homePet = choice
                                localPreferences.saveHomePet(choice)
                            },
                            roomTheme = roomTheme,
                            onRoomTheme = { theme ->
                                roomTheme = theme
                                localPreferences.saveHomeRoomTheme(theme.name)
                            },
                            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                            petAnimation = petAnimation, interactionVersion = interactionVersion,
                            mouthSpeechState = mouthSpeechState, petPresence = petPresence,
                            ownedDecor = ownedDecor,
                            roomDecor = com.pyincc.pet.render3d.Room3dDecor.shown(hiddenRoomDecor).toSet(),
                            onToggleRoomDecor = { item ->
                                hiddenRoomDecor = if (item.id in hiddenRoomDecor) hiddenRoomDecor - item.id else hiddenRoomDecor + item.id
                                localPreferences.saveHiddenRoomDecor(hiddenRoomDecor)
                            },
                            onSendText = sendText@{ input ->
                                talkLog = com.pyincc.pet.voice.TalkLines.push(talkLog, com.pyincc.pet.voice.TalkLines.Speaker.USER, input)
                                // 26/12/2026: bộ não Kitty (bản iPhone) trả lời trước; không nhận thì PyinccCore AI trả lời như cũ.
                                if (kittyHandle(input, fromVoice = false)) return@sendText
                                val localReply = localDialogue.reply(input)
                                val answer = localReply ?: localDialogue.fallback(input)
                                // 21/12/2026: chưa biết thì "đang suy nghĩ", trả lời dài thì "giải thích", kèm động tác Ngẫm nghĩ.
                                val lead = com.pyincc.pet.petlife.PetThinkingLines.lead(localReply != null, answer, effectivePetName, uiLanguage)
                                petReply = if (lead == null) answer else "$lead $answer"
                                applyHomeBehavior(homeBehaviorController.interact(
                                    animation = localDialogue.gesture(input) ?: if (lead != null) PetAnimation.THINKING else PetAnimation.LISTENING,
                                    now = homeNow(), text = null, audible = false,
                                ))
                                if (voiceOn) speakImmediateLocal(petReply)
                            },
                            // Đóng chat: quay lại nói bằng giọng, nút Mic hiện lại.
                            onCloseChat = { petReply = ""; if (!micOn) toggleMic() },
                            onPetTap = {
                                // 21/12/2026: chạm cắt câu và động tác đang chạy, Pet phản ứng ngay (không xếp hàng).
                                // Chạm Pet: mỗi động tác kèm một câu nói (có giọng nếu Voice bật).
                                if (homeBehavior.animation == PetAnimation.SLEEP || state.mode == PetMode.OFF) {
                                    // Hợp đồng: chạm lúc Pet ngủ chỉ đánh thức, không nói.
                                    wakePet(speak = false)
                                } else {
                                    val line = touchVoice.lineFor(PetAction.PET, effectivePetName, System.currentTimeMillis())
                                    pauseListeningForTouchLine(line)
                                    react(PetAction.PET, "♡", line ?: "", speak = line != null, animationOverride = touchGesture.next())
                                }
                            },
                            onPetLongPress = {
                                // 26/12/2026 (giống iPhone 0.5.6): giữ lâu là cù, Kitty cười nhột.
                                kittyLastUserAt = System.currentTimeMillis()
                                if (voiceListening) voiceRuntime.stopListening()
                                kittyBeat(kittyTouch.longPress(effectivePetName))
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                playOneShot(context, R.raw.pet_laugh)
                            },
                            onPetTappedAt = { height -> kittyTap(height) },
                            wear = com.pyincc.pet.voice.KittyWear.decode(petWear),
                            onWear = { item, on -> kittySetWear(item, on) },
                            bodyActionInProgress = homeBehavior.actionInProgress,
                            homeSessionToken = homeBehavior.sessionToken,
                            onPetPresented = { sessionToken ->
                                com.pyincc.pet.diagnostics.CrashReport.mark("home_scene_ready")
                                applyHomeBehavior(homeBehaviorController.homeSceneReady(sessionToken, homeNow(), voiceOn) { kittyOpeningGreeting() })
                                com.pyincc.pet.diagnostics.CrashReport.mark("home_opening_group")
                            },
                            onBodyActionFinished = { version ->
                                applyHomeBehavior(homeBehaviorController.bodyActionFinished(version, homeNow()))
                            },
                            onOpenPage = { page = it },
                            onOpenSettings = { openPage(AppPage.SETTINGS) },
                            // 22/12/2026: nút Outhome trên Home dùng chung công tắc Pet ngoài Home trong Settings.
                            outhomeOn = petPresence == PetPresence.OUTSIDE || pendingOutsideRequest,
                            onOuthome = ::togglePetPresence,
                            homeNotice = if (voiceListening) voiceStatus else transientNotice?.text.orEmpty(),
                            micListening = voiceListening,
                            onMicPress = { onHomeMicPress() },
                            onMicRelease = ::onHomeMicRelease,
                            voiceOn = voiceOn,
                            onVoiceToggle = ::toggleVoice,
                            onChatMode = { if (micOn) toggleMic() },
                            onVoiceMode = { if (!micOn) toggleMic() },
                        )
                        AppPage.SETTINGS -> SettingsScreen(Modifier.padding(padding), voiceOn, ::toggleVoice, petPresence, pendingOutsideRequest, ::togglePetPresence, petName,
                                    uiLanguage = uiLanguage,
                                    onLanguageChange = { selected ->
                                        if (selected != uiLanguage) {
                                            // Quyết định 08/12 (thay hợp đồng 25/10): đổi ngôn ngữ chỉ dừng lượt đang nghe/đọc.
                                            // Công tắc Mic giữ như người dùng đã đặt; lần chạm Mic sau nghe bằng ngôn ngữ mới.
                                            stopConversation()
                                            pendingMicStart = false
                                            voiceTranscript = ""
                                            voiceStatus = selected.nativeName
                                            voiceRuntime.setLanguage(selected)
                                            uiLanguage = selected
                                            localPreferences.saveUiLanguage(selected)
                                        }
                                    },
                                    micStatus = (voiceRuntime.microphoneProblem() ?: "Quyền Mic đã cấp") + " · " + voiceRuntime.recognitionServiceStatus(),
                                    onOpenStore = { page = AppPage.STORE },
                                    highGraphicsCapable = highGraphicsCapable,
                                    highGraphics = highGraphics,
                                    onHighGraphicsToggle = {
                                        highGraphics = !highGraphics
                                        localPreferences.saveHighGraphics(highGraphics)
                                    },
                                    onRecognitionSettings = { openDeviceSpeechSettings(Settings.ACTION_VOICE_INPUT_SETTINGS) },
                                    onTtsData = { openDeviceSpeechSettings("com.android.settings.TTS_SETTINGS") },
                                    ttsStatus = if (voiceOn) ttsIssue else null,
                                    voiceLog = remember(voiceLogVersion) { voiceTurnLog.lines() },
                                    kittyAddress = kittyAddress,
                                    kittyMemory = kittyMemory,
                                    kittyDataVersion = kittyDataVersion,
                                    kittyAutoPlay = kittyAutoPlay,
                                    onKittyAutoPlay = { kittyAutoPlay = !kittyAutoPlay; localPreferences.saveAutoPlay(kittyAutoPlay) },
                                    onKittyChanged = { kittyDataVersion++ },
                                    onAppPermissions = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:" + context.packageName)))
                                        }.onFailure { showNotice(AppIcon.SETTINGS, "Không mở được trang quyền của Android", PetMuted) }
                                    }) { value ->
                            petName = com.pyincc.pet.core.PetNamePolicy.input(value)
                            localPreferences.savePetName(com.pyincc.pet.core.PetNamePolicy.effective(value))
                        }
                        AppPage.STORE -> if (com.pyincc.pet.core.FeatureFlags.STORE_VISIBLE) StoreScreen(Modifier.padding(padding), ownedDecor)
                            else LaunchedEffect(Unit) { page = AppPage.HOME }
                    }

                    transientNotice?.takeIf { page != AppPage.HOME }?.let { notice ->
                        Box(Modifier.fillMaxSize().padding(padding)) {
                            TransientNoticeBanner(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 14.dp)
                                    .padding(bottom = 4.dp),
                                notice,
                            )
                        }
                    }

                }
            }
            }
        }
        if (showInitialMicSetup) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(uiText("Thiết lập Microphone")) },
                text = { Text(uiText("Pet ưu tiên nhận giọng nói trên máy. Nếu máy chưa có tiếng Việt offline, dịch vụ nhận dạng Android có thể cần mạng. Pet chỉ nghe khi bạn bấm giữ nút Mic; buông tay là Mic tắt.")) },
                confirmButton = {
                    Button(onClick = {
                        showInitialMicSetup = false
                        localPreferences.markInitialMicrophonePermissionAsked()
                        micOn = true
                        localPreferences.saveMicSetting(true)
                        // Chỉ xin quyền; Pet nghe khi người dùng bấm giữ nút Mic (không tự nghe).
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            showNotice(AppIcon.VOICE, "Bấm giữ nút Mic để nói", PetGreen)
                        } else {
                            initialMicPermissionPending = true
                            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }, modifier = Modifier.testTag("initial_mic_allow")) { Text(uiText("Cho phép dùng Mic")) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showInitialMicSetup = false
                        localPreferences.markInitialMicrophonePermissionAsked()
                        pendingMicStart = false
                        voiceStatus = "Bấm giữ nút Mic khi muốn nói"
                    }, modifier = Modifier.testTag("initial_mic_later")) { Text(uiText("Để sau")) }
                },
                modifier = Modifier.testTag("initial_mic_setup"),
            )
        }
    }
    }
}

@Composable
private fun HomeScreen(
    petName: String,
    micOn: Boolean,
    replyText: String,
    /** 2 dòng nói chuyện (TalkLines); câu Pet đang nói lấy chữ hiện dần [replyText] nếu đúng là câu đó. */
    talkLog: List<com.pyincc.pet.voice.TalkLines.Line> = emptyList(),
    petReplyFull: String = "",
    roomTheme: com.pyincc.pet.render3d.HomeRoomTheme = com.pyincc.pet.render3d.HomeRoomTheme.DEFAULT,
    onRoomTheme: (com.pyincc.pet.render3d.HomeRoomTheme) -> Unit = {},
    homePet: com.pyincc.pet.render3d.PetModels.Choice = com.pyincc.pet.render3d.PetModels.DEFAULT,
    homePetQuality: com.pyincc.pet.render3d.PetRenderQuality = com.pyincc.pet.render3d.PetRenderQuality.STANDARD,
    homePetKeeper: com.pyincc.pet.render3d.PetWebViewKeeper? = null,
    onHomePet: (com.pyincc.pet.render3d.PetModels.Choice) -> Unit = {},
    modifier: Modifier,
    petAnimation: PetAnimation,
    interactionVersion: Int,
    mouthSpeechState: MouthSpeechState,
    petPresence: PetPresence,
    ownedDecor: Set<RoomDecor>,
    /** 28/12/2026: phụ kiện phòng 3D đang hiện và cách bật/tắt (hộp Trang trí). */
    roomDecor: Set<com.pyincc.pet.render3d.Room3dDecor> = com.pyincc.pet.render3d.Room3dDecor.values().toSet(),
    onToggleRoomDecor: (com.pyincc.pet.render3d.Room3dDecor) -> Unit = {},
    onSendText: (String) -> Unit,
    onCloseChat: () -> Unit,
    onPetTap: () -> Unit,
    onPetLongPress: () -> Unit,
    bodyActionInProgress: Boolean,
    homeSessionToken: Int,
    onPetPresented: (Int) -> Unit,
    onBodyActionFinished: (Int) -> Unit,
    onOpenPage: (AppPage) -> Unit,
    onOpenSettings: () -> Unit = { onOpenPage(AppPage.SETTINGS) },
    outhomeOn: Boolean = false,
    onOuthome: () -> Unit = {},
    homeNotice: String,
    micListening: Boolean,
    onMicPress: () -> Unit = {},
    onMicRelease: () -> Unit = {},
    voiceOn: Boolean = true,
    onVoiceToggle: () -> Unit = {},
    onChatMode: () -> Unit = {},
    onVoiceMode: () -> Unit = {},
    /** 26/12/2026: đồ mèo đang mặc (giống iPhone 0.5.6), đổi miễn phí trong Store. */
    wear: Set<com.pyincc.pet.voice.KittyWear> = emptySet(),
    onWear: (com.pyincc.pet.voice.KittyWear?, Boolean) -> Unit = { _, _ -> },
    /** Chạm Pet kèm độ cao chỗ chạm (0 = chân, 1 = đỉnh đầu); null thì dùng [onPetTap]. */
    onPetTappedAt: ((Double?) -> Unit)? = null,
) {
    var decorOpen by remember { mutableStateOf(false) }
    val shownName = petName.trim().ifBlank { "Kitty béo" }
    val userLabel = uiText("Bạn nói")
    fun talkText(line: com.pyincc.pet.voice.TalkLines.Line?, text: String = line?.text.orEmpty()): String = when {
        line == null || text.isBlank() -> ""
        line.speaker == com.pyincc.pet.voice.TalkLines.Speaker.USER -> "$userLabel: $text"
        else -> "$shownName: $text"
    }
    val currentLine = com.pyincc.pet.voice.TalkLines.current(talkLog)
    val currentIsPet = currentLine?.speaker == com.pyincc.pet.voice.TalkLines.Speaker.PET
    PetHomeLayout(
        petName = petName,
        micOn = micOn,
        micListening = micListening,
        onMicPress = onMicPress,
        onMicRelease = onMicRelease,
        voiceOn = voiceOn,
        onVoiceToggle = onVoiceToggle,
        onChatMode = onChatMode,
        onVoiceMode = onVoiceMode,
        modifier = modifier,
        roomIcons = roomTheme.name.lowercase(),
        onDecor = { decorOpen = true },
        onSettings = onOpenSettings,
        outhomeOn = outhomeOn,
        onOuthome = onOuthome,
        onSendText = onSendText,
        onCloseChat = onCloseChat,
        noticeText = homeNotice,
        replyText = replyText,
        talkHistory = talkText(com.pyincc.pet.voice.TalkLines.history(talkLog)),
        talkCurrent = if (currentIsPet && currentLine?.text == petReplyFull.trim()) talkText(currentLine, replyText) else talkText(currentLine),
        talkCurrentIsPet = currentIsPet,
        room = {
            com.pyincc.pet.render3d.HomeRoomStage {
                RoomBackdrop(theme = roomTheme)
                if (PetPresenceRenderPolicy.plan(petPresence).showRoomPet) {
                    WebViewPet(
                        animation = petAnimation, interactionVersion = interactionVersion,
                        surface = "home",
                        mouthSpeechState = mouthSpeechState,
                        modifier = Modifier.fillMaxSize().testTag("home_pet_renderer"),
                        onPetTapped = onPetTap, onPetLongPressed = onPetLongPress,
                        onPetTappedAt = onPetTappedAt,
                        // 28/12/2026: phòng 3D vẽ sau Pet, cùng góc nhìn; ảnh phòng 2D phía dưới chỉ còn để dự phòng.
                        // 01/01/2027: chỉ bản 6 GB, và chỉ Phòng mèo hồng, vẽ phòng 3D thật; phòng khác dùng ảnh.
                        room3d = com.pyincc.pet.render3d.Room3dDecor.room3dId(storeOffer.room3d, roomTheme),
                        roomDecor = com.pyincc.pet.render3d.Room3dDecor.ids(roomDecor),
                        wear = com.pyincc.pet.voice.KittyWear.values().filter { it in wear }.map { it.id },
                        roam = true,
                        // Hợp đồng: chạm, kéo và pinch zoom Pet. Giới hạn góc/khoảng cách nằm ở webpet/index.html
                        // để Pet không bị xoay ra sau lưng hay zoom trôi khỏi phòng.
                        allowInspection = true,
                        bodyActionInProgress = bodyActionInProgress,
                        presentationSessionToken = homeSessionToken,
                        onPresented = onPetPresented,
                        onBodyActionFinished = onBodyActionFinished,
                        petId = homePet.petId,
                        skin = homePet.skin,
                        quality = homePetQuality,
                        keeper = homePetKeeper,
                        labels = com.pyincc.pet.render3d.PetFrameLabels(
                            loading = uiText("Đang tải Pet local…"),
                            retry = uiText("Thử lại"),
                            noWebView = uiText("Không khởi tạo được Android System WebView."),
                            tooSlow = uiText("Pet 3D tải quá lâu. Nhấn Thử lại để tải lại Pet local."),
                        ),
                    )
                }
            }
        },
    )
    if (decorOpen) AlertDialog(
        onDismissRequest = { decorOpen = false },
        // 22/12/2026: icon Store ở Home mở hộp này; đồ trang trí miễn phí cho mọi người.
        title = { Text(uiText("Store · Trang trí")) },
        text = {
            // 01/01/2027 Version 1 bước V5 (chủ dự án 31/12: "build một Store dùng menu icon Store nổi tại home";
            // "Store chỉ có một background, và phụ kiện"; "Ram 3Gb 1 pet 1 background mặc định và 1 background khách có sẵn
            // trong Store"): Store chia 3 trang Phòng, Trang trí, Phụ kiện; nội dung theo [StoreOffer] của bản máy.
            // Mọi thứ miễn phí ("decor phòng sẽ được thay đổi free").
            val offer = storeOffer
            val pages = com.pyincc.pet.store.StoreOffer.Page.values()
                .filter { it != com.pyincc.pet.store.StoreOffer.Page.ACCESSORY || offer.accessories }
            var storePage by remember { mutableStateOf(com.pyincc.pet.store.StoreOffer.Page.ROOM) }
            // 28/12/2026: hộp dài (phụ kiện phòng 3D ở bản 6 GB) nên cuộn được.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("home_store_tabs"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pages.forEach { tab ->
                        val on = tab == storePage
                        OutlinedButton(onClick = { storePage = tab },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) PetLavender else Color.Transparent),
                            modifier = Modifier.semantics { selected = on }.testTag("home_store_tab_" + tab.name.lowercase())) {
                            Text(uiText(tab.title))
                        }
                    }
                }
                when (storePage) {
                    com.pyincc.pet.store.StoreOffer.Page.ROOM -> {
                        // Chỉ hiện phòng bản máy này có: bản 3 GB là Phòng Tết (mặc định) và Phòng ngủ xanh bạc hà.
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("home_decor_room_theme"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.pyincc.pet.render3d.HomeRoomTheme.values().filter { offer.offersRoom(it.name) }.forEach { theme ->
                                val picked = theme == roomTheme
                                OutlinedButton(onClick = { onRoomTheme(theme) },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (picked) PetLavender else Color.Transparent),
                                    modifier = Modifier.semantics { selected = picked }
                                        .testTag("home_decor_room_" + theme.name.lowercase())) {
                                    Text((if (picked) "✓ " else "") + uiText(theme.title))
                                }
                            }
                        }
                        // 18/12/2026 (Bước 2): chọn Pet, miễn phí. Bản 3 GB chỉ có Mèo Cam nên không hiện phần này.
                        if (offer.showPetPicker) {
                            Text(uiText("Pet ở Home"), fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("home_decor_pet"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                com.pyincc.pet.render3d.PetModels.choices.filter { offer.offersPet(it.first.key) }.forEach { (choice, label) ->
                                    val picked = choice == homePet
                                    OutlinedButton(onClick = { onHomePet(choice) },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = if (picked) PetLavender else Color.Transparent),
                                        modifier = Modifier.semantics { selected = picked }
                                            .testTag("home_decor_pet_" + choice.petId + "_" + choice.skin)) {
                                        Text((if (picked) "✓ " else "") + uiText(label))
                                    }
                                }
                            }
                        }
                    }
                    com.pyincc.pet.store.StoreOffer.Page.DECOR -> {
                        // 28/12/2026: bỏ bộ Noel đặt trong phòng (như iPhone 0.5.7); đồ còn lại có sẵn.
                        Column(Modifier.fillMaxWidth().testTag("home_store_decor"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (com.pyincc.pet.render3d.Room3dDecor.usesRoom3d(offer.room3d, roomTheme)) {
                                // 28/12/2026 (chủ dự án: "không gian Home đẹp nhe 3D có thể gắn các phụ kiện"); 01/01/2027 chỉ
                                // bản 6 GB ("6GB sẽ dùng background 3D thât"): phòng mèo hồng 3D, mỗi phụ kiện bật/tắt, miễn phí.
                                Text(uiText("Phụ kiện phòng"), fontWeight = FontWeight.Bold)
                                Text(uiText("Bật món nào thì món đó hiện trong phòng."), color = PetMuted)
                                Column(Modifier.fillMaxWidth().testTag("home_decor_room3d"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    com.pyincc.pet.render3d.Room3dDecor.values().forEach { item ->
                                        Row(Modifier.fillMaxWidth().testTag("home_decor_room3d_" + item.id), verticalAlignment = Alignment.CenterVertically) {
                                            Text(uiText(item.title), modifier = Modifier.weight(1f))
                                            androidx.compose.material3.Switch(checked = item in roomDecor, onCheckedChange = { onToggleRoomDecor(item) })
                                        }
                                    }
                                }
                            } else {
                                ownedDecor.forEach { Text("• ${uiText(it.title)} (${uiText("Có sẵn")})") }
                                if (ownedDecor.isEmpty()) Text(uiText("Chưa có vật dụng."))
                            }
                        }
                    }
                    com.pyincc.pet.store.StoreOffer.Page.ACCESSORY -> {
                        // 26/12/2026 (giống iPhone 0.5.6): đồ cho mèo miễn phí, mặc định không mặc gì.
                        Column(Modifier.fillMaxWidth().testTag("home_store_wear"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            com.pyincc.pet.voice.KittyWear.values().forEach { item ->
                                val on = item in wear
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(uiText(item.title))
                                    OutlinedButton(onClick = { onWear(item, !on) },
                                        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (on) PetLavender else Color.Transparent),
                                        modifier = Modifier.semantics { selected = on }.testTag("home_store_wear_" + item.id)) {
                                        Text(uiText(if (on) "Cởi" else "Dùng"))
                                    }
                                }
                            }
                            if (wear.isNotEmpty()) TextButton(onClick = { onWear(null, false) }, modifier = Modifier.testTag("home_store_wear_off")) {
                                Text(uiText("Cởi hết"))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { decorOpen = false }, modifier = Modifier.testTag("home_decor_close")) { Text(uiText("Đóng")) } },
        dismissButton = if (com.pyincc.pet.core.FeatureFlags.STORE_VISIBLE) {
            { TextButton(onClick = { decorOpen = false; onOpenPage(AppPage.STORE) },
                modifier = Modifier.testTag("home_decor_store")) { Text("Pet Shop") } }
        } else null,
        modifier = Modifier.testTag("home_decor_box"),
    )
}



@Composable
private fun SettingsScreen(
    modifier: Modifier,
    voiceOn: Boolean,
    onVoiceToggle: () -> Unit,
    petPresence: PetPresence,
    pendingOutsideRequest: Boolean,
    onPetPresenceToggle: () -> Unit,
    petName: String,
    uiLanguage: UiLanguage,
    onLanguageChange: (UiLanguage) -> Unit,
    micStatus: String = "",
    onOpenStore: () -> Unit = {},
    highGraphicsCapable: Boolean = false,
    highGraphics: Boolean = true,
    onHighGraphicsToggle: () -> Unit = {},
    onAppPermissions: () -> Unit = {},
    onRecognitionSettings: () -> Unit = {},
    onTtsData: () -> Unit = {},
    ttsStatus: String? = null,
    voiceLog: List<String> = emptyList(),
    kittyAddress: com.pyincc.pet.petlife.KittyAddress? = null,
    kittyMemory: com.pyincc.pet.learning.KittyMemory? = null,
    kittyDataVersion: Int = 0,
    kittyAutoPlay: Boolean = true,
    onKittyAutoPlay: () -> Unit = {},
    onKittyChanged: () -> Unit = {},
    onPetNameChange: (String) -> Unit,
) {
    // 14/12/2026 (chủ dự án: Settings "không theo bố cục quy trình nào"): xếp theo thứ tự dùng.
    // 1 Pet → 2 Giọng nói & Mic → 3 Ngôn ngữ → 4 Thông tin. Mỗi nhóm một thẻ, cùng một kiểu tiêu đề.
    LazyColumn(modifier.fillMaxSize().testTag("settings_list"), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenHeader("Cài đặt chung", "⚙", null) }
        item {
            SettingsGroup(Icons.Default.Pets, "Pet", "Tên Pet và Pet ngoài Home") {
                OutlinedTextField(
                    value = petName,
                    onValueChange = onPetNameChange,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pet_name_input"),
                    label = { Text(uiText("Tên Pet")) },
                )
                Text(uiText("Tên mặc định: Kitty béo. Tên này được dùng ở tiêu đề Home và lời thoại.") + " (${petName.length}/${com.pyincc.pet.core.PetNamePolicy.MAX_CHARS})", color = PetMuted, fontSize = 11.sp)
                SettingSwitchRow(
                    title = "Pet ngoài Home",
                    subtitle = when {
                        petPresence == PetPresence.OUTSIDE -> "Đang bật · Pet đang ở ngoài app; 10 phút không chạm thì ngủ, ngủ 5 phút thì về Home"
                        pendingOutsideRequest -> "Đang chờ quyền hiển thị trên ứng dụng khác"
                        else -> "Đang tắt · Pet chỉ ở trong Home"
                    },
                    checked = petPresence == PetPresence.OUTSIDE || pendingOutsideRequest,
                    onToggle = onPetPresenceToggle, tag = "pet_presence_toggle",
                )
                // Bước 6b (21/12/2026): máy mạnh tự bật đồ họa đẹp; máy 4 GB giữ mức chuẩn cho mượt.
                if (highGraphicsCapable) SettingSwitchRow(
                    title = "Đồ họa đẹp",
                    subtitle = if (highGraphics) "Đang bật · bóng mềm dưới chân Pet, nét theo màn hình"
                        else "Đang tắt · mức chuẩn, nhẹ máy hơn",
                    checked = highGraphics, onToggle = onHighGraphicsToggle, tag = "settings_high_graphics_toggle",
                ) else SettingsInfoRow("Đồ họa đẹp", "Máy này dùng mức chuẩn để Pet chạy mượt")
                if (com.pyincc.pet.core.FeatureFlags.STORE_VISIBLE) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Pet Shop", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(uiText("Store server chưa kết nối; chỉ xem danh mục bản thử."), color = PetMuted, fontSize = 11.sp) }
                    Button(onClick = onOpenStore, modifier = Modifier.testTag("settings_open_store")) { Text(uiText("Mở")) }
                }
            }
        }
        // 26/12/2026 (giống iPhone 0.5.6): cách Kitty gọi bạn, tự chơi, điều Kitty đã học và Kitty lớn lên mỗi ngày.
        if (kittyAddress != null) item {
            val ver = kittyDataVersion
            var call by remember(ver) { mutableStateOf(kittyAddress.call) }
            var ageText by remember(ver) { mutableStateOf(kittyAddress.age?.toString().orEmpty()) }
            var gender by remember(ver) { mutableStateOf(kittyAddress.gender) }
            SettingsGroup(Icons.Default.Pets, "Kitty gọi bạn",
                "Chỉ lưu trên máy này. Kitty dùng cách gọi, giới tính và tuổi để nói chuyện cho hợp. Bạn cũng có thể nói \"gọi tớ là …\".") {
                OutlinedTextField(
                    value = call,
                    onValueChange = { v -> call = v.take(24); kittyAddress.setCall(call); onKittyChanged() },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_kitty_call"),
                    label = { Text(uiText("Kitty gọi bạn là (Boss, Sen, Công chúa…)")) },
                )
                Text(uiText("Bạn là"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("settings_kitty_gender")) {
                    com.pyincc.pet.petlife.KittyAddress.Gender.values().forEach { g ->
                        OutlinedButton(onClick = { gender = g; kittyAddress.setGender(g); onKittyChanged() },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (g == gender) PetLavender else Color.Transparent),
                            modifier = Modifier.semantics { selected = g == gender }) { Text(uiText(g.title), fontSize = 12.sp) }
                    }
                }
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { v ->
                        ageText = v.filter(Char::isDigit).take(3)
                        kittyAddress.setAge(ageText.toIntOrNull()?.coerceIn(0, 110)?.takeIf { it > 0 }); onKittyChanged()
                    },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("settings_kitty_age"),
                    label = { Text(uiText("Tuổi")) },
                    placeholder = { Text(uiText("chưa nói")) },
                )
                SettingSwitchRow(
                    title = "Pet tự chơi khi rảnh",
                    subtitle = if (kittyAutoPlay) "Đang bật · lâu không ai chơi thì Kitty buồn chán, có nhạc thì nhún theo" else "Đang tắt",
                    checked = kittyAutoPlay, onToggle = onKittyAutoPlay, tag = "settings_kitty_auto_play",
                )
            }
        }
        if (kittyMemory != null) item {
            val ver = kittyDataVersion
            var confirmClear by remember { mutableStateOf(false) }
            val name = petName.trim().ifBlank { "Kitty" }
            val facts = remember(ver) { kittyMemory.allFacts.sortedByDescending { it.updatedDay } }
            SettingsGroup(Icons.Default.Info, "$name đã học (lưu trên máy)",
                "Chỉ lưu trên máy này, không gửi đi, không sao lưu. Kitty không ghi mật khẩu, mã OTP hay số tài khoản.") {
                if (kittyMemory.isEmpty) Text(uiText("$name chưa học được gì. Bạn kể \"tên tớ là …\", \"gọi tớ là …\", \"tớ thích …\" hoặc \"nhớ giúp tớ …\" nhé."),
                    color = PetMuted, fontSize = 11.sp)
                facts.forEach { fact ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(uiText(when (fact.kind) {
                                com.pyincc.pet.learning.KittyMemory.Kind.NAME -> "Tên bạn"
                                com.pyincc.pet.learning.KittyMemory.Kind.LIKE -> "Bạn thích"
                                com.pyincc.pet.learning.KittyMemory.Kind.DISLIKE -> "Bạn không thích"
                                com.pyincc.pet.learning.KittyMemory.Kind.BIRTHDAY -> "Sinh nhật"
                                com.pyincc.pet.learning.KittyMemory.Kind.NOTE -> "Bạn nhờ nhớ"
                            }), color = PetMuted, fontSize = 11.sp)
                            Text(fact.value, fontSize = 13.sp)
                        }
                        if (fact.count > 1) Text("nhắc ${fact.count} lần", color = PetMuted, fontSize = 10.sp)
                        TextButton(onClick = { kittyMemory.forget(fact); onKittyChanged() }) { Text("✕") }
                    }
                }
                if (!kittyMemory.isEmpty) TextButton(onClick = { confirmClear = true }, modifier = Modifier.testTag("settings_kitty_clear")) {
                    Text(uiText("Xoá hết điều Kitty đã học"), color = Color(0xFFC62828))
                }
                if (confirmClear) AlertDialog(
                    onDismissRequest = { confirmClear = false },
                    title = { Text("Xoá hết điều $name đã học về bạn?") },
                    confirmButton = { TextButton(onClick = { confirmClear = false; kittyMemory.clearAll(); onKittyChanged() }) {
                        Text(uiText("Xoá hết"), color = Color(0xFFC62828)) } },
                    dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(uiText("Huỷ")) } },
                )
            }
        }
        if (kittyMemory != null) item {
            val ver = kittyDataVersion
            val name = petName.trim().ifBlank { "Kitty" }
            val tricks = remember(ver) { kittyMemory.tricks }
            val greeting = remember(ver) { kittyMemory.greeting }
            val skills = remember(ver) { kittyMemory.skillList.filter { it.second > 1 } }
            SettingsGroup(Icons.Default.Pets, "$name lớn lên mỗi ngày",
                "Dạy bằng câu “Khi tớ nói … thì Kitty …” hoặc “Dạy Kitty chào: …”. $name hỏi lại, bạn nói “đúng rồi” thì mới nhớ. " +
                    "Động tác bạn bảo nhiều ngày sẽ lên cấp, từ cấp 3 $name làm thêm một động tác nối tiếp. Tắt app mở lại vẫn nhớ.") {
                SettingsInfoRow("Độ thân", "${kittyMemory.bondName} · ${kittyMemory.daysTogether} ngày chơi cùng")
                if (greeting != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(uiText("Câu chào bạn dạy"), color = PetMuted, fontSize = 11.sp)
                        Text(greeting, fontSize = 13.sp)
                    }
                    TextButton(onClick = { kittyMemory.forgetGreeting(); onKittyChanged() }) { Text("✕") }
                }
                tricks.forEach { trick ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Khi bạn nói “${trick.phrase}”", color = PetMuted, fontSize = 11.sp)
                            Text(listOfNotNull(com.pyincc.pet.petlife.KittyMove.of(trick.action)?.title, trick.line?.let { "nói “$it”" })
                                .joinToString(" và "), fontSize = 13.sp)
                        }
                        Text("cấp ${trick.level}", color = PetMuted, fontSize = 10.sp)
                        TextButton(onClick = { kittyMemory.forgetTrick(trick.trigger); onKittyChanged() }) { Text("✕") }
                    }
                }
                if (skills.isNotEmpty()) Text(skills.joinToString("  ·  ") { "${it.first.title} cấp ${it.second}" }, fontSize = 12.sp)
            }
        }
        // Một chỗ duy nhất cho giọng nói: chỉnh một lần ở đây, áp dụng cho Home, Pet ngoài Home và các lần mở sau.
        item {
            SettingsGroup(Icons.Default.Mic, "Giọng nói & Mic", "Chỉnh một lần, dùng cho mọi trang và các lần mở sau.") {
                SettingSwitchRow(
                    title = "Pet nói thành tiếng",
                    subtitle = if (voiceOn) "Đang bật · âm lượng chỉnh bằng phím âm lượng" else "Đang tắt · Pet chỉ trả lời bằng chữ",
                    checked = voiceOn, onToggle = onVoiceToggle, tag = "settings_voice_toggle",
                    // Cùng biểu tượng Voice với nút nổi cạnh Pet.
                    icon = if (voiceOn) Icons.Default.RecordVoiceOver else Icons.Default.VoiceOverOff,
                )
                // 14/12/2026: bỏ công tắc Microphone. Mic chỉ là nút bấm giữ để nói cạnh Pet; chat bằng chữ thì chạm bàn phím.
                // 26/12/2026 (giống iPhone 0.5.6): chạm Mic để nói chuyện; ô nhắn chữ chỉ hiện khi tắt Pet nói thành tiếng.
                Text(uiText("Chạm Mic để nói chuyện với Kitty; im 5 giây thì Mic tự tắt. Tắt Pet nói thành tiếng thì Home hiện ô nhắn chữ để gõ cho Kitty."), color = PetMuted, fontSize = 11.sp)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PetSoft.copy(alpha = .45f)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(uiText("Giọng đọc của Pet"), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(uiText(ttsStatus ?: "Sẵn sàng trên máy"), color = if (ttsStatus == null) PetGreen else PetInk, fontSize = 12.sp,
                        modifier = Modifier.testTag("settings_tts_status"))
                    if (ttsStatus != null) {
                        Text(uiText("Cách sửa: mở Giọng đọc, chọn engine có giọng ngôn ngữ này, rồi mở lại app."), color = PetMuted, fontSize = 11.sp)
                        Button(onClick = onTtsData, modifier = Modifier.testTag("settings_install_tts")) { Text(uiText("Cài giọng đọc")) }
                    }
                }
                Text(micStatus, color = PetMuted, fontSize = 11.sp)
                // Bước 4 (18/12/2026): nghe luôn dùng phần có sẵn của Android; chỉ hướng dẫn bật gói ngôn ngữ offline của máy.
                Text(uiText("Muốn Mic nghe không cần mạng: chạm Nhận giọng nói, vào Ngôn ngữ hoặc Nhận dạng ngoại tuyến, tải gói ngôn ngữ bạn dùng."),
                    color = PetMuted, fontSize = 11.sp, modifier = Modifier.testTag("settings_offline_speech_help"))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onAppPermissions) { Text(uiText("Quyền ứng dụng"), fontSize = 12.sp) }
                    TextButton(onClick = onRecognitionSettings) { Text(uiText("Nhận giọng nói"), fontSize = 12.sp) }
                    TextButton(onClick = onTtsData) { Text(uiText("Giọng đọc"), fontSize = 12.sp) }
                }
                if (voiceLog.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PetSoft.copy(alpha = .45f)).padding(10.dp)
                        .testTag("settings_voice_log"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(uiText("Nhật ký giọng nói · chụp màn hình gửi khi báo lỗi"), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        voiceLog.forEach { line ->
                            Text(line, color = PetInk, fontSize = 10.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        }
                    }
                }
            }
        }
        item {
            SettingsGroup(Icons.Default.Language, "Ngôn ngữ", "Chữ hiển thị lưu trên máy; đổi được khi không có mạng.") {
                Text(uiText("Mic và Voice dùng ngôn ngữ đã chọn; cần gói giọng offline tương ứng trên máy."), color = PetMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    UiLanguage.entries.forEach { choice ->
                        Button(
                            onClick = { onLanguageChange(choice) },
                            modifier = Modifier.weight(1f).testTag("settings_language_${choice.tag}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (choice == uiLanguage) PetLavenderStrong else PetSoft,
                                contentColor = if (choice == uiLanguage) Color.White else PetInk,
                            ),
                            contentPadding = PaddingValues(horizontal = 3.dp, vertical = 8.dp),
                        ) { Text(choice.nativeName, fontSize = 11.sp, maxLines = 1) }
                    }
                }
            }
        }
        item {
            SettingsGroup(Icons.Default.Info, "Thông tin", "Quyền riêng tư, hoạt động và phiên bản") {
                SettingsInfoRow("Quyền riêng tư", "Lời thoại và bài học xử lý trên máy. Mic ưu tiên nhận giọng trên máy; nếu máy chưa có tiếng Việt offline, dịch vụ Android có thể cần mạng. Giọng đọc chỉ dùng giọng đã cài trên máy.")
                SettingsInfoRow("Hoạt động", "Trong Home, Pet chạy thêm một routine sau 5 phút không tương tác rồi đi ngủ. Giờ ngủ mặc định: 23:00–06:00; chạm thì Pet thức chơi, 5 phút không chạm thì ngủ lại.")
                SettingsInfoRow("Bản chạy thử", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}")
                // 23/12/2026: Gemini qua Firebase. Bản thử hiện mã App Check của máy để chủ dự án thêm vào Firebase (chạm giữ để chép).
                val cloud = com.pyincc.pet.ai.PetCloudAi
                SettingsInfoRow("Gemini", when {
                    !BuildConfig.KITTY_CLOUD_CONFIGURED -> "Chưa bật trong bản này, Pet trả lời offline"
                    else -> "Khi Pet chưa biết câu trả lời · hôm nay ${cloud.usedToday()}/${cloud.dailyLimit} câu"
                })
                cloud.debugToken()?.let { token ->
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text("Mã App Check của máy này (gửi chủ dự án để thêm vào Firebase): $token", color = PetMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit, tag: String,
                             icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, null, tint = PetLavenderStrong, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(uiText(title), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(uiText(subtitle), color = PetMuted, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = { onToggle() }, modifier = Modifier.testTag(tag))
    }
}

/** Một nhóm trong Settings: biểu tượng tròn, tiêu đề, mô tả ngắn, rồi các dòng chỉnh. Mọi nhóm cùng một kiểu. */
@Composable
private fun SettingsGroup(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String,
                          content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(PetSoft), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = PetLavenderStrong, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(uiText(title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(uiText(subtitle), color = PetMuted, fontSize = 11.sp)
                }
            }
            content()
        }
    }
}

@Composable
private fun SettingsInfoRow(title: String, text: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(uiText(title), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(uiText(text), color = PetMuted, fontSize = 11.sp)
    }
}

@Composable
private fun StoreScreen(modifier: Modifier, owned: Set<RoomDecor>) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(uiText("Store"), fontSize = 27.sp, fontWeight = FontWeight.Bold, color = PetInk); Text(uiText("Pet • Egg • Room"), color = PetMuted, fontSize = 12.sp) }
                StatusPill("Chưa mở bán")
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = PetLavender), shape = RoundedCornerShape(26.dp)) {
                Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(58.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) { Text("🥚", fontSize = 30.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text(uiText("AI Pet Egg"), fontWeight = FontWeight.Bold, fontSize = 17.sp); Text(uiText("Egg → Hatch → Pet"), color = PetMuted, fontSize = 11.sp) }
                    StatusPill("PET")
                }
            }
        }
        item { Text(uiText("Store chưa kết nối dịch vụ thanh toán. Bản này không thu tiền hoặc cấp quyền AI."), color = PetMuted, fontSize = 13.sp) }
        item { Text(uiText("Sau khi thanh toán được xác nhận, Egg về HomePet để ấp; tối đa 60 phút sẽ nở. Thời hạn AI chỉ bắt đầu khi kích hoạt thành công."), color = PetMuted, fontSize = 13.sp) }
        item { Text(uiText("Home Decor"), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PetInk) }
        items(RoomDecor.values().toList()) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(PetSoft), contentAlignment = Alignment.Center) { AppMenuIcon(when(item) {
                        RoomDecor.BED -> AppIcon.REST
                        RoomDecor.LAMP -> AppIcon.LAMP
                        RoomDecor.MUSIC -> AppIcon.MUSIC
                        RoomDecor.TV -> AppIcon.TV
                        else -> AppIcon.SHOP
                    }, 24.dp, PetLavenderStrong) }
                    Spacer(Modifier.width(10.dp))
                    // Đồ trang trí phòng miễn phí (17/12/2026), đổi trong hộp Trang trí ở Home.
                    Column(Modifier.weight(1f)) { Text(uiText(item.title), fontWeight = FontWeight.Bold); Text(uiText("Miễn phí · đổi trong hộp Trang trí"), color = PetMuted, fontSize = 11.sp) }
                    StatusPill("Miễn phí")
                }
            }
        }
    }
}

@Composable
private fun ScreenHeader(title: String, icon: String, onOpenPage: ((AppPage) -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(uiText(title), fontSize = 27.sp, fontWeight = FontWeight.Bold, color = PetInk); Text("PYINCC-AIPET", color = PetMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
        Box(Modifier.size(42.dp).clip(CircleShape).background(PetLavender), contentAlignment = Alignment.Center) {
            AppMenuIcon(AppIcon.SETTINGS, 24.dp, PetLavenderStrong)
        }
    }
}


private fun iconForPage(page: AppPage): AppIcon = when (page) {
    AppPage.HOME -> AppIcon.HOME
    AppPage.STORE -> AppIcon.STORE
    AppPage.SETTINGS -> AppIcon.SETTINGS
}

private fun pageLabel(page: AppPage): String = when (page) {
    AppPage.HOME -> "Home"
    AppPage.STORE -> "Store"
    AppPage.SETTINGS -> "Settings"
}

/** Nút thanh điều hướng: icon vector, chọn thì nền tròn tím + icon trắng, không chọn thì icon màu chữ. */
@Composable
private fun NavMenuIcon(icon: AppIcon, isSelected: Boolean) {
    val image = when (icon) {
        AppIcon.HOME -> Icons.Default.Home
        else -> Icons.Default.Settings
    }
    Box(Modifier.size(46.dp).clip(CircleShape).background(if (isSelected) PetLavenderStrong else Color.Transparent),
        contentAlignment = Alignment.Center) {
        Icon(image, null, tint = if (isSelected) Color.White else PetInk, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun AppMenuIcon(icon: AppIcon, size: androidx.compose.ui.unit.Dp, tint: Color) {
    // 14/12/2026: bỏ icon neon (chủ dự án thấy xấu); mọi icon dùng cùng một bộ nét vector.
    val image = when (icon) {
        AppIcon.HOME -> Icons.Default.Home
        AppIcon.STORE -> Icons.Default.Storefront
        AppIcon.VOICE -> Icons.Default.Mic
        AppIcon.SETTINGS -> Icons.Default.Settings
        AppIcon.TOUCH -> Icons.Default.TouchApp
        AppIcon.PLAY -> Icons.Default.PlayArrow
        AppIcon.FEED -> Icons.Default.Restaurant
        AppIcon.REST -> Icons.Default.Bedtime
        AppIcon.WAKE -> Icons.Default.WbSunny
        AppIcon.LAMP -> Icons.Default.Lightbulb
        AppIcon.MUSIC -> Icons.Default.MusicNote
        AppIcon.TV -> Icons.Default.Tv
        AppIcon.SHOP -> Icons.Default.ShoppingBag
    }
    Icon(image, contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

@Composable
private fun TransientNoticeBanner(modifier: Modifier, notice: TransientNotice) {
    val shape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color(0xF8FFFFFF)),
        elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().border(1.dp, notice.accent.copy(alpha = .25f), shape).padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            AppMenuIcon(notice.icon, 20.dp, notice.accent)
            Text(
                notice.text,
                color = PetInk,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusPill(text: String) { val shape = RoundedCornerShape(50); Box(Modifier.clip(shape).background(Color.White.copy(alpha = .76f)).border(1.dp, PetSoft, shape).padding(horizontal = 9.dp, vertical = 6.dp)) { Text(uiText(text), color = PetMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold) } }

@Composable
private fun MiniPill(icon: String, label: String) { Row(Modifier.clip(RoundedCornerShape(50)).background(PetSoft.copy(alpha = .72f)).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) { Text(icon, fontSize = 9.sp, fontWeight = FontWeight.Bold); Text(uiText(label), fontSize = 9.sp, fontWeight = FontWeight.Bold) } }

@Composable
private fun RoomIconButton(icon: AppIcon, label: String, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xF7FFFFFF)).border(1.dp, PetSoft, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        AppMenuIcon(icon, 18.dp, PetInk)
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(10.dp)).background(Color.White)) {
        Box(Modifier.fillMaxWidth(progress).fillMaxSize().background(PetGreen))
    }
}

private fun statusText(mode: PetMode): String = when (mode) {
    PetMode.HOME -> "Đang sống"
    PetMode.SLEEP -> "Đang ngủ"
    PetMode.OFF -> "Ngoại tuyến"
}

private fun playOneShot(context: Context, resource: Int) {
    val player = MediaPlayer.create(context, resource) ?: return
    player.setOnCompletionListener { it.release() }
    player.start()
}
