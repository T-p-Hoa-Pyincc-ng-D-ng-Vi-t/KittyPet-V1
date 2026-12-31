package com.pyincc.pet.ui

import com.pyincc.pet.presence.PetPresence
import kotlin.math.roundToInt

internal data class HomeResponsiveMetrics(
    val horizontalPaddingDp: Int,
    val topPaddingDp: Int,
    val micSizeDp: Int,
    val floatingBottomDp: Int,
)

internal object HomeResponsivePolicy {
    fun measure(widthDp: Int, heightDp: Int): HomeResponsiveMetrics =
        if (widthDp < 360 || heightDp < 600) HomeResponsiveMetrics(10, 8, 50, 12)
        else HomeResponsiveMetrics(12, 10, 56, 18)
}

internal object PetOverlaySizing {
    fun sizePx(shortEdgePx: Int, density: Float): Int {
        val safeDensity = density.coerceAtLeast(1f)
        // Chủ dự án 10/12/2026: ra ngoài Pet to hơn (Home giữ nguyên cỡ trong phòng).
        val minimum = (180f * safeDensity).roundToInt()
        val maximum = (300f * safeDensity).roundToInt()
        return (shortEdgePx * .75f).roundToInt().coerceIn(minimum, maximum)
    }

    /** Chủ dự án 14/12/2026: khung quanh Pet ngoài Home cao thêm một chút (bề ngang giữ nguyên). */
    const val HEIGHT_RATIO = 1.05f

    fun heightPx(sizePx: Int): Int = (sizePx * HEIGHT_RATIO).roundToInt()
}

internal object InAppPetVisibility {
    fun shouldRender(presence: PetPresence): Boolean = presence == PetPresence.HOME
}
