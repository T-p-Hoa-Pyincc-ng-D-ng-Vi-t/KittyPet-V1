package com.pyincc.pet.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.pyincc.pet.BuildConfig
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate

/**
 * Gemini qua Firebase AI Logic cho Android (23/12/2026, chủ dự án: "cả android nữa",).
 * Giống bản iOS Demo: không gắn key ở client (key Gemini do Firebase giữ), App Check chặn app lạ, chỉ gọi khi PyinccCore AI
 * offline không trả lời được, mỗi máy tối đa [dailyLimit] câu/ngày, mỗi câu tối đa 256 token.
 * Không có `app/google-services.json` (CI ghi từ secret GOOGLE_SERVICES_JSON) thì phần này tắt, app chạy offline như cũ.
 * Bản thử (debuggable) dùng mã debug App Check: mỗi máy có mã riêng, hiện trong Cài đặt để chủ dự án thêm vào Firebase.
 */
object PetCloudAi {
    private const val TAG = "PetCloudAi"
    private const val PREFS = "pet_cloud_ai"
    private const val KEY_DAY = "day"
    private const val KEY_COUNT = "count"
    private const val TIMEOUT_MS = 12_000L

    val dailyLimit: Int = BuildConfig.KITTY_CLOUD_DAILY_LIMIT

    @Volatile private var model: GenerativeModel? = null
    @Volatile private var app: FirebaseApp? = null
    private var appContext: Context? = null

    /** Gọi một lần khi app mở. Không có cấu hình Firebase thì không làm gì. */
    fun init(context: Context) {
        if (model != null || !BuildConfig.KITTY_CLOUD_CONFIGURED) return
        appContext = context.applicationContext
        try {
            val firebase = FirebaseApp.initializeApp(context.applicationContext) ?: run {
                Log.i(TAG, "cloud configured=no")
                return
            }
            FirebaseAppCheck.getInstance(firebase).installAppCheckProviderFactory(
                if (BuildConfig.DEBUG) DebugAppCheckProviderFactory.getInstance()
                else PlayIntegrityAppCheckProviderFactory.getInstance(),
            )
            app = firebase
            model = Firebase.ai(app = firebase, backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = BuildConfig.KITTY_CLOUD_MODEL,
                generationConfig = generationConfig {
                    temperature = 0.8f
                    maxOutputTokens = 256
                },
            )
            Log.i(TAG, "cloud configured=yes model=${BuildConfig.KITTY_CLOUD_MODEL} appcheck=${if (BuildConfig.DEBUG) "debug" else "playintegrity"}")
        } catch (e: Exception) {
            Log.w(TAG, "cloud init failed: ${e.javaClass.simpleName}")
            model = null
        }
    }

    /** Có Gemini và còn lượt hôm nay. */
    fun ready(): Boolean = model != null && usedToday() < dailyLimit && online()

    private fun online(): Boolean {
        val cm = appContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun usedToday(): Int {
        val prefs = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return 0
        return if (prefs.getString(KEY_DAY, null) == LocalDate.now().toString()) prefs.getInt(KEY_COUNT, 0) else 0
    }

    private fun countOne() {
        val prefs = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return
        val today = LocalDate.now().toString()
        val used = if (prefs.getString(KEY_DAY, null) == today) prefs.getInt(KEY_COUNT, 0) else 0
        prefs.edit().putString(KEY_DAY, today).putInt(KEY_COUNT, used + 1).apply()
    }

    /** Hỏi Gemini. null = không trả lời được (mạng, App Check, hết lượt, quá 12 giây); khi đó Pet trả lời offline. */
    suspend fun ask(question: String, petName: String, address: com.pyincc.pet.petlife.KittyAddress? = null): String? {
        val m = model ?: return null
        if (usedToday() >= dailyLimit) {
            Log.i(TAG, "cloud capped")
            return null
        }
        countOne()
        // 26/12/2026 (như bản iPhone 0.5.6, PetCloudAI.swift): gọi chủ đúng cách chủ chọn, biết giới tính và tuổi.
        // Câu của chủ gửi nguyên văn, không thay chữ.
        val rules = """
            Bạn là $petName, một chú mèo hồng dễ thương trong app Kitty Pet, đang nói chuyện với chủ (gọi là Sen).
            Trả lời bằng tiếng Việt, tối đa 2 câu ngắn, giọng vui vẻ, thân thiện, phù hợp mọi lứa tuổi.
            Không bịa thông tin; không chắc thì nói là chưa biết. Không xin thông tin cá nhân.
        """.trimIndent()
        val prompt = (address?.let { it.apply(rules) + " " + it.promptNote } ?: rules) +
            "\nCâu của chủ: ${question.take(400)}"
        return try {
            val text = withTimeoutOrNull(TIMEOUT_MS) { m.generateContent(prompt).text }?.trim()?.takeIf { it.isNotEmpty() }
            Log.i(TAG, "cloud answered=${if (text != null) "yes" else "no"}")
            text
        } catch (e: Exception) {
            Log.w(TAG, "cloud answered=no error=${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * Mã debug App Check của máy này (chỉ bản thử). Chủ dự án thêm mã vào Firebase > App Check > app Android > Manage debug
     * tokens để máy này gọi được Gemini. Mã do thư viện App Check tự tạo lần đầu và lưu trên máy; app không gửi đi đâu.
     */
    fun debugToken(): String? {
        if (!BuildConfig.DEBUG) return null
        val context = appContext ?: return null
        val firebase = app ?: return null
        return context.getSharedPreferences("com.google.firebase.appcheck.debug.store.${firebase.persistenceKey}", Context.MODE_PRIVATE)
            .getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
    }
}
