package com.pyincc.pet.localization

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import org.json.JSONObject
import android.util.Log

/** Small, bundled text catalog. No API, network, or translation engine is used. */
class UiLanguagePack private constructor(private val entries: Map<String, String>) {
    fun text(key: String): String = entries[key] ?: key

    companion object {
        fun load(context: Context, language: UiLanguage): UiLanguagePack {
            fun read(selected: UiLanguage): UiLanguagePack {
                val raw = context.assets.open("i18n/${selected.tag}.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
                val json = JSONObject(raw)
                return UiLanguagePack(json.keys().asSequence().associateWith { key -> json.getString(key) })
            }
            return runCatching { read(language) }.getOrElse { failure ->
                Log.w("UiLanguagePack", "Bundled catalog unavailable: ${language.tag}", failure)
                runCatching { read(UiLanguage.VIETNAMESE) }.getOrElse { UiLanguagePack(emptyMap()) }
            }
        }
    }
}

val LocalUiLanguagePack = staticCompositionLocalOf<UiLanguagePack> {
    error("UiLanguagePack must be provided at the application root")
}

@Composable
fun uiText(key: String): String = LocalUiLanguagePack.current.text(key)
