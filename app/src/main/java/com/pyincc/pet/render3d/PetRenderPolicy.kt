package com.pyincc.pet.render3d

/**
 * Bước 6b (21/12/2026): máy yếu không kéo máy mạnh xuống.
 *
 * - Chỉ lỗi renderer (cú pháp JS, không tạo được WebGL, khung hình trống) mới chuyển sang renderer tương thích.
 *   Lỗi tạm (đọc file, renderer WebView bị Android dừng, tải quá lâu, lỗi không rõ) thử lại đúng renderer đang dùng
 *   một lần; lần hai vẫn lỗi mới chuyển sang renderer tương thích.
 * - Mức đồ họa cao: chỉ máy RAM từ 6 GB và WebView từ Chrome 100, người dùng tắt được trong Cài đặt.
 *   Chỉ đổi cách vẽ (bóng mềm, nét theo màn hình, sáng hơn), không thêm việc chạy nền.
 */
enum class PetFailureKind { RENDERER, TRANSIENT }

enum class PetRecoveryStep { RETRY_SAME, USE_COMPAT, SHOW_ERROR }

object PetRendererRecovery {
    /** Trang 3D gửi lỗi dạng "[loại] lời báo"; lời báo cũ không có loại thì coi là lỗi renderer như trước. */
    private val prefix = Regex("^\\[([a-z]{1,16})] ")

    fun parse(raw: String): Pair<PetFailureKind, String> {
        val match = prefix.find(raw) ?: return PetFailureKind.RENDERER to raw
        val kind = when (match.groupValues[1]) {
            "renderer", "frame" -> PetFailureKind.RENDERER
            else -> PetFailureKind.TRANSIENT
        }
        return kind to raw.substring(match.range.last + 1)
    }

    fun next(kind: PetFailureKind, compatibility: Boolean, sameRetries: Int): PetRecoveryStep = when {
        compatibility -> if (kind == PetFailureKind.TRANSIENT && sameRetries < 1) PetRecoveryStep.RETRY_SAME else PetRecoveryStep.SHOW_ERROR
        kind == PetFailureKind.RENDERER -> PetRecoveryStep.USE_COMPAT
        sameRetries < 1 -> PetRecoveryStep.RETRY_SAME
        else -> PetRecoveryStep.USE_COMPAT
    }
}

enum class PetRenderQuality { STANDARD, HIGH }

object PetRenderQualityPolicy {
    /** Máy 6 GB thường báo 5,4–5,8 tỷ byte (hệ thống giữ một phần); máy 4 GB báo 3,6–3,8 tỷ byte. */
    const val HIGH_MIN_RAM_BYTES = 5_200_000_000L
    const val HIGH_MIN_WEBVIEW_MAJOR = 100

    /** "120.0.6099.230" → 120; không đọc được thì 0 (coi như WebView cũ). */
    fun webViewMajor(versionName: String?): Int =
        versionName?.substringBefore('.')?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0

    fun deviceSupportsHigh(totalRamBytes: Long, webViewMajor: Int): Boolean =
        totalRamBytes >= HIGH_MIN_RAM_BYTES && webViewMajor >= HIGH_MIN_WEBVIEW_MAJOR

    fun choose(deviceSupportsHigh: Boolean, userAllowsHigh: Boolean): PetRenderQuality =
        if (deviceSupportsHigh && userAllowsHigh) PetRenderQuality.HIGH else PetRenderQuality.STANDARD
}

/** Chữ trên khung Pet; Home truyền chữ theo ngôn ngữ app, Pet ngoài Home truyền chữ từ gói ngôn ngữ đã nạp. */
data class PetFrameLabels(
    val loading: String = "Đang tải Pet local…",
    val retry: String = "Thử lại",
    val noWebView: String = "Không khởi tạo được Android System WebView.",
    val tooSlow: String = "Pet 3D tải quá lâu. Nhấn Thử lại để tải lại Pet local.",
)
