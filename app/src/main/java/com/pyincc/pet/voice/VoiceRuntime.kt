package com.pyincc.pet.voice

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.core.content.ContextCompat
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.pyincc.pet.localization.UiLanguage
import com.pyincc.pet.localization.UiLanguagePack

/**
 * Device-first voice adapter.
 *
 * Order:
 * 1) Android on-device speech recognizer after verifying the selected language on API 33+.
 * 2) Android system speech recognizer in the selected language when offline support is unverified.
 * 3) The Pet still remains usable through touch/text/local dialogue even when
 *    speech recognition is unavailable. No Provider key or credit is required.
 * API 31–32 prefer the system service because installed-locale queries require API 33.
 */
class VoiceRuntime(context: Context, initialLanguage: UiLanguage = UiLanguage.VIETNAMESE) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private var language = initialLanguage
    private var labels = UiLanguagePack.load(appContext, initialLanguage)
    private fun label(text: String): String = labels.text(text)

    /** Never restart capture when changing language; the next explicit Mic tap begins a new turn. */
    fun setLanguage(selected: UiLanguage) {
        if (language == selected || released) return
        cancelAudio()
        language = selected
        labels = UiLanguagePack.load(appContext, selected)
        if (ttsInitialized) {
            selectLocalVoice()
            if (!readyToSpeak) {
                triedEngines.clear()
                initializeSpeech(null)
            }
        }
    }
    private val shortcutPrefs = appContext.getSharedPreferences("pyincc_voice_shortcuts", Context.MODE_PRIVATE)
    private val shortcuts = VoiceShortcuts().also { registry ->
        shortcutPrefs.all.toSortedMap().forEach { (phrase, value) ->
            runCatching { com.pyincc.pet.petlife.PetAction.valueOf(value as String) }
                .getOrNull()?.let { registry.register(phrase, it) }
        }
    }

    fun registerShortcut(phrase: String, action: com.pyincc.pet.petlife.PetAction): Boolean {
        if (!shortcuts.register(phrase, action)) return false
        persistShortcuts()
        return true
    }

    private fun persistShortcuts() {
        val edit = shortcutPrefs.edit().clear()
        shortcuts.snapshot().forEach { (phrase, action) -> edit.putString(phrase, action.name) }
        edit.apply()
    }
    private val recognitionSession = RecognitionSession(::createRecognitionClient)
    private val usingOnDeviceRecognizer: Boolean
        get() = recognitionSession.engine == RecognitionSession.Engine.ON_DEVICE
    private var tts: TextToSpeech? = null
    private var speechGeneration = 0
    private var ttsInitialized = false
    private var pendingSpeech: String? = null
    private val speechTurn = SpeechTurn()
    private var speechIssue: String? = null
    fun speechProblem(): String? = speechIssue
    var onReply: (String) -> Unit = {}
    /** Vị trí hết từ đang đọc trong câu (Android 8+). Dùng để chữ hiện dần theo giọng. */
    var onSpeechProgress: (Int) -> Unit = {}
    /** Máy bắt đầu phát giọng thật (31/12/2026: chữ thoại ngoài Home chỉ hiện khi giọng bắt đầu nói). */
    var onSpeechStart: () -> Unit = {}
    private var readyToSpeak = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioSuspended = false
    private var released = false
    private val acceptingResults: Boolean get() = recognitionSession.isActive()
    private val recognitionGeneration: Long get() = recognitionSession.generation
    private var captureTimeout: Runnable? = null
    private var partialFinalization: Runnable? = null
    private var lastPartialText = ""
    private var speechTimeout: Runnable? = null
    private var captureDiagnostics: RecognitionAttemptDiagnostics? = null
    private var speechEndedAtMs = 0L
    @Volatile private var resultAtMs = 0L

    var onListeningChanged: (Boolean) -> Unit = {}
    var onTranscript: (String) -> Unit = {}
    var onError: (String) -> Unit = {}
    var onSpeechError: (String) -> Unit = {}
    var onCommand: (VoiceIntent) -> Unit = {}
    var onRecognizedText: (String) -> Boolean = { false }
    var onUnrecognized: (String) -> Unit = {}
    var onAvailabilityChanged: (String) -> Unit = {}
    var onSpeechDone: () -> Unit = {}
    /** Lượt nghe kết thúc mà không có câu nói (im lặng, không khớp). Không phải lỗi; phiên hội thoại tự quyết nghe lại. */
    var onNoSpeech: () -> Unit = {}
    /** Dòng ngắn cho Nhật ký giọng nói ở Settings (UAT-20, 14/12/2026): chữ nghe được, cách lượt kết thúc. */
    var onTrace: (String) -> Unit = {}

    // Phải khai báo TRƯỚC khối init: init gọi initializeSpeech() dùng hai biến này (lỗi crash 11/12/2026, NPE lúc mở app).
    /** Engine giọng đọc đã thử trong lần chọn giọng hiện tại (null = engine mặc định của máy). */
    private val triedEngines = linkedSetOf<String?>()
    private var currentEngine: String? = null

    init {
        persistShortcuts()
        initializeSpeech()
    }

    private fun initializeSpeech(engine: String? = null) {
        tts?.shutdown()
        ttsInitialized = false
        readyToSpeak = false
        speechIssue = null
        currentEngine = engine
        triedEngines += engine
        val generation = ++speechGeneration
        val listener = TextToSpeech.OnInitListener { status ->
            mainHandler.post { if (!released && generation == speechGeneration) onInit(status) }
        }
        tts = if (engine == null) TextToSpeech(appContext, listener) else TextToSpeech(appContext, listener, engine)
        mainHandler.postDelayed({
            if (!released && generation == speechGeneration && !ttsInitialized) {
                ttsInitialized = true
                speechIssue = "Dịch vụ giọng đọc không phản hồi. Kiểm tra cài đặt giọng đọc."
                pendingSpeech = null
                if (!audioSuspended) onSpeechError(speechIssue!!)
                onSpeechDone()
            }
        }, 10_000L)
    }

    private fun onDeviceRecognitionAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && runCatching {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        }.getOrDefault(false)

    private fun createRecognitionClient(engine: RecognitionSession.Engine): RecognitionSession.Client {
        captureDiagnostics = RecognitionAttemptDiagnostics(recognitionGeneration, engine)
        val speech = if (engine == RecognitionSession.Engine.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            check(SpeechRecognizer.isRecognitionAvailable(appContext)) { "No Android recognition service" }
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }
        val intent = recognitionIntent(engine)
        return object : RecognitionSession.Client {
            private var generation = 0L
            private var preflight: VietnameseRecognitionPreflight? = null
            private fun current() = !released && !audioSuspended && recognitionSession.accepts(generation)

            override fun setListener(generation: Long) {
                this.generation = generation
                // Exactly once per client. Android dispatches queued callbacks to
                // its current listener, so replacing it cannot isolate old events.
                speech.setRecognitionListener(sessionListener(generation))
            }
            override fun start() {
                if (!current()) return
                if (engine == RecognitionSession.Engine.ON_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    onAvailabilityChanged(label("Đang kiểm tra hỗ trợ {language} · trên máy").replace("{language}", language.nativeName))
                    preflight = VietnameseRecognitionPreflight(
                        language = language,
                        isCurrent = ::current,
                        scheduleTimeout = { callback ->
                            val timeout = Runnable { callback() }
                            mainHandler.postDelayed(timeout, SUPPORT_QUERY_TIMEOUT_MS)
                            val remove: () -> Unit = { mainHandler.removeCallbacks(timeout) }
                            remove
                        },
                        startAudio = ::startAudio,
                        useSystem = {
                            finishAttempt("preflight_unverified")
                            runCatching { recognitionSession.handoffToSystem(generation) }.onFailure {
                                this@VoiceRuntime.onError(SpeechRecognizer.ERROR_CLIENT)
                            }
                        },
                    ).also { gate ->
                        gate.check { callback ->
                            speech.checkRecognitionSupport(intent, { command -> mainHandler.post(command) },
                                object : RecognitionSupportCallback {
                                    override fun onSupportResult(support: RecognitionSupport) {
                                        callback(support.installedOnDeviceLanguages)
                                    }
                                    override fun onError(error: Int) { callback(null) }
                                })
                        }
                    }
                } else {
                    startAudio()
                }
            }
            private fun startAudio() {
                if (!current()) return
                Log.d("VoiceRuntime", "Recognition start generation=$generation engine=$engine locale=${language.speechTag}")
                onAvailabilityChanged(label(if (engine == RecognitionSession.Engine.ON_DEVICE)
                    "Đang khởi động dịch vụ nhận giọng nói · trên máy" else "Đang khởi động dịch vụ nhận giọng nói · Android"))
                armCaptureTimeout(START_TIMEOUT_MS, "Dịch vụ mic chưa sẵn sàng; kiểm tra mic thiết bị và dịch vụ nhận giọng nói.")
                runCatching { speech.startListening(intent) }.onFailure {
                    this@VoiceRuntime.onError(SpeechRecognizer.ERROR_CLIENT)
                }
            }
            override fun cancel() {
                preflight?.cancel()
                speech.cancel()
            }
            override fun stopAudio() {
                runCatching { speech.stopListening() }
            }
            override fun destroy() {
                preflight?.cancel()
                speech.destroy()
            }
        }
    }

    /** Each recognizer owns its callbacks; cancelled clients cannot terminate a new turn. */
    private fun sessionListener(generation: Long) = object : RecognitionListener {
        private fun current() = !released && !audioSuspended && recognitionSession.accepts(generation)
        override fun onReadyForSpeech(params: Bundle?) { if (current()) this@VoiceRuntime.onReadyForSpeech(params) }
        override fun onBeginningOfSpeech() { if (current()) this@VoiceRuntime.onBeginningOfSpeech() }
        override fun onRmsChanged(rmsdB: Float) { if (current()) captureDiagnostics?.rms(rmsdB) }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() { if (current()) this@VoiceRuntime.onEndOfSpeech() }
        override fun onError(error: Int) { if (current()) this@VoiceRuntime.onError(error) }
        override fun onResults(results: Bundle?) { if (current()) this@VoiceRuntime.onResults(results) }
        override fun onPartialResults(results: Bundle?) { if (current()) this@VoiceRuntime.onPartialResults(results) }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun clearCaptureTimeout() {
        captureTimeout?.let { mainHandler.removeCallbacks(it) }
        captureTimeout = null
    }

    private fun clearPartialFinalization() {
        partialFinalization?.let { mainHandler.removeCallbacks(it) }
        partialFinalization = null
    }

    private fun clearSpeechTimeout() {
        speechTimeout?.let { mainHandler.removeCallbacks(it) }
        speechTimeout = null
    }

    private fun finishAttempt(outcome: String) {
        val diagnostics = captureDiagnostics ?: return
        diagnostics.finish(outcome, audioSuspended, released)?.let {
            Log.d("VoiceRuntime", it)
            onTrace(diagnostics.shortSummary(outcome))
        }
    }

    private fun finishCapture(outcome: String) {
        finishAttempt(outcome)
        clearCaptureTimeout()
        clearPartialFinalization()
        lastPartialText = ""
        recognitionSession.finish(recognitionGeneration)
        onListeningChanged(false)
    }

    private fun armCaptureTimeout(durationMs: Long, message: String, quiet: Boolean = false) {
        clearCaptureTimeout()
        val generation = recognitionGeneration
        captureTimeout = Runnable {
            if (!released && acceptingResults && generation == recognitionGeneration) {
                // UAT-20: Android có thể giữ lượt nghe rất lâu vì tiếng ồn. Có chữ rồi thì dùng chữ đó.
                if (finishWithHeardText("timeout_with_text")) return@Runnable
                cancelCapture("capture_timeout:${durationMs}ms")
                if (quiet) onNoSpeech() else onError(message)
            }
        }.also { mainHandler.postDelayed(it, durationMs) }
    }

    private fun cancelCapture(reason: String = "cancelled") {
        finishAttempt(reason)
        clearCaptureTimeout()
        clearPartialFinalization()
        lastPartialText = ""
        recognitionSession.cancel()
        onListeningChanged(false)
    }

    /**
     * Nút Mic bấm giữ (chủ dự án 14/12/2026: "user nói sẽ bấm vào mic, user buông tay mic tắt").
     * Buông tay: có chữ đã nghe thì dùng ngay; chưa có thì dừng thu âm và chờ Android trả kết quả cuối.
     */
    fun releaseToFinish() {
        if (released || !acceptingResults) return
        if (finishWithHeardText("ptt_release")) return
        if (recognitionSession.stopAudio(recognitionGeneration)) {
            onTrace("Buông nút Mic · chờ kết quả")
            armCaptureTimeout(FINAL_RESULT_TIMEOUT_MS, "Pet chưa nghe thấy câu nói", quiet = true)
        }
    }

    /** Mic OFF releases recognition without muting an independent Voice reply. */
    fun stopListening() {
        cancelCapture("mic_off")
    }

    fun isAvailable(): Boolean = !released && (onDeviceRecognitionAvailable() || runCatching {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    }.getOrDefault(false))

    fun recognitionServiceStatus(): String = when {
        acceptingResults -> label("Dịch vụ nhận giọng nói đang hoạt động")
        isAvailable() -> label("Dịch vụ nhận giọng nói sẵn sàng")
        else -> label("Dịch vụ nhận giọng nói không sẵn sàng")
    }

    private fun systemRecognitionAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(appContext)
    }.getOrDefault(false)

    fun isOnDevice(): Boolean = usingOnDeviceRecognizer

    /** Public device checks. Android does not expose which other app owns the mic. */
    fun microphoneProblem(): String? {
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return label("Chưa được cấp quyền microphone; bật quyền trong cài đặt ứng dụng")
        }
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio?.isMicrophoneMute == true) {
            return label("Mic thiết bị đang tắt; kiểm tra nút Microphone trong cài đặt nhanh")
        }
        // 21/12/2026 (chủ dự án: "mic của máy có hoạt động song song chiếm quyền sử dụng trước thì sao"):
        // cuộc gọi điện thoại hay gọi qua ứng dụng giữ mic, Android không cho nghe. Báo rõ, không mở phiên nghe.
        if (audio?.mode == AudioManager.MODE_IN_CALL || audio?.mode == AudioManager.MODE_IN_COMMUNICATION) {
            return label("Mic đang được cuộc gọi dùng; gọi xong chạm Mic để nói với Pet")
        }
        return null
    }

    /** Có mạng dùng được (đã xác thực). Chỉ đọc trạng thái, không gửi gì đi. */
    fun hasNetwork(): Boolean = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
        caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    }.getOrDefault(false)

    /** Sau khi phiên nghe của Pet đã dừng mà Android vẫn báo có nơi đang ghi âm: ứng dụng khác đang giữ mic. */
    private fun otherAppRecording(): Boolean = runCatching {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audio?.activeRecordingConfigurations?.isNotEmpty() == true
    }.getOrDefault(false)

    /** Gọi khi mic vừa được ứng dụng khác nhả ra (sau một lần Pet bị chiếm mic). Không tự nghe: người dùng chạm Mic. */
    var onMicFreed: () -> Unit = {}
    private var micWatch: AudioManager.AudioRecordingCallback? = null

    private fun watchMicUntilFree() {
        if (released || micWatch != null) return
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val watch = object : AudioManager.AudioRecordingCallback() {
            override fun onRecordingConfigChanged(configs: MutableList<android.media.AudioRecordingConfiguration>?) {
                if (!configs.isNullOrEmpty() || released) return
                stopMicWatch()
                onMicFreed()
            }
        }
        micWatch = watch
        runCatching { audio.registerAudioRecordingCallback(watch, mainHandler) }.onFailure { micWatch = null }
        // Không theo dõi mãi: 2 phút sau thôi, người dùng vẫn chạm Mic để thử lại.
        mainHandler.postDelayed({ stopMicWatch() }, 120_000L)
    }

    private fun stopMicWatch() {
        val watch = micWatch ?: return
        micWatch = null
        runCatching { (appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.unregisterAudioRecordingCallback(watch) }
    }

    /** Lỗi mic có thể do ứng dụng khác chiếm: báo rõ và theo dõi để báo lúc mic rảnh. */
    private fun micTakenMessage(): String? {
        if (!otherAppRecording()) return null
        watchMicUntilFree()
        return label("Mic đang bị ứng dụng khác dùng; Pet sẽ báo khi mic rảnh, lúc đó chạm Mic để nói")
    }

    fun deviceAudioStatus(): String =
        (microphoneProblem() ?: label("Quyền mic đã cấp · mic không bị tắt")) +
            " · " + (if (readyToSpeak) label("Giọng đọc offline sẵn sàng") else speechIssue ?: label("Giọng đọc đang khởi tạo"))

    private fun captureAudioMessage(): String = microphoneProblem() ?:
        "Không lấy được âm thanh mic; kiểm tra cài đặt microphone rồi chạm Mic để thử lại."


    fun startListening() {
        if (released) return
        if (audioSuspended || acceptingResults) return
        speechEndedAtMs = 0L
        resultAtMs = 0L
        lastPartialText = ""
        microphoneProblem()?.let { onError(it); return }
        interruptSpeech()
        val engine = VietnameseRecognitionPolicy.initialEngine(
            Build.VERSION.SDK_INT, onDeviceRecognitionAvailable(), systemRecognitionAvailable(),
        )
        if (engine == null) {
            onError("Thiết bị chưa có dịch vụ nhận giọng nói")
            return
        }
        runCatching {
            // Reserve capture ownership during preflight, but do not claim audio is ready.
            onListeningChanged(true)
            onAvailabilityChanged("Đang khởi động dịch vụ nhận giọng nói")
            recognitionSession.begin(engine)
        }.onFailure {
            Log.w("VoiceRuntime", "Recognition start failed generation=$recognitionGeneration engine=$engine", it)
            // begin() may fail before a service accepts audio; onError(Int) only
            // handles callbacks from an active recognizer and would ignore this.
            cancelCapture("start_exception:${it.javaClass.simpleName}")
            onError("Không khởi động được dịch vụ nhận giọng nói Android; chạm Mic để thử lại.")
        }
    }

    private fun recognitionIntent(engine: RecognitionSession.Engine) =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, label("Nói với Pet…"))
            // The dedicated recognizer is offline. Android's system service
            // may need the network and must retain the selected language tag.
            // 21/12/2026 (chủ dự án: "Ưu tiên offline"): máy không có mạng thì xin dịch vụ Android nghe bằng gói trên máy,
            // khỏi chờ mạng rồi mới báo lỗi.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, engine.preferOffline || !hasNetwork())
        }

    /** Called on the main thread; preserve an already running microphone capture. */
    fun interruptSpeech() {
        clearSpeechTimeout()
        val hadSpeech = pendingSpeech != null || speechTurn.isActive()
        pendingSpeech = null
        speechTurn.cancel()
        // stop() also flushes queued speech, even before isSpeaking becomes true.
        runCatching { tts?.stop() }
        if (hadSpeech) onSpeechDone()
    }

    fun cancelAudio() {
        cancelCapture(if (released) "released" else if (audioSuspended) "suspended" else "cancelled")
        interruptSpeech()
    }

    fun resumeAudio() {
        if (released) return
        val wasSuspended = audioSuspended
        audioSuspended = false
        // Returning from Android settings may provide a new engine or newly installed voice.
        if (wasSuspended && ttsInitialized && !readyToSpeak) initializeSpeech()
    }

    fun suspendAudio() {
        audioSuspended = true
        cancelAudio()
    }

    fun speak(text: String) {
        if (released || audioSuspended || text.isBlank()) { onSpeechDone(); return }
        if (acceptingResults) { onSpeechDone(); return }
        onReply(text)
        Log.d("VoiceRuntime", "VoiceMetrics stage=tts_requested sinceResultMs=${if (resultAtMs == 0L) -1 else SystemClock.elapsedRealtime() - resultAtMs}")
        if (!ttsInitialized) { pendingSpeech = text; return }
        if (!readyToSpeak) {
            onSpeechError(speechIssue ?: "Giọng đọc chưa sẵn sàng; câu trả lời hiển thị bên dưới")
            onSpeechDone()
            return
        }
        val utteranceId = speechTurn.begin()
        // Some device engines omit completion callbacks. Do not leave actions locked.
        clearSpeechTimeout()
        speechTimeout = Runnable {
            if (!released && !audioSuspended && speechTurn.complete(utteranceId)) {
                clearSpeechTimeout()
                runCatching { tts?.stop() }
                onSpeechError("Giọng đọc không hoàn tất; kiểm tra dịch vụ giọng đọc Android")
                onSpeechDone()
            }
        }.also { mainHandler.postDelayed(it, (text.length * 120L + 5_000L).coerceIn(10_000L, 45_000L)) }
        val result = runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.getOrNull()
        if (result != TextToSpeech.SUCCESS) {
            clearSpeechTimeout()
            speechTurn.cancel()
            onSpeechError("Không phát được giọng đọc. Kiểm tra âm lượng và cài đặt giọng đọc.")
            onSpeechDone()
        }
    }

    fun release() {
        if (released) return
        released = true
        stopMicWatch()
        suspendAudio()
        mainHandler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        tts = null
    }

    override fun onInit(status: Int) {
        if (released) return
        ttsInitialized = true
        readyToSpeak = status == TextToSpeech.SUCCESS
        speechIssue = if (readyToSpeak) null else "Không khởi tạo được giọng đọc Android"
        if (readyToSpeak) {
            selectLocalVoice()
            if (!readyToSpeak && tryNextEngine()) return
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    Log.d("VoiceRuntime", "VoiceMetrics stage=tts_started sinceResultMs=${if (resultAtMs == 0L) -1 else SystemClock.elapsedRealtime() - resultAtMs}")
                    mainHandler.post { if (!released) onSpeechStart() }
                }
                override fun onDone(utteranceId: String?) { notifySpeechDone(utteranceId) }
                // Android 8+: máy báo từ đang đọc; chữ câu Pet hiện tới đó (14/12/2026).
                override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                    mainHandler.post { if (!released) onSpeechProgress(end) }
                }
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        if (!released && !audioSuspended && speechTurn.complete(utteranceId)) {
                            clearSpeechTimeout()
                            this@VoiceRuntime.onSpeechError("Giọng đọc gặp lỗi; câu trả lời vẫn được giữ trên màn hình")
                            onSpeechDone()
                        }
                    }
                }
            })
        }
        speechIssue?.let { if (!audioSuspended) onSpeechError(it) }
        val pending = pendingSpeech
        pendingSpeech = null
        if (pending != null) speak(pending)
    }

    /**
     * Hợp đồng 25/10: chỉ dùng giọng offline đã cài đúng ngôn ngữ, không đổi sang giọng nước khác,
     * không tải giọng. Nếu engine mặc định không có, [tryNextEngine] thử các engine khác đã cài trên máy.
     */
    private fun selectLocalVoice() {
        val chosen = language
        val localVoice = runCatching {
            tts?.voices.orEmpty().filter { voice ->
                !voice.isNetworkConnectionRequired &&
                    TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features.orEmpty() &&
                    when (chosen) {
                        UiLanguage.VIETNAMESE -> voice.locale.language == "vi"
                        UiLanguage.ENGLISH -> voice.locale.language == "en"
                        UiLanguage.CHINESE_SIMPLIFIED -> voice.locale.language in setOf("zh", "cmn") &&
                            (voice.locale.script == "Hans" || voice.locale.country in setOf("CN", "SG")) &&
                            voice.locale.script != "Hant"
                    }
            }.sortedWith(compareByDescending<android.speech.tts.Voice> {
                it.locale.toLanguageTag().equals(chosen.speechTag, ignoreCase = true)
            }.thenBy { it.latency }.thenByDescending { it.quality }).firstOrNull()
        }.getOrNull()
        readyToSpeak = localVoice != null && runCatching { tts?.setVoice(localVoice) == TextToSpeech.SUCCESS }.getOrDefault(false)
        speechIssue = if (readyToSpeak) null else
            label("Máy chưa có giọng đọc {language}. Pet sẽ trả lời bằng chữ.")
                .replace("{language}", chosen.nativeName)
    }

    /**
     * Engine mặc định (thường là Samsung TTS) có thể không có giọng tiếng Việt, trong khi máy
     * vẫn có Google TTS có giọng đó. Thử lần lượt các engine khác trước khi báo thiếu giọng.
     * Trả về true khi đã chuyển sang thử một engine khác.
     */
    private fun tryNextEngine(): Boolean {
        val installed = runCatching { tts?.engines.orEmpty().map { it.name } }.getOrDefault(emptyList())
        val defaultEngine = runCatching { tts?.defaultEngine }.getOrNull()
        val next = TtsEnginePlan.next(defaultEngine, installed, triedEngines.filterNotNull().toSet() + listOfNotNull(currentEngine ?: defaultEngine))
            ?: return false
        Log.i("VoiceRuntime", "TTS engine ${currentEngine ?: defaultEngine} lacks offline ${language.speechTag}; trying $next")
        val pending = pendingSpeech
        initializeSpeech(next)
        pendingSpeech = pending
        return true
    }

    private fun notifySpeechDone(utteranceId: String?) {
        mainHandler.post {
            if (!released && !audioSuspended && speechTurn.complete(utteranceId)) {
                clearSpeechTimeout()
                onSpeechDone()
            }
        }
    }

    private fun onReadyForSpeech(params: Bundle?) {
        if (!acceptingResults || released || audioSuspended) return
        captureDiagnostics?.ready = true
        Log.d("VoiceRuntime", "Recognition ready generation=$recognitionGeneration engine=${recognitionSession.engine}")
        armCaptureTimeout(SILENCE_TIMEOUT_MS, "Pet chưa nghe thấy câu nói", quiet = true)
        onAvailabilityChanged(label(if (usingOnDeviceRecognizer) "Mic sẵn sàng · trên máy" else "Mic sẵn sàng · Android"))
    }
    private fun onBeginningOfSpeech() {
        if (!acceptingResults || released || audioSuspended) return
        captureDiagnostics?.began = true
        Log.d("VoiceRuntime", "Recognition speech_begin generation=$recognitionGeneration engine=${recognitionSession.engine}")
        armCaptureTimeout(SPEECH_TIMEOUT_MS, "Phiên nghe quá dài; chạm Mic để nói lại một câu ngắn.")
        onAvailabilityChanged(label("Đã phát hiện giọng nói…"))
    }
    private fun onEndOfSpeech() {
        if (!acceptingResults || released || audioSuspended) return
        captureDiagnostics?.ended = true
        speechEndedAtMs = SystemClock.elapsedRealtime()
        Log.d("VoiceRuntime", "Recognition speech_end generation=$recognitionGeneration engine=${recognitionSession.engine}")
        armCaptureTimeout(FINAL_RESULT_TIMEOUT_MS, "Dịch vụ nhận giọng nói chưa trả kết quả; kiểm tra ${language.nativeName} rồi thử lại.")
        onAvailabilityChanged(label(if (usingOnDeviceRecognizer) "Đang xử lý câu nói · trên máy" else "Đang xử lý câu nói · Android"))
        // A recognizer may keep the final callback for seconds. Prefer that
        // callback briefly, then complete using the last non-empty partial.
        // Retiring the capture invalidates a late final, so a turn routes once.
        armPartialFinalization(PARTIAL_FINAL_GRACE_MS, "partial_after_end")
    }

    /**
     * Hoàn tất lượt nghe bằng chữ đã nghe được (kết quả tạm) sau [delayMs] nếu Android chưa trả
     * kết quả cuối. Gọi lại thì hẹn lại từ đầu, nên khi chữ còn đổi thì lượt nghe còn tiếp.
     */
    private fun armPartialFinalization(delayMs: Long, outcome: String) {
        clearPartialFinalization()
        val generation = recognitionGeneration
        partialFinalization = Runnable {
            if (released || audioSuspended || !acceptingResults || generation != recognitionGeneration) return@Runnable
            finishWithHeardText(outcome)
        }.also { mainHandler.postDelayed(it, delayMs) }
    }

    /** Dùng chữ tạm đã nghe được làm câu nói. Trả về false khi chưa có chữ nào dùng được. */
    private fun finishWithHeardText(outcome: String): Boolean {
        val text = lastPartialText
        if (!PartialTranscriptPolicy.usable(text)) return false
        resultAtMs = SystemClock.elapsedRealtime()
        Log.d("VoiceRuntime", "VoiceMetrics stage=$outcome sinceSpeechEndMs=${if (speechEndedAtMs == 0L) -1 else resultAtMs - speechEndedAtMs} engine=${recognitionSession.engine}")
        finishCapture(outcome)
        onTranscript(text)
        routeVoiceTranscript(text, onRecognizedText, ::parseCommand, onCommand, onUnrecognized)
        return true
    }

    private fun onError(error: Int) {
        if (released || audioSuspended || !acceptingResults) return
        clearPartialFinalization()
        // UAT-20: Android báo "không khớp" dù đã đưa ra chữ tạm. Dùng chữ đó thay vì bỏ cả câu.
        if (error == SpeechRecognizer.ERROR_NO_MATCH && finishWithHeardText("partial_on_no_match")) return
        lastPartialText = ""
        finishAttempt("error:$error")
        Log.w("VoiceRuntime", "Recognition error=$error generation=$recognitionGeneration engine=${recognitionSession.engine}")
        // Only an on-device client/service/language failure can transition once
        // to Android's default engine. Keep the capture owner locked during it.
        val fallback = runCatching { recognitionSession.fallbackToSystem(recognitionGeneration, error) }
        if (fallback.getOrDefault(false)) return
        fallback.exceptionOrNull()?.let {
            Log.w("VoiceRuntime", "System recognition fallback failed generation=$recognitionGeneration", it)
        }
        cancelCapture()
        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
            onNoSpeech()
            return
        }
        onError(when (error) {
            SpeechRecognizer.ERROR_AUDIO -> micTakenMessage() ?: captureAudioMessage()
            SpeechRecognizer.ERROR_CLIENT -> micTakenMessage() ?: "Dịch vụ nhận giọng nói Android đã dừng phiên nghe (lỗi 5); chạm Mic để thử lại."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> microphoneProblem() ?:
                "Android chặn truy cập mic; kiểm tra quyền Microphone và công tắc mic của thiết bị"
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                if (usingOnDeviceRecognizer) "Nhận giọng nói trên máy đang bận"
                // 18/12/2026 (vận hành offline): mất mạng mà máy chưa có gói nghe ngoại tuyến thì chỉ cách tiếp tục ngay.
                else label("Mic cần mạng hoặc gói {language} ngoại tuyến. Tải gói trong Cài đặt, hoặc chạm bàn phím để nhắn chữ.")
                    .replace("{language}", language.nativeName)
            SpeechRecognizer.ERROR_NO_MATCH -> "Pet chưa nghe rõ, thử nói lại"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> micTakenMessage() ?: "Dịch vụ nhận giọng nói đang bận; chạm Mic để thử lại"
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Dịch vụ nhận giọng nói đang lỗi"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                // Không có mạng mà máy thiếu gói nghe ngoại tuyến: chỉ cách tiếp tục (tải gói hoặc nhắn chữ).
                (if (!usingOnDeviceRecognizer && !hasNetwork())
                    label("Mic cần mạng hoặc gói {language} ngoại tuyến. Tải gói trong Cài đặt, hoặc chạm bàn phím để nhắn chữ.")
                else label("Dịch vụ Android chưa hỗ trợ nhận {language}; kiểm tra cài đặt nhận giọng nói"))
                    .replace("{language}", language.nativeName)
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Pet chưa nghe thấy câu nói"
            else -> "Voice chưa sẵn sàng"
        })
    }

    private fun onResults(results: Bundle?) {
        if (released || audioSuspended || !acceptingResults) return
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        // UAT-20: kết quả cuối rỗng nhưng đã có chữ tạm thì dùng chữ tạm.
        if (text.isBlank() && finishWithHeardText("partial_on_blank_final")) return
        resultAtMs = SystemClock.elapsedRealtime()
        Log.d("VoiceRuntime", "VoiceMetrics stage=final_result sinceSpeechEndMs=${if (speechEndedAtMs == 0L) -1 else resultAtMs - speechEndedAtMs} hasText=${text.isNotBlank()}")
        Log.d("VoiceRuntime", "Recognition final_result generation=$recognitionGeneration engine=${recognitionSession.engine} hasText=${text.isNotBlank()}")
        finishCapture(if (text.isBlank()) "blank_final" else "result")
        if (text.isBlank()) {
            onNoSpeech()
            return
        }
        onTranscript(text)
        routeVoiceTranscript(text, onRecognizedText, ::parseCommand, onCommand, onUnrecognized)
    }

    private fun onPartialResults(partialResults: Bundle?) {
        if (released || audioSuspended || !acceptingResults) return
        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        if (text.isNotBlank() && text != lastPartialText) {
            if (lastPartialText.isEmpty()) onTrace("Nghe được chữ: \"${text.take(30)}\"")
            lastPartialText = text
            onTranscript(text)
            // Chữ đứng yên PARTIAL_STABLE_MS thì coi như nói xong, không chờ Android tự kết thúc.
            if (PartialTranscriptPolicy.usable(text)) armPartialFinalization(PARTIAL_STABLE_MS, "partial_stable")
        }
    }

    private companion object {
        const val SUPPORT_QUERY_TIMEOUT_MS = 2_000L
        const val START_TIMEOUT_MS = 8_000L
        // 26/12/2026 (giống iPhone 0.5.6, chủ dự án 24/12: "mic sẽ tắt sau 5 giây nếu không voice").
        const val SILENCE_TIMEOUT_MS = 5_000L
        // Một câu nói được tối đa 30 giây như bản iPhone; nói xong thì chữ đứng yên PARTIAL_STABLE_MS là gửi.
        const val SPEECH_TIMEOUT_MS = 30_000L
        const val FINAL_RESULT_TIMEOUT_MS = 4_000L
        const val PARTIAL_FINAL_GRACE_MS = 850L
        const val PARTIAL_STABLE_MS = 1_800L
    }

    private fun parseCommand(raw: String): VoiceIntent? =
        shortcuts.resolve(raw)?.let { VoiceIntent(it.name) } ?: parsePetVoiceCommand(raw, language)
}

/** Metadata only. Missing optional callbacks do not establish missing microphone audio. */
internal class RecognitionAttemptDiagnostics(private val generation: Long, private val engine: RecognitionSession.Engine) {
    var ready = false
    var began = false
    var ended = false
    private var rmsSamples = 0
    private var rmsMin: Float? = null
    private var rmsMax: Float? = null
    private var finished = false

    fun rms(value: Float) {
        if (!value.isFinite()) return
        rmsSamples++
        rmsMin = rmsMin?.let { minOf(it, value) } ?: value
        rmsMax = rmsMax?.let { maxOf(it, value) } ?: value
    }

    /** Một dòng tiếng Việt cho Nhật ký giọng nói: lượt kết thúc thế nào và tiếng to nhất mic nhận. */
    fun shortSummary(outcome: String): String {
        val how = when {
            outcome == "result" -> "có câu nói"
            outcome == "blank_final" -> "Android trả kết quả rỗng"
            outcome == "error:7" -> "Android báo không khớp (lỗi 7)"
            outcome == "error:6" -> "Android báo hết giờ (lỗi 6)"
            outcome.startsWith("error:") -> "Android báo lỗi ${outcome.removePrefix("error:")}"
            outcome.startsWith("partial") || outcome == "timeout_with_text" -> "dùng chữ đã nghe được"
            outcome.startsWith("capture_timeout:") ->
                "hết giờ chờ ${(outcome.removePrefix("capture_timeout:").removeSuffix("ms").toLongOrNull() ?: 0L) / 1000}s"
            outcome == "mic_off" -> "dừng giữa chừng"
            outcome == "suspended" -> "app ra nền"
            else -> outcome
        }
        val loud = rmsMax?.let { "tiếng to nhất ${"%.1f".format(java.util.Locale.ROOT, it)} dB" } ?: "không đo được âm lượng"
        val heard = if (began) "" else " · Android chưa thấy giọng"
        return "Kết thúc: $how · $loud$heard"
    }

    fun finish(outcome: String, suspended: Boolean, released: Boolean): String? {
        if (finished) return null
        finished = true
        return "Recognition summary generation=$generation engine=$engine outcome=$outcome " +
            "suspended=$suspended released=$released ready=$ready began=$began ended=$ended " +
            "rmsSamples=$rmsSamples rmsMin=$rmsMin rmsMax=$rmsMax"
    }
}
