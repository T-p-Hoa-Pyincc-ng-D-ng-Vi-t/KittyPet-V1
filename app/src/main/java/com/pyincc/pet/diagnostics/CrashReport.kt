package com.pyincc.pet.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Ghi lại lỗi làm app đóng đột ngột, để lần mở sau hiện cho người kiểm (UAT) chụp màn hình gửi lại.
 * Không gửi đi đâu, không cần quyền. Lỗi Java: bắt bằng UncaughtExceptionHandler.
 * Lỗi native (WebView/GPU): Android 11+ cho đọc lý do thoát của lần chạy trước (ApplicationExitInfo).
 */
object CrashReport {
    private const val FILE = "last_crash.txt"
    private const val PREFS = "pyincc_crash_report"
    private const val KEY_SEEN = "exit_seen_ms"
    private const val TRAIL = "last_run_steps.txt"
    @Volatile private var installed = false
    @Volatile private var trailFile: File? = null
    private var previousTrail: List<String> = emptyList()

    /** Ghi một bước khởi động (ghi ngay xuống file) để biết app dừng ở bước nào, kể cả lỗi native. */
    fun mark(step: String) {
        val f = trailFile ?: return
        runCatching { f.appendText("${System.currentTimeMillis() % 100_000_000} $step\n") }
    }

    /** Các bước "dừng sạch": app vào nền hoặc Pet ngoài màn hình tắt đúng cách. */
    private val CLEAN = setOf("stopped", "outhome_stopped")

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val trail = File(app.filesDir, TRAIL)
        previousTrail = runCatching { if (trail.isFile) trail.readLines().takeLast(25) else emptyList() }.getOrDefault(emptyList())
        runCatching { trail.writeText("") }
        trailFile = trail
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val sw = StringWriter(); error.printStackTrace(PrintWriter(sw))
                File(app.filesDir, FILE).writeText(
                    "App ${versionName(app)} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                        "Luồng: ${thread.name}\n\n" + sw.toString().take(12_000),
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** Báo cáo lỗi của lần chạy trước (nếu có); đọc xong thì xóa để chỉ hiện một lần. */
    fun takeLastReport(context: Context): String? {
        val app = context.applicationContext
        val file = File(app.filesDir, FILE)
        val java = runCatching { if (file.isFile) file.readText().also { file.delete() } else null }.getOrNull()
        val native = runCatching { nativeExit(app) }.getOrNull()
        val lastStep = previousTrail.lastOrNull()?.substringAfter(' ')
        val abrupt = previousTrail.isNotEmpty() && lastStep !in CLEAN
        val steps = if (java != null || native != null || abrupt) {
            "Các bước lần chạy trước (bước cuối là chỗ app dừng):\n" + previousTrail.joinToString("\n")
        } else null
        if (java == null && native == null && !abrupt) return null
        val head = if (java == null && native == null) "App dừng đột ngột lần trước ở bước: $lastStep · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}" else null
        return listOfNotNull(head, java, native, steps).joinToString("\n\n").takeIf { it.isNotBlank() }
    }

    private fun nativeExit(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seen = prefs.getLong(KEY_SEEN, 0L)
        val am = context.getSystemService(ActivityManager::class.java) ?: return null
        val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
        prefs.edit().putLong(KEY_SEEN, maxOf(exits.firstOrNull()?.timestamp ?: 0L, System.currentTimeMillis())).apply()
        // Lần đầu (máy mới cài): chỉ xét lỗi xảy ra trong 10 phút gần đây, không báo lỗi của bản cũ.
        val since = if (seen == 0L) System.currentTimeMillis() - 10 * 60_000L else seen
        val crash = exits.firstOrNull {
            it.timestamp > since && (it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE || it.reason == ApplicationExitInfo.REASON_CRASH)
        } ?: return null
        if (crash.reason == ApplicationExitInfo.REASON_CRASH) return null // lỗi Java đã có ở file trên
        val trace = runCatching {
            crash.traceInputStream?.use { input ->
                // Tombstone dạng protobuf: lấy các chuỗi đọc được (tên thư viện .so, hàm, thông điệp abort).
                val text = String(input.readBytes().map { b -> if (b in 32..126) b else 10 }.toByteArray())
                text.lines().map { it.trim() }.filter { it.length >= 6 }
                    .filter { l -> listOf(".so", "abort", "signal", "SIG", "Fatal", "fault", "GLES", "vulkan", "chromium", "webview").any { l.contains(it, true) } }
                    .distinct().take(40).joinToString("\n")
            }
        }.getOrNull().orEmpty()
        return "Lỗi native (WebView/đồ họa) · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "Tiến trình: ${crash.processName} · ${crash.description.orEmpty()}\n$trace"
    }

    private fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()
}
