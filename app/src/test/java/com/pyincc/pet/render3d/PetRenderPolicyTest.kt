package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bước 6b (21/12/2026): máy yếu đi đường phụ, máy mạnh giữ đường đầy đủ và đẹp hơn. */
class PetRenderPolicyTest {
    @Test fun onlyRendererProblemsDowngradeAStrongPhoneToTheCompatibleRenderer() {
        assertEquals(PetRecoveryStep.USE_COMPAT, PetRendererRecovery.next(PetFailureKind.RENDERER, compatibility = false, sameRetries = 0))
        assertEquals(PetRecoveryStep.RETRY_SAME, PetRendererRecovery.next(PetFailureKind.TRANSIENT, compatibility = false, sameRetries = 0))
        // Lỗi tạm lặp lại lần hai mới chuyển, để máy thật sự không chạy được vẫn có Pet.
        assertEquals(PetRecoveryStep.USE_COMPAT, PetRendererRecovery.next(PetFailureKind.TRANSIENT, compatibility = false, sameRetries = 1))
    }

    @Test fun theCompatibleRendererRetriesATransientErrorOnceThenShowsRetry() {
        assertEquals(PetRecoveryStep.RETRY_SAME, PetRendererRecovery.next(PetFailureKind.TRANSIENT, compatibility = true, sameRetries = 0))
        assertEquals(PetRecoveryStep.SHOW_ERROR, PetRendererRecovery.next(PetFailureKind.TRANSIENT, compatibility = true, sameRetries = 1))
        assertEquals(PetRecoveryStep.SHOW_ERROR, PetRendererRecovery.next(PetFailureKind.RENDERER, compatibility = true, sameRetries = 0))
    }

    @Test fun pageFailuresCarryTheirKind() {
        assertEquals(PetFailureKind.RENDERER to "WebGL", PetRendererRecovery.parse("[renderer] WebGL"))
        assertEquals(PetFailureKind.RENDERER to "trống", PetRendererRecovery.parse("[frame] trống"))
        assertEquals(PetFailureKind.TRANSIENT to "GLB", PetRendererRecovery.parse("[load] GLB"))
        assertEquals(PetFailureKind.TRANSIENT to "dừng", PetRendererRecovery.parse("[crash] dừng"))
        assertEquals(PetFailureKind.TRANSIENT to "x", PetRendererRecovery.parse("[unknown] x"))
        // Lời báo cũ không có loại: giữ cách cũ (coi là lỗi renderer).
        assertEquals(PetFailureKind.RENDERER to "Lỗi cũ", PetRendererRecovery.parse("Lỗi cũ"))
    }

    @Test fun highQualityNeedsSixGigabytesAndAModernWebView() {
        val ram4 = 3_700_000_000L; val ram6 = 5_500_000_000L; val ram8 = 7_600_000_000L
        assertFalse(PetRenderQualityPolicy.deviceSupportsHigh(ram4, 131))
        assertFalse(PetRenderQualityPolicy.deviceSupportsHigh(ram6, 99))
        assertFalse(PetRenderQualityPolicy.deviceSupportsHigh(0L, 131))
        assertTrue(PetRenderQualityPolicy.deviceSupportsHigh(ram6, 100))
        assertTrue(PetRenderQualityPolicy.deviceSupportsHigh(ram8, 131))
    }

    @Test fun theUserCanTurnHighQualityOffAndAWeakPhoneNeverGetsIt() {
        assertEquals(PetRenderQuality.HIGH, PetRenderQualityPolicy.choose(deviceSupportsHigh = true, userAllowsHigh = true))
        assertEquals(PetRenderQuality.STANDARD, PetRenderQualityPolicy.choose(deviceSupportsHigh = true, userAllowsHigh = false))
        assertEquals(PetRenderQuality.STANDARD, PetRenderQualityPolicy.choose(deviceSupportsHigh = false, userAllowsHigh = true))
    }

    @Test fun webViewMajorVersionIsReadFromTheVersionName() {
        assertEquals(131, PetRenderQualityPolicy.webViewMajor("131.0.6778.135"))
        assertEquals(74, PetRenderQualityPolicy.webViewMajor("74.0.3729.185"))
        assertEquals(0, PetRenderQualityPolicy.webViewMajor(null))
        assertEquals(0, PetRenderQualityPolicy.webViewMajor("unknown"))
    }

    @Test fun theCompatibleRendererNeverAsksForHighQuality() {
        assertEquals("#hq&pet=kitty", PetModels.pageHash("kitty", compatibility = false, highQuality = true))
        assertEquals("#cpu&pet=kitty", PetModels.pageHash("kitty", compatibility = true, highQuality = true))
        assertEquals("#pet=kitty", PetModels.pageHash("kitty", compatibility = false))
    }
}
