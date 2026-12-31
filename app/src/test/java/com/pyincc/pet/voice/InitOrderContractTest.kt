package com.pyincc.pet.voice

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Crash 11/12/2026 (SM-A115F, Android 12): VoiceRuntime.init gọi initializeSpeech() trước khi
 * `triedEngines` được khởi tạo → NullPointerException, app đóng ngay khi vào Home.
 * Kotlin khởi tạo thuộc tính theo thứ tự viết trong file, nên biến dùng trong init phải nằm phía trên init.
 */
class InitOrderContractTest {
    private val source = listOf("src/main/java/com/pyincc/pet/voice/VoiceRuntime.kt", "app/src/main/java/com/pyincc/pet/voice/VoiceRuntime.kt")
        .map(::File).first { it.isFile }.readText()

    @Test fun speechStateIsDeclaredBeforeTheInitBlockThatUsesIt() {
        val init = source.indexOf("    init {")
        listOf("private val triedEngines", "private var currentEngine", "private var tts", "private var speechGeneration", "private val mainHandler")
            .forEach { decl ->
                val at = source.indexOf(decl)
                assertTrue("$decl phải khai báo trước init (VoiceRuntime)", at in 0 until init)
            }
    }
}
