package com.pyincc.pet.ui

import com.pyincc.pet.voice.PetLocalDialogue
import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Chủ dự án 31/12/2026: "phát hành version 1 chỉ home như ios". Bản 1 chỉ có Home, Store ẩn và Cài đặt. */
class HomeOnlyV1ContractTest {
    @Test fun versionOneIsHomeOnly() {
        val main = source("MainActivity.kt")
        assertTrue(main.contains("internal enum class AppPage { HOME, STORE, SETTINGS }"))
        assertFalse(main.contains("bottomBar ="))
        // Settings có nút về Home và nút Back của máy về Home, không thoát app.
        assertTrue(main.contains("testTag(\"pet_nav_back_home\")"))
        assertTrue(main.contains("BackHandler(enabled = page != AppPage.HOME) { openPage(AppPage.HOME) }"))
    }

    @Test fun petTeachesByTalking() {
        val d = PetLocalDialogue()
        val teach = d.reply("dạy pet thế nào") ?: ""
        assertTrue(teach, teach.contains("khi tớ nói"))
    }

    private fun source(relative: String): String = sequenceOf(
        Path.of("src/main/java/com/pyincc/pet/$relative"),
        Path.of("app/src/main/java/com/pyincc/pet/$relative"),
    ).first(Files::exists).let(Files::readString)
}
