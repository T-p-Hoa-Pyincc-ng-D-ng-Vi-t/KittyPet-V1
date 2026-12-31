package com.pyincc.pet.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bước 3 (18/12/2026, hạ mốc 28/12/2026): Android 10 trở lên, RAM 3 GB; máy yếu hơn chỉ thấy màn báo. */
class DeviceRequirementsTest {
    @Test fun `a 4 GB Android 10 phone runs the app`() {
        assertTrue(DeviceRequirements.Check(29, 3_650_000_000L).ok)
        assertTrue(DeviceRequirements.Check(34, 7_600_000_000L).ok)
    }

    @Test fun `a 3 GB Android 10 phone runs the app`() {
        // Máy 3 GB báo 2,7–3,0 tỷ byte (28/12/2026: chủ dự án chọn hạ mốc xuống 3 GB).
        assertTrue(DeviceRequirements.Check(29, 2_700_000_000L).ok)
        assertTrue(DeviceRequirements.Check(29, 2_900_000_000L).ok)
    }

    @Test fun `a 2 GB phone or Android 9 is told the phone is not enough`() {
        assertFalse(DeviceRequirements.Check(29, 1_900_000_000L).ok)
        assertFalse(DeviceRequirements.Check(28, 6_000_000_000L).ok)
    }

    @Test fun `a phone that reports no RAM figure is not blocked by mistake`() {
        assertTrue(DeviceRequirements.Check(29, 0L).ok)
    }

    @Test fun `the message names what is needed and what the phone has`() {
        val (title, detail) = DeviceRequirements.message(DeviceRequirements.Check(29, 1_900_000_000L), "vi")
        assertEquals("Máy chưa đủ cấu hình để chạy Kitty Pet", title)
        assertTrue(detail.contains("Android 10") && detail.contains("3 GB") && detail.contains("1.9 GB"))
        assertTrue(DeviceRequirements.message(DeviceRequirements.Check(29, 1_900_000_000L), "en").first.contains("Kitty Pet"))
    }

    @Test fun `build file and the requirement agree on Android 10`() {
        val gradle = sequenceOf(java.io.File("build.gradle.kts"), java.io.File("app/build.gradle.kts"))
            .first { it.isFile && it.readText().contains("minSdk") }.readText()
        assertTrue(gradle.contains("minSdk = ${DeviceRequirements.MIN_SDK}"))
    }
}
