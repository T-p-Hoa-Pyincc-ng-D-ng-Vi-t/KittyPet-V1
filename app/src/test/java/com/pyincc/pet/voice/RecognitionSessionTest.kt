package com.pyincc.pet.voice

import org.junit.Assert.*
import org.junit.Test

class RecognitionSessionTest {
    private class Client : RecognitionSession.Client {
        var generation = 0L
        var listenerAssignments = 0
        var starts = 0
        var cancels = 0
        var destroys = 0
        var audioStops = 0
        var duringCancel: () -> Unit = {}
        var duringDestroy: () -> Unit = {}
        override fun setListener(generation: Long) {
            this.generation = generation
            listenerAssignments++
        }
        override fun start() { starts++ }
        override fun cancel() { cancels++; duringCancel() }
        override fun destroy() { destroys++; duringDestroy() }
        override fun stopAudio() { audioStops++ }
    }

    private class Capture {
        val clients = mutableListOf<Client>()
        val engines = mutableListOf<RecognitionSession.Engine>()
        val session = RecognitionSession { engine ->
            engines += engine
            Client().also { clients += it }
        }
    }

    @Test fun `each explicit turn gets a fresh client and exactly one listener`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.SYSTEM)
        val first = capture.clients.single()
        assertTrue(session.finish(first.generation))
        assertEquals(1, first.destroys)

        session.begin(RecognitionSession.Engine.SYSTEM)
        assertEquals(2, capture.clients.size)
        assertNotSame(first, capture.clients.last())
        assertTrue(capture.clients.all { it.listenerAssignments == 1 && it.starts == 1 })
    }

    @Test fun `late error dispatched through old client cannot close the next turn`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.SYSTEM)
        val oldClient = capture.clients.single()
        session.finish(oldClient.generation)
        session.begin(RecognitionSession.Engine.SYSTEM)

        // Android dispatches queued events through the listener currently attached
        // to that client. Replacing its listener would give this old error a new token.
        assertFalse(session.finish(oldClient.generation))
        assertTrue(session.isActive())
        assertTrue(session.accepts(capture.clients.last().generation))
    }

    @Test fun `cancelled callbacks and timeouts cannot affect a later mic press`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.ON_DEVICE)
        val oldGeneration = capture.clients.single().generation
        session.cancel()
        session.begin(RecognitionSession.Engine.ON_DEVICE)

        assertFalse(session.accepts(oldGeneration))
        assertFalse(session.finish(oldGeneration))
        assertFalse(session.fallbackToSystem(oldGeneration, 5))
        assertTrue(session.isActive())
    }

    @Test fun `duplicate mic start cannot replace an active owner`() {
        val capture = Capture()
        assertTrue(capture.session.begin(RecognitionSession.Engine.SYSTEM))
        assertFalse(capture.session.begin(RecognitionSession.Engine.SYSTEM))
        assertEquals(1, capture.clients.size)
        assertEquals(1, capture.clients.single().listenerAssignments)
    }

    @Test fun `failed recognizer creation releases the turn for the next mic press`() {
        var attempts = 0
        val session = RecognitionSession {
            if (++attempts == 1) throw IllegalStateException("recognizer unavailable")
            Client()
        }
        try {
            session.begin(RecognitionSession.Engine.SYSTEM)
            fail("The first attempt should fail")
        } catch (_: IllegalStateException) { }
        assertFalse(session.isActive())
        assertTrue(session.begin(RecognitionSession.Engine.SYSTEM))
        assertEquals(2, attempts)
    }

    @Test fun `failed listener or start destroys the recognizer and releases the turn`() {
        for (failAtStart in listOf(false, true)) {
            val faulty = object : RecognitionSession.Client {
                var destroyed = 0
                override fun setListener(generation: Long) {
                    if (!failAtStart) throw IllegalStateException("listener failed")
                }
                override fun start() { if (failAtStart) throw IllegalStateException("start failed") }
                override fun cancel() = Unit
                override fun destroy() { destroyed++ }
            }
            val session = RecognitionSession { faulty }
            try {
                session.begin(RecognitionSession.Engine.SYSTEM)
                fail("The first attempt should fail")
            } catch (_: IllegalStateException) { }
            assertFalse(session.isActive())
            assertEquals(1, faulty.destroyed)
        }
    }

    @Test fun `ownership ends before cancel or destroy can call back`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.SYSTEM)
        val client = capture.clients.single()
        client.duringCancel = { assertFalse(session.accepts(client.generation)) }
        client.duringDestroy = { assertFalse(session.accepts(client.generation)) }

        session.cancel()
        session.cancel()
        assertEquals(1, client.cancels)
        assertEquals(1, client.destroys)
        assertFalse(session.isActive())
    }

    @Test fun `on device client service and language failures fall back once`() {
        // SpeechRecognizer: CLIENT, SERVER, SERVER_DISCONNECTED, unsupported/unavailable language.
        for (error in listOf(5, 4, 11, 12, 13)) {
            val capture = Capture()
            val session = capture.session
            session.begin(RecognitionSession.Engine.ON_DEVICE)
            val old = capture.clients.single()

            assertTrue("error $error", session.fallbackToSystem(old.generation, error))
            assertEquals(listOf(RecognitionSession.Engine.ON_DEVICE, RecognitionSession.Engine.SYSTEM), capture.engines)
            assertEquals(1, old.destroys)
            assertFalse(session.accepts(old.generation))
            assertTrue(session.isActive())
            val fallback = capture.clients.last()
            assertFalse(session.fallbackToSystem(fallback.generation, error))
            assertTrue(session.finish(fallback.generation))
            assertFalse(session.isActive())
            assertEquals(2, capture.clients.size)
        }
    }

    @Test fun `system fallback permits engines without an offline Vietnamese model`() {
        assertTrue(RecognitionSession.Engine.ON_DEVICE.preferOffline)
        assertFalse(RecognitionSession.Engine.SYSTEM.preferOffline)
    }

    @Test fun `audio permission busy silence and no match errors do not retry`() {
        for (engine in RecognitionSession.Engine.values()) {
            for (error in listOf(1, 2, 3, 6, 7, 8, 9, 10)) {
                val capture = Capture()
                val session = capture.session
                session.begin(engine)
                val generation = capture.clients.single().generation
                assertFalse("$engine error $error", session.fallbackToSystem(generation, error))
                assertTrue(session.finish(generation))
                assertFalse(session.finish(generation))
                assertFalse(session.isActive())
                assertEquals(1, capture.clients.size)
            }
        }
    }

    @Test fun `success does not start another capture and ignores duplicate terminal callbacks`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.ON_DEVICE)
        val generation = capture.clients.single().generation
        assertTrue(session.finish(generation))
        assertFalse(session.finish(generation))
        assertFalse(session.accepts(generation))
        assertFalse(session.fallbackToSystem(generation, 5))
        assertFalse(session.isActive())
        assertEquals(1, capture.clients.size)
    }

    // 14/12/2026: nút Mic bấm giữ; buông tay chỉ dừng thu âm, lượt vẫn chờ kết quả cuối.
    @Test fun `releasing the mic stops audio but keeps the turn for the final result`() {
        val capture = Capture()
        val session = capture.session
        session.begin(RecognitionSession.Engine.SYSTEM)
        val client = capture.clients.single()
        assertTrue(session.stopAudio(client.generation))
        assertEquals(1, client.audioStops)
        assertEquals(0, client.cancels)
        assertTrue(session.accepts(client.generation))
        assertFalse(session.stopAudio(client.generation + 1))
        assertTrue(session.finish(client.generation))
        assertFalse(session.stopAudio(client.generation))
    }
}
