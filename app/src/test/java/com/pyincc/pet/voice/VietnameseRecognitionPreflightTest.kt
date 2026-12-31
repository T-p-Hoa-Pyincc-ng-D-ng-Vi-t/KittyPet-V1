package com.pyincc.pet.voice

import org.junit.Assert.*
import org.junit.Test
import com.pyincc.pet.localization.UiLanguage

class VietnameseRecognitionPreflightTest {
    @Test fun `legacy Android prefers system unless on device is the only service`() {
        for (api in listOf(31, 32)) {
            assertEquals(RecognitionSession.Engine.SYSTEM, VietnameseRecognitionPolicy.initialEngine(api, true, true))
            assertEquals(RecognitionSession.Engine.ON_DEVICE, VietnameseRecognitionPolicy.initialEngine(api, true, false))
            assertEquals(RecognitionSession.Engine.SYSTEM, VietnameseRecognitionPolicy.initialEngine(api, false, true))
            assertNull(VietnameseRecognitionPolicy.initialEngine(api, false, false))
        }
        assertEquals(RecognitionSession.Engine.SYSTEM, VietnameseRecognitionPolicy.initialEngine(24, false, true))
    }

    @Test fun `query capable Android selects on device for preflight and handles missing services`() {
        for (api in listOf(33, 34, 37)) {
            assertEquals(RecognitionSession.Engine.ON_DEVICE, VietnameseRecognitionPolicy.initialEngine(api, true, true))
            assertEquals(RecognitionSession.Engine.ON_DEVICE, VietnameseRecognitionPolicy.initialEngine(api, true, false))
            assertEquals(RecognitionSession.Engine.SYSTEM, VietnameseRecognitionPolicy.initialEngine(api, false, true))
            assertNull(VietnameseRecognitionPolicy.initialEngine(api, false, false))
        }
    }

    @Test fun `only installed Vietnamese or Vietnamese Vietnam qualifies`() {
        for (language in listOf("vi", "vi-VN", "VI-vn", "vi_VN")) {
            assertTrue(language, VietnameseRecognitionPolicy.hasInstalledVietnamese(listOf("en-US", language)))
        }
        for (languages in listOf(emptyList(), listOf("en-US"), listOf("vi-US"), listOf("vietnamese"))) {
            assertFalse(VietnameseRecognitionPolicy.hasInstalledVietnamese(languages))
        }
    }

    @Test fun `installed language must match the selected speech locale`() {
        assertTrue(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.ENGLISH, listOf("en-US")))
        assertFalse(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.ENGLISH, listOf("vi-VN")))
        assertTrue(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.CHINESE_SIMPLIFIED, listOf("zh-CN")))
        assertTrue(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.CHINESE_SIMPLIFIED, listOf("cmn-Hans-CN")))
        assertFalse(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.CHINESE_SIMPLIFIED, listOf("zh-Hant-TW")))
        assertFalse(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.CHINESE_SIMPLIFIED, listOf("zh-TW")))
        assertFalse(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.CHINESE_SIMPLIFIED, listOf("zh")))
        assertFalse(VietnameseRecognitionPolicy.hasInstalled(UiLanguage.VIETNAMESE, listOf("en-US", "zh-CN")))
    }

    @Test fun `preflight rejects a different installed language without starting audio`() {
        var starts = 0
        var handoffs = 0
        val gate = VietnameseRecognitionPreflight(
            language = UiLanguage.CHINESE_SIMPLIFIED,
            isCurrent = { true },
            scheduleTimeout = { {} },
            startAudio = { starts++ },
            useSystem = { handoffs++ },
        )
        gate.check { answer -> answer(listOf("vi-VN", "en-US")) }
        assertEquals(0, starts)
        assertEquals(1, handoffs)
    }

    private class Pending(val fire: () -> Unit) { var removed = false }
    private class Probe {
        var current = true
        var starts = 0
        var handoffs = 0
        var requests = 0
        lateinit var answer: (List<String>?) -> Unit
        val timers = mutableListOf<Pending>()
        val gate = VietnameseRecognitionPreflight(
            isCurrent = { current },
            scheduleTimeout = { callback ->
                val timer = Pending(callback).also { timers += it }
                val remove: () -> Unit = { timer.removed = true }
                remove
            },
            startAudio = { starts++ },
            useSystem = { handoffs++ },
        )
        fun check() = gate.check { callback -> requests++; answer = callback }
    }

    @Test fun `no audio until installed language is verified and completion is once only`() {
        val probe = Probe()
        probe.check()
        assertEquals(0, probe.starts)
        assertEquals(0, probe.handoffs)
        probe.answer(listOf("vi-VN"))
        assertEquals(1, probe.starts)
        assertTrue(probe.timers.single().removed)
        probe.answer(emptyList())
        probe.timers.single().fire()
        probe.check()
        assertEquals(1, probe.starts)
        assertEquals(0, probe.handoffs)
        assertEquals(1, probe.requests)
    }

    @Test fun `unsupported installed languages and support query errors hand off once without audio`() {
        for (languages in listOf(null, emptyList(), listOf("en-US"))) {
            val probe = Probe()
            probe.check()
            probe.answer(languages)
            probe.answer(listOf("vi"))
            assertEquals(0, probe.starts)
            assertEquals(1, probe.handoffs)
            assertTrue(probe.timers.single().removed)
        }
    }

    @Test fun `query exception and timeout hand off without starting audio`() {
        val exception = Probe()
        exception.gate.check { throw IllegalStateException("query unavailable") }
        assertEquals(1, exception.handoffs)
        assertTrue(exception.timers.single().removed)

        val timeout = Probe()
        timeout.check()
        timeout.timers.single().fire()
        timeout.answer(listOf("vi-VN"))
        timeout.timers.single().fire()
        assertEquals(1, timeout.handoffs)
        assertEquals(0, timeout.starts)
        assertTrue(timeout.timers.single().removed)
    }

    @Test fun `cancel destroy and replaced generation reject late support and timeout callbacks`() {
        val cancelled = Probe()
        cancelled.check()
        cancelled.gate.cancel()
        cancelled.gate.cancel()
        cancelled.answer(listOf("vi"))
        cancelled.timers.single().fire()
        assertTrue(cancelled.timers.single().removed)
        assertEquals(0, cancelled.starts + cancelled.handoffs)

        val replaced = Probe()
        replaced.check()
        replaced.current = false
        replaced.answer(listOf("vi-VN"))
        replaced.timers.single().fire()
        assertEquals(0, replaced.starts + replaced.handoffs)
        assertTrue(replaced.timers.single().removed)

        val inactive = Probe().also { it.current = false }
        inactive.check()
        assertEquals(0, inactive.requests)
        assertTrue(inactive.timers.isEmpty())

        val expired = Probe()
        expired.check()
        expired.current = false
        expired.timers.single().fire()
        assertEquals(0, expired.starts + expired.handoffs)

        val cancelledBeforeCheck = Probe()
        cancelledBeforeCheck.gate.cancel()
        cancelledBeforeCheck.check()
        assertEquals(0, cancelledBeforeCheck.requests)
    }

    @Test fun `preflight handoff invalidates old client before starting system and cannot repeat`() {
        val clients = mutableListOf<RecognitionSession.Engine>()
        lateinit var oldAnswer: (List<String>?) -> Unit
        lateinit var session: RecognitionSession
        var starts = 0
        var destroyed = 0
        session = RecognitionSession { engine ->
            clients += engine
            object : RecognitionSession.Client {
                var token = 0L
                var gate: VietnameseRecognitionPreflight? = null
                override fun setListener(generation: Long) { token = generation }
                override fun start() {
                    if (engine == RecognitionSession.Engine.SYSTEM) { starts++; return }
                    gate = VietnameseRecognitionPreflight(
                        isCurrent = { session.accepts(token) },
                        scheduleTimeout = { {} },
                        startAudio = { starts++ },
                        useSystem = { assertTrue(session.handoffToSystem(token)) },
                    ).also { it.check { callback -> oldAnswer = callback } }
                }
                override fun cancel() {
                    assertFalse(session.accepts(token))
                    gate?.cancel()
                }
                override fun destroy() { gate?.cancel(); destroyed++ }
            }
        }
        session.begin(RecognitionSession.Engine.ON_DEVICE)
        val oldGeneration = session.generation
        assertEquals(0, starts)
        oldAnswer(emptyList())
        assertEquals(listOf(RecognitionSession.Engine.ON_DEVICE, RecognitionSession.Engine.SYSTEM), clients)
        assertEquals(1, starts)
        assertEquals(1, destroyed)
        assertFalse(session.handoffToSystem(oldGeneration))
        assertFalse(session.handoffToSystem(session.generation))
        oldAnswer(listOf("vi-VN"))
        assertEquals(1, starts)
        assertTrue(session.isActive())
        assertFalse(RecognitionSession.Engine.SYSTEM.preferOffline)

        val staleSupport = oldAnswer
        session.finish(session.generation)
        session.begin(RecognitionSession.Engine.ON_DEVICE)
        val nextGeneration = session.generation
        staleSupport(emptyList())
        staleSupport(listOf("vi"))
        assertEquals(1, starts)
        assertTrue(session.accepts(nextGeneration))
        assertEquals(RecognitionSession.Engine.ON_DEVICE, session.engine)
        oldAnswer(listOf("vi-VN"))
        assertEquals(2, starts)
        assertEquals(3, clients.size)
    }
}
