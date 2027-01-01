package com.pyincc.pet.render3d

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.SystemClock
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.util.Log
import androidx.webkit.WebViewCompat
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.pyincc.pet.petlife.MouthSpeechState
import com.pyincc.pet.BuildConfig
import com.pyincc.pet.petlife.PetAnimation
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * Giữ Pet Home đã tải khi người dùng sang tab khác (Bước 6b, 21/12/2026): rời Home chỉ dừng vẽ, quay lại không tải lại.
 * Một chỗ giữ cho Home; Pet ngoài Home không dùng. Thả hẳn khi Pet ra ngoài Home, khi app ẩn mà Pet không hiện,
 * khi Android báo thiếu bộ nhớ, hoặc khi màn hình chính đóng.
 */
class PetWebViewKeeper {
    private var held: LocalPetWebView? = null
    private var heldKey: String = ""
    /** Máy đã phải chuyển sang renderer tương thích thì giữ lựa chọn đó cho các lần vào Home sau. */
    var compatibility: Boolean = false
    internal fun take(key: String): LocalPetWebView? {
        val web = held ?: return null
        if (heldKey == key && !web.isDisposed && !web.hasFailed) return web
        held = null; heldKey = ""
        if (web.parent == null) web.release()
        return null
    }
    internal fun put(key: String, web: LocalPetWebView) {
        val old = held
        if (old != null && old !== web && old.parent == null) old.release()
        held = web; heldKey = key
    }
    internal fun holds(web: LocalPetWebView): Boolean = held === web && !web.isDisposed
    internal fun forget(web: LocalPetWebView) { if (held === web) { held = null; heldKey = "" } }
    /** Pet đang không hiện (đã rời Home): thả WebView để trả bộ nhớ. */
    fun releaseIfHidden() { held?.takeIf { it.parent == null }?.let { release() } }
    fun release() {
        val web = held ?: return
        held = null; heldKey = ""
        Log.d("PyinccPetWeb", "PetMetrics surface=home stage=keeper_released")
        web.release()
    }
}

/** Presentation adapter only: domain and Android own actions, recognition and speech. */
@Composable
fun WebViewPet(
    animation: PetAnimation, interactionVersion: Int, modifier: Modifier = Modifier,
    surface: String,
    mouthSpeechState: MouthSpeechState = MouthSpeechState.SILENT,
    onPetTapped: () -> Unit, onPetLongPressed: () -> Unit = {}, roam: Boolean = false,
    allowInspection: Boolean = false, bodyActionInProgress: Boolean = false,
    presentationSessionToken: Int = 0, onPresented: (Int) -> Unit = {},
    onBodyActionFinished: (Int) -> Unit = {},
    minimumVisibleState: Lifecycle.State = Lifecycle.State.RESUMED,
    /** Cửa sổ Pet đang được dịch đi (Outhome "đi vài bước"): thân phát clip Walk. */
    walking: Boolean = false,
    /** Pet nào hiển thị: tên thư mục trong assets/pets (xem [PetModels]). */
    petId: String = PetModels.DEFAULT_ID,
    /** Skin của Pet (ảnh màu); đổi skin chỉ thay ảnh, không tải lại Pet. */
    skin: String = PetModels.ORIGINAL,
    /** Mức đồ họa (Bước 6b); renderer tương thích luôn dùng mức chuẩn. */
    quality: PetRenderQuality = PetRenderQuality.STANDARD,
    /** Có thì Pet đã tải được giữ lại khi rời màn hình (chỉ Home). */
    keeper: PetWebViewKeeper? = null,
    labels: PetFrameLabels = PetFrameLabels(),
    /**
     * 26/12/2026 (như bản iPhone 0.5.6): đồ mặc 3D đang bật ("party", "glasses"…); mesh nằm sẵn trong model.glb,
     * trang 3D chỉ đổi độ trong suốt (webpet/pet.js syncWear).
     */
    wear: List<String> = emptyList(),
    /** Chạm Pet kèm độ cao chỗ chạm (0 = chân, 1 = đỉnh đầu, null = không rõ). Có thì dùng thay [onPetTapped]. */
    onPetTappedAt: ((Double?) -> Unit)? = null,
    /**
     * 28/12/2026 (chủ dự án: "tạo một không gian Home đẹp nhe 3D có thể gắn các phụ kiện"): màu phòng 3D
     * ("kitty", "lavender", "pink"); null = không vẽ phòng 3D (Outhome, xem trước). Phòng nằm ở assets/rooms/room.glb.
     */
    room3d: String? = null,
    /** Phụ kiện phòng 3D đang bật (id trong [Room3d.DECOR]); trang 3D chỉ ẩn/hiện, không tải lại phòng. */
    roomDecor: List<String> = emptyList(),
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var attempt by remember { mutableIntStateOf(0) }
    // Từ Bước 3 (18/12/2026) app chỉ chạy Android 10 trở lên; WebView cũ (dưới Chrome 90) do trang 3D tự chuyển renderer.
    var compatibility by remember { mutableStateOf(keeper?.compatibility ?: false) }
    // Số lần đã thử lại đúng renderer đang dùng sau lỗi tạm; về 0 khi đổi renderer hoặc người dùng nhấn Thử lại.
    var sameRetries by remember { mutableIntStateOf(0) }
    val highQuality = quality == PetRenderQuality.HIGH && !compatibility
    key(attempt, petId, highQuality) {
        var error by remember { mutableStateOf<String?>(null) }
        var errorKind by remember { mutableStateOf(PetFailureKind.RENDERER) }
        val tap by rememberUpdatedState(onPetTapped)
        val tapAt by rememberUpdatedState(onPetTappedAt)
        val currentWear by rememberUpdatedState(wear)
        val currentRoom by rememberUpdatedState(room3d)
        val currentDecor by rememberUpdatedState(roomDecor)
        val longPress by rememberUpdatedState(onPetLongPressed)
        val presentedCallback by rememberUpdatedState(onPresented)
        val finishedCallback by rememberUpdatedState(onBodyActionFinished)
        val speaking by rememberUpdatedState(mouthSpeechState)
        val actionInProgress by rememberUpdatedState(bodyActionInProgress)
        val isWalking by rememberUpdatedState(walking)
        // Ngủ: đổi sang ảnh màu mắt nhắm (19/12/2026, ngủ giống Pet 2D cũ).
        val currentSkin by rememberUpdatedState(PetModels.skinFor(PetModels.choice(petId, skin), animation == PetAnimation.SLEEP))
        val playback = remember { PetBodyPlayback() }
        val clock = remember { PetPresentationClock() }
        val pageKey = PetModels.pageHash(petId, compatibility, highQuality)
        val created = remember(context) {
            keeper?.take(pageKey)?.let { Result.success(it) }
                ?: runCatching { LocalPetWebView(context, compatibility, surface, PetModels.safeId(petId), highQuality) }
                    .onSuccess { keeper?.put(pageKey, it) }
        }
        val web = created.getOrNull()
        // Pet giữ lại từ lần trước đã vẽ xong thì hiện ngay, không chờ tải lại.
        var ready by remember { mutableStateOf(web?.isReady == true) }
        var foreground by remember { mutableStateOf(lifecycle.currentState.isAtLeast(minimumVisibleState)) }
        fun fail(kind: PetFailureKind, message: String) {
            ready = false; errorKind = kind; error = message
            web?.let { keeper?.forget(it); it.release() }
        }
        DisposableEffect(web, lifecycle, minimumVisibleState) {
            web?.onReady = { if (error == null) ready = true }
            web?.onFailure = { raw -> val (kind, message) = PetRendererRecovery.parse(raw); fail(kind, message) }
            web?.onTap = { height -> if (foreground && ready) tapAt?.invoke(height) ?: tap() }
            web?.onLongPress = { if (foreground && ready) longPress() }
            val observer = LifecycleEventObserver { _, _ ->
                foreground = lifecycle.currentState.isAtLeast(minimumVisibleState)
                web?.setForeground(foreground)
            }
            lifecycle.addObserver(observer)
            web?.setForeground(foreground)
            web?.start()
            onDispose {
                lifecycle.removeObserver(observer)
                if (web != null && keeper != null && keeper.holds(web)) {
                    // Rời Home: chỉ dừng vẽ và tháo khỏi màn hình, giữ trang 3D đã tải.
                    web.onReady = {}; web.onFailure = {}; web.onTap = {}; web.onLongPress = {}
                    web.setForeground(false)
                    (web.parent as? android.view.ViewGroup)?.removeView(web)
                    Log.d("PyinccPetWeb", "PetMetrics surface=$surface stage=kept_hidden")
                } else web?.release()
            }
        }
        // Bước 6b: lỗi renderer mới chuyển sang renderer tương thích; lỗi tạm thử lại đúng renderer một lần trước.
        LaunchedEffect(error) {
            val message = error ?: return@LaunchedEffect
            val step = PetRendererRecovery.next(errorKind, compatibility, sameRetries)
            Log.d("PyinccPetWeb", "PetMetrics surface=$surface stage=recovery step=${step.name.lowercase()} " +
                "kind=${errorKind.name.lowercase()} compat=$compatibility reason=${message.lineSequence().first().take(160)}")
            when (step) {
                PetRecoveryStep.RETRY_SAME -> { delay(350); sameRetries++; attempt++ }
                PetRecoveryStep.USE_COMPAT -> {
                    delay(350); compatibility = true; keeper?.compatibility = true; sameRetries = 0; attempt++
                }
                PetRecoveryStep.SHOW_ERROR -> Unit
            }
        }
        LaunchedEffect(ready, foreground, presentationSessionToken) {
            if (ready && foreground) presentedCallback(presentationSessionToken)
        }
        LaunchedEffect(web, ready, foreground, error, animation, interactionVersion, roam, allowInspection) {
            if (web == null || !ready || !foreground || error != null) return@LaunchedEffect
            var completed = false
            clock.resume(System.nanoTime())
            try { while (true) {
                val now = clock.tick(System.nanoTime())
                val selected = playback.select(animation, interactionVersion, now)
                val body = if (isWalking) PetAnimationPresentationPolicy.walking
                    else PetAnimationLayerPolicy.body(selected, speaking)
                val jaw = PetAnimationLayerPolicy.jaw(PetAnimationLayers(body, speaking))
                web.present(JSONObject().apply {
                    put("clip", body.clip); put("speed", body.speed); put("loop", body.loop)
                    put("version", interactionVersion); put("jaw", jaw.clip); put("jawSpeed", jaw.speed)
                    put("room", roam); put("inspect", allowInspection); put("skin", currentSkin)
                    put("wear", org.json.JSONArray(currentWear))
                    currentRoom?.let { put("room3d", it); put("decor", org.json.JSONArray(currentDecor)) }
                }.toString(), interactionVersion)
                if (ready && actionInProgress && !completed && playback.isComplete(now)) {
                    completed = true; finishedCallback(interactionVersion)
                }
                delay(50)
            } } finally { clock.pause() }
        }
        LaunchedEffect(web, ready, foreground) {
            if (web != null && !ready && foreground) {
                // CPU/software WebGL cold loads measured over 30 seconds on Android.
                // Keep a bounded deadline; explicit loader/renderer failures still fail immediately.
                delay(120_000)
                if (!ready && error == null) fail(PetFailureKind.TRANSIENT, labels.tooSlow)
            }
        }
        Box(modifier) {
            if (web != null && error == null) AndroidView(factory = {
                (web.parent as? android.view.ViewGroup)?.removeView(web)
                web
            }, modifier = Modifier.fillMaxSize())
            if (!ready || error != null || web == null) Column(
                Modifier.align(Alignment.Center).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (error != null || web == null) {
                    Text(error ?: labels.noWebView)
                    Button(onClick = { sameRetries = 0; attempt++ }) { Text(labels.retry) }
                } else { CircularProgressIndicator(); Text(labels.loading) }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
internal class LocalPetWebView(
    context: Context, private val compatibility: Boolean, private val surface: String, private val petId: String,
    private val highQuality: Boolean = false,
) : WebView(context) {
    companion object { private val nextTraceId = AtomicInteger() }
    private val traceId = nextTraceId.incrementAndGet()
    private val trace = "surface=$surface pet=$petId instance=$traceId rendererHint=${if (compatibility) "cpu" else "auto"} quality=${if (highQuality) "high" else "standard"}"
    var onReady: () -> Unit = {}
    var onFailure: (String) -> Unit = {}
    var onTap: (Double?) -> Unit = {}
    var onLongPress: () -> Unit = {}
    private var disposed = false
    val isDisposed: Boolean get() = disposed
    /** Trang 3D đã vẽ khung đầu và chưa lỗi; dùng khi giữ Pet lại giữa các tab. */
    var isReady = false
        private set
    /** Đã báo lỗi (kể cả lúc đang ẩn): không dùng lại, tải trang mới. */
    var hasFailed = false
        private set
    private var loaded = false
    private var started = false
    private var active = false
    private var payload = ""
    private var sent = ""
    private var startedAtMs = 0L
    private var requestedVersion = -1
    private fun mark(stage: String) {
        com.pyincc.pet.diagnostics.CrashReport.mark("pet3d_$stage")
        if (startedAtMs != 0L) Log.d("PyinccPetWeb", "PetMetrics $trace stage=$stage elapsedMs=${SystemClock.elapsedRealtime() - startedAtMs}")
    }
    private val loader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context)).build()

    init {
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
        setBackgroundColor(AndroidColor.TRANSPARENT)
        isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            allowFileAccess = false; allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            setSupportMultipleWindows(false)
        }
        addJavascriptInterface(Bridge(), "PetNative")
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                Log.d("PyinccPetWeb", "$trace ${message.messageLevel()}: ${message.message()} @${message.lineNumber()}")
                // Console resource errors (including favicon) are diagnostic. The JS
                // bootstrap/model/frame checks report actual renderer failures via Bridge.
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (!disposed && (request.isForMainFrame || isAllowed(request.url))) post {
                    if (!disposed) { isReady = false; hasFailed = true; onFailure("[load] Không đọc được Pet local: ${request.url.lastPathSegment} (${error.errorCode})") }
                }
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            @Deprecated("Deprecated in Android")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val uri = request.url
                if (isAllowed(uri)) loader.shouldInterceptRequest(uri)?.let { return it }
                return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) { loaded = false; isReady = false; sent = "" }
            override fun onPageFinished(view: WebView, url: String) {
                if (disposed || !isAllowed(Uri.parse(url))) return
                mark("page_finished")
                loaded = true; syncViewport(); flush(); evaluateJavascript("window.PyinccPet && window.PyinccPet.setActive($active)", null)
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                if (!disposed) {
                    loaded = false; isReady = false
                    mark("renderer_gone")
                    // Android dừng tiến trình vẽ (thường do thiếu bộ nhớ lúc đó): lỗi tạm, thử lại đúng renderer trước.
                    onFailure("[crash] Renderer WebView đã dừng. Nhấn Thử lại để tải Pet.")
                    release()
                }
                return true
            }
        }
    }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (loaded && !disposed) syncViewport()
    }
    private fun syncViewport() {
        if (disposed || width<=0 || height<=0) return
        val density = resources.displayMetrics.density
        evaluateJavascript("window.PetViewport && window.PetViewport.setSize(${width/density},${height/density})", null)
    }
    private fun isAllowed(uri: Uri): Boolean = uri.scheme == "https" &&
        uri.host == "appassets.androidplatform.net" && uri.port == -1 &&
        (uri.path?.startsWith("/assets/webpet/") == true || PetModels.isPetAssetRequest(uri.path)) &&
        uri.query == null
    fun start() { if (!started && !disposed) {
        started = true; startedAtMs = SystemClock.elapsedRealtime()
        Log.d("PyinccPetWeb", "PetMetrics $trace sdk=${android.os.Build.VERSION.SDK_INT} webview=${WebViewCompat.getCurrentWebViewPackage(context)?.versionName ?: "unavailable"}")
        mark("webview_start")
        loadUrl("https://appassets.androidplatform.net/assets/webpet/index.html" + PetModels.pageHash(petId, compatibility, highQuality))
    } }
    fun present(json: String, version: Int) { if (!disposed) {
        if (version != requestedVersion) {
            requestedVersion = version
            Log.d("PyinccPetWeb", "PetMetrics $trace stage=clip_requested version=$version elapsedMs=${SystemClock.elapsedRealtime() - startedAtMs}")
        }
        payload = json; flush()
    } }
    private fun flush() {
        if (disposed || !loaded || payload.isEmpty() || payload == sent) return
        sent = payload
        evaluateJavascript("window.PyinccPet && window.PyinccPet.receive($payload)", null)
    }
    fun setForeground(value: Boolean) {
        if (disposed) return
        active = value
        if (value) onResume()
        if (loaded) evaluateJavascript("window.PyinccPet && window.PyinccPet.setActive($value)", null)
        if (!value) onPause()
    }
    fun release() {
        if (disposed) return
        disposed = true
        onReady = {}; onFailure = {}; onTap = {}; onLongPress = {}
        removeJavascriptInterface("PetNative"); stopLoading(); onPause()
        (parent as? android.view.ViewGroup)?.removeView(this)
        removeAllViews(); destroy()
    }
    private inner class Bridge {
        @JavascriptInterface fun ready(ignored: String) { post { if (!disposed) { mark("native_ready"); isReady = true; flush(); onReady() } } }
        @JavascriptInterface fun failed(message: String) { post { if (!disposed) { isReady = false; hasFailed = true; onFailure(message.take(400) + "\nWebView: " + (WebViewCompat.getCurrentWebViewPackage(context)?.versionName ?: "không xác định")) } } }
        // 26/12/2026: trang 3D gửi độ cao chỗ chạm ("0.62"), trống khi không rõ (webpet/pet.js).
        @JavascriptInterface fun tapped(height: String) { post { if (!disposed && active) onTap(com.pyincc.pet.petlife.KittyTouchPolicy.parseHeight(height)) } }
        @JavascriptInterface fun longPressed(ignored: String) { post { if (!disposed && active) onLongPress() } }
    }
}
