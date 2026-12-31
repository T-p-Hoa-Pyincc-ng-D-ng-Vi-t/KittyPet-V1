package com.pyincc.pet.voice

import org.junit.Assert.*
import org.junit.Test

class RecognitionAttemptDiagnosticsTest {
    @Test fun `numeric error and blank final have distinct once only summaries`() {
        val error = RecognitionAttemptDiagnostics(3L, RecognitionSession.Engine.ON_DEVICE)
        val summary = error.finish("error:7", suspended = false, released = false)!!
        assertTrue(summary.contains("outcome=error:7"))
        assertTrue(summary.contains("generation=3 engine=ON_DEVICE"))
        assertTrue(summary.contains("suspended=false released=false"))
        assertNull(error.finish("cancel", suspended = true, released = false))

        val blank = RecognitionAttemptDiagnostics(4L, RecognitionSession.Engine.SYSTEM)
            .finish("blank_final", suspended = false, released = false)!!
        assertTrue(blank.contains("outcome=blank_final"))
        assertFalse(blank.contains("outcome=error:7"))
        assertTrue(blank.contains("rmsSamples=0"))
        assertTrue(blank.contains("rmsMin=null rmsMax=null"))
        assertFalse(blank.contains("no_audio"))
    }

    @Test fun `optional callbacks are metadata and non finite RMS is ignored`() {
        val trace = RecognitionAttemptDiagnostics(1L, RecognitionSession.Engine.SYSTEM)
        trace.ready = true
        trace.began = true
        trace.ended = true
        listOf(Float.NaN, Float.POSITIVE_INFINITY, -2f, 7f, 3f).forEach(trace::rms)
        val summary = trace.finish("suspended", suspended = true, released = false)!!
        assertTrue(summary.contains("ready=true began=true ended=true"))
        assertTrue(summary.contains("rmsSamples=3 rmsMin=-2.0 rmsMax=7.0"))
        assertTrue(summary.contains("suspended=true released=false"))
    }

    @Test fun `short summary explains how the turn ended for the settings log`() {
        val noMatch = RecognitionAttemptDiagnostics(5L, RecognitionSession.Engine.SYSTEM)
        noMatch.began = true
        listOf(-2f, 8.26f).forEach(noMatch::rms)
        assertEquals("Kết thúc: Android báo không khớp (lỗi 7) · tiếng to nhất 8.3 dB", noMatch.shortSummary("error:7"))

        val silent = RecognitionAttemptDiagnostics(6L, RecognitionSession.Engine.SYSTEM)
        assertEquals(
            "Kết thúc: hết giờ chờ 12s · không đo được âm lượng · Android chưa thấy giọng",
            silent.shortSummary("capture_timeout:12000ms"),
        )
        silent.began = true
        assertEquals("Kết thúc: dùng chữ đã nghe được · không đo được âm lượng", silent.shortSummary("partial_stable"))
        assertEquals("Kết thúc: Android trả kết quả rỗng · không đo được âm lượng", silent.shortSummary("blank_final"))
    }
}
