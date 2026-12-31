package com.pyincc.pet.voice

import com.pyincc.pet.localization.UiLanguage

/** Availability alone says nothing about an installed model for the selected language. */
internal object VietnameseRecognitionPolicy {
    fun initialEngine(api: Int, onDeviceAvailable: Boolean, systemAvailable: Boolean): RecognitionSession.Engine? = when {
        api >= 33 && onDeviceAvailable -> RecognitionSession.Engine.ON_DEVICE
        systemAvailable -> RecognitionSession.Engine.SYSTEM
        api >= 31 && onDeviceAvailable -> RecognitionSession.Engine.ON_DEVICE
        else -> null
    }

    fun hasInstalledVietnamese(languages: List<String>): Boolean = languages.any {
        val tag = it.trim().replace('_', '-')
        tag.equals("vi", ignoreCase = true) || tag.equals("vi-VN", ignoreCase = true)
    }

    fun hasInstalled(language: UiLanguage, languages: List<String>): Boolean = when (language) {
        UiLanguage.VIETNAMESE -> hasInstalledVietnamese(languages)
        UiLanguage.ENGLISH -> languages.any {
            it.trim().replace('_', '-').lowercase().let { tag -> tag == "en" || tag.startsWith("en-") }
        }
        UiLanguage.CHINESE_SIMPLIFIED -> languages.any {
            val tag = it.trim().replace('_', '-').lowercase()
            val parts = tag.split('-')
            (parts.firstOrNull() == "zh" || parts.firstOrNull() == "cmn") &&
                ("hans" in parts || parts.any { part -> part in setOf("cn", "sg") }) &&
                "hant" !in parts && parts.none { part -> part in setOf("tw", "hk", "mo") }
        }
    }
}

/** Main-thread, single-use gate. A support query never owns or starts audio itself. */
internal class VietnameseRecognitionPreflight(
    private val language: UiLanguage = UiLanguage.VIETNAMESE,
    private val isCurrent: () -> Boolean,
    private val scheduleTimeout: (() -> Unit) -> (() -> Unit),
    private val startAudio: () -> Unit,
    private val useSystem: () -> Unit,
) {
    private var checked = false
    private var pending = false
    private var removeTimeout: (() -> Unit)? = null

    fun check(query: ((List<String>?) -> Unit) -> Unit) {
        if (checked || !isCurrent()) return
        checked = true
        pending = true
        removeTimeout = scheduleTimeout { resolve(null) }
        try {
            query(::resolve)
        } catch (_: Exception) {
            resolve(null)
        }
    }

    private fun resolve(installedLanguages: List<String>?) {
        if (!pending) return
        pending = false
        clearTimeout()
        if (!isCurrent()) return
        if (installedLanguages != null && VietnameseRecognitionPolicy.hasInstalled(language, installedLanguages)) {
            startAudio()
        } else {
            useSystem()
        }
    }

    fun cancel() {
        checked = true
        pending = false
        clearTimeout()
    }

    private fun clearTimeout() {
        removeTimeout?.invoke()
        removeTimeout = null
    }
}
