package com.pyincc.pet.voice

/** Main-thread recognition ownership, kept Android-free for behavioral regression tests. */
internal class RecognitionSession(private val createClient: (Engine) -> Client) {
    enum class Engine(val preferOffline: Boolean) {
        ON_DEVICE(true), SYSTEM(false)
    }

    interface Client {
        fun setListener(generation: Long)
        fun start()
        fun cancel()
        fun destroy()
        /** Thôi thu âm nhưng vẫn chờ kết quả (nút Mic bấm giữ: người dùng buông tay). */
        fun stopAudio() {}
    }

    private var client: Client? = null
    private var active = false
    var generation = 0L
        private set
    var engine = Engine.SYSTEM
        private set

    fun isActive(): Boolean = active
    fun accepts(generation: Long): Boolean = active && generation == this.generation

    fun begin(engine: Engine): Boolean {
        if (active) return false
        this.engine = engine
        val token = ++generation
        active = true
        try {
            val next = createClient(engine).also { client = it }
            next.setListener(token)
            next.start()
        } catch (failure: Exception) {
            // A failed Android service start must not retain microphone ownership.
            // A synchronous handoff may already have installed a newer client.
            if (accepts(token)) retire(cancel = true)
            throw failure
        }
        return true
    }

    fun finish(generation: Long): Boolean {
        if (!accepts(generation)) return false
        retire(cancel = false)
        return true
    }

    fun fallbackToSystem(generation: Long, error: Int): Boolean {
        // Android SpeechRecognizer codes: SERVER=4, CLIENT=5,
        // SERVER_DISCONNECTED=11, LANGUAGE_NOT_SUPPORTED=12, LANGUAGE_UNAVAILABLE=13.
        if (error !in setOf(4, 5, 11, 12, 13)) return false
        return handoffToSystem(generation)
    }

    /** Preflight rejection is not a speech error. Engine/generation bound this to one handoff. */
    fun handoffToSystem(generation: Long): Boolean {
        if (!accepts(generation) || engine != Engine.ON_DEVICE) return false
        cancel()
        return begin(Engine.SYSTEM)
    }

    /** Người dùng buông nút Mic: dừng thu âm, giữ lượt để nhận kết quả cuối. */
    fun stopAudio(generation: Long): Boolean {
        if (!accepts(generation)) return false
        runCatching { client?.stopAudio() }
        return true
    }

    fun cancel() = retire(cancel = true)

    private fun retire(cancel: Boolean) {
        // Invalidate and detach before Android teardown or any outward callbacks.
        active = false
        ++generation
        val previous = client
        client = null
        if (cancel) runCatching { previous?.cancel() }
        runCatching { previous?.destroy() }
    }
}
