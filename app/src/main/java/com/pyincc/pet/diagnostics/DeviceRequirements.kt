package com.pyincc.pet.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Cấu hình tối thiểu: Android 10 và RAM 3 GB (28/12/2026, chủ dự án chọn "Hạ xuống 3 GB" sau khi máy Android 10 RAM 3 GB
 * chạy tốt uat-28, uat-31 mà bị chặn ở mốc 4 GB đặt ngày 18/12). Android 10 do minSdk 29 chặn sẵn khi cài. RAM đọc lúc mở
 * app: máy 3 GB thường báo 2,7–3,0 tỷ byte vì hệ thống giữ một phần, máy 2 GB báo khoảng 1,8–1,9 tỷ byte, nên mốc là
 * 2,5 tỷ byte. Thiếu thì app chỉ hiện màn báo, không chạy Pet.
 */
object DeviceRequirements {
    const val MIN_SDK = 29
    const val MIN_TOTAL_RAM_BYTES = 2_500_000_000L

    data class Check(val sdk: Int, val totalRamBytes: Long) {
        val sdkOk: Boolean get() = sdk >= MIN_SDK
        /** totalRamBytes <= 0: máy không trả về số RAM, không chặn oan. */
        val ramOk: Boolean get() = totalRamBytes <= 0 || totalRamBytes >= MIN_TOTAL_RAM_BYTES
        val ok: Boolean get() = sdkOk && ramOk
        /** RAM hiển thị cho người dùng, làm tròn 1 chữ số (GB = tỷ byte, như hộp máy ghi). */
        val ramGb: String get() = String.format(Locale.ROOT, "%.1f", totalRamBytes / 1_000_000_000.0)
    }

    fun read(context: Context): Check {
        val total = runCatching {
            val info = ActivityManager.MemoryInfo()
            (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(info)
            info.totalMem
        }.getOrDefault(0L)
        return Check(Build.VERSION.SDK_INT, total)
    }

    /** Lời báo theo ngôn ngữ máy (màn này hiện trước khi app nạp gói ngôn ngữ). */
    fun message(check: Check, language: String = Locale.getDefault().language): Pair<String, String> = when (language) {
        "vi" -> "Máy chưa đủ cấu hình để chạy Kitty Pet" to
            "Kitty Pet cần Android 10 trở lên và RAM 3 GB. Máy này: Android SDK ${check.sdk}, RAM khoảng ${check.ramGb} GB."
        "zh" -> "设备配置不足，无法运行 Kitty Pet" to
            "Kitty Pet 需要 Android 10 及以上和 3 GB 内存。本机：Android SDK ${check.sdk}，内存约 ${check.ramGb} GB。"
        else -> "This phone can't run Kitty Pet" to
            "Kitty Pet needs Android 10 or later and 3 GB of RAM. This phone: Android SDK ${check.sdk}, about ${check.ramGb} GB RAM."
    }
}

@Composable
fun DeviceTooWeakScreen(check: DeviceRequirements.Check) {
    val (title, detail) = DeviceRequirements.message(check)
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF6F3FB)).safeDrawingPadding().padding(24.dp).testTag("device_too_weak"),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🐱", fontSize = 56.sp)
        Text(title, color = Color(0xFF2E2A5A), fontSize = 22.sp, textAlign = TextAlign.Center)
        Text(detail, color = Color(0xFF5B567A), fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}
