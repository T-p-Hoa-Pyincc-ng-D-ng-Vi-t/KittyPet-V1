package com.pyincc.pet.diagnostics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Màn hình báo lỗi lần trước (chỉ hiện một lần): người kiểm chụp màn hình hoặc sao chép gửi lại. */
@Composable
fun CrashReportScreen(report: String, onContinue: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(Color(0xFF1E1B2E)).safeDrawingPadding().padding(16.dp).testTag("crash_report"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Lần trước app bị đóng vì lỗi", color = Color.White, fontSize = 20.sp)
        Text("Bạn chụp màn hình này (hoặc bấm Sao chép) gửi lại để sửa đúng chỗ.", color = Color(0xFFCFC8E8), fontSize = 14.sp)
        Text(
            report,
            color = Color(0xFFFFE0A3), fontSize = 11.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Pyincc crash", report))
                Toast.makeText(context, "Đã sao chép", Toast.LENGTH_SHORT).show()
            }) { Text("Sao chép") }
            Button(onClick = onContinue) { Text("Mở app") }
        }
    }
}
