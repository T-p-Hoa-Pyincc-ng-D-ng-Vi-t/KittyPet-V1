package com.pyincc.pet.voice

import com.pyincc.pet.privacy.PrivacyBoundary
import com.pyincc.pet.localization.UiLanguage
import java.util.Locale

/** Voice input becomes structured intent; it never becomes executable source code. */
data class VoiceIntent(val actionId: String, val arguments: Map<String, String> = emptyMap())

interface VoiceActionExecutor {
    fun execute(intent: VoiceIntent): Boolean
}

class VoiceActionRegistry(private val privacyBoundary: PrivacyBoundary) {
    private val allowed = mutableMapOf<String, (Map<String, String>) -> Boolean>()

    fun register(actionId: String, handler: (Map<String, String>) -> Boolean) {
        require(actionId.isNotBlank())
        allowed[actionId] = handler
    }

    fun execute(intent: VoiceIntent): Boolean {
        if (privacyBoundary.isForbiddenByDefault(intent.actionId)) return false
        return allowed[intent.actionId]?.invoke(intent.arguments) ?: false
    }
}

/** A surface may consume the transcript before the device adapter interprets an action. */
fun routeVoiceTranscript(
    text: String,
    consumeText: (String) -> Boolean,
    parseCommand: (String) -> VoiceIntent?,
    onCommand: (VoiceIntent) -> Unit,
    onUnrecognized: (String) -> Unit,
) {
    if (consumeText(text)) return
    val command = parseCommand(text)
    if (command != null) onCommand(command) else onUnrecognized(text)
}

fun parsePetVoiceCommand(raw: String, language: UiLanguage = UiLanguage.VIETNAMESE): VoiceIntent? {
    if (language == UiLanguage.CHINESE_SIMPLIFIED) {
        if (listOf("不要", "别", "不想").any { it in raw }) return null
        return when {
            listOf("醒来", "起床").any { it in raw } -> VoiceIntent("WAKE")
            listOf("去睡觉", "休息吧").any { it in raw } -> VoiceIntent("REST")
            "挠痒" in raw -> VoiceIntent("TICKLE")
            "逗你" in raw -> VoiceIntent("TEASE")
            "一起玩" in raw -> VoiceIntent("PLAY")
            listOf("喂你", "吃饭吧").any { it in raw } -> VoiceIntent("FEED")
            listOf("摸摸你", "抚摸").any { it in raw } -> VoiceIntent("PET")
            else -> null
        }
    }
    val text = raw.lowercase(Locale.forLanguageTag("vi-VN"))
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ").trim()
    fun has(vararg phrases: String): Boolean = phrases.any { " $text ".contains(" $it ") }
    if (language == UiLanguage.ENGLISH) {
        if (has("do not", "don t", "not yet", "no")) return null
        return when {
            has("wake up", "get up") -> VoiceIntent("WAKE")
            has("go to sleep", "take a rest") -> VoiceIntent("REST")
            has("tickle you") -> VoiceIntent("TICKLE")
            has("tease you") -> VoiceIntent("TEASE")
            has("play with me", "let us play") -> VoiceIntent("PLAY")
            has("feed you", "feed pet") -> VoiceIntent("FEED")
            has("pet you", "pet the cat") -> VoiceIntent("PET")
            else -> null
        }
    }
    if (has("không", "đừng", "chưa")) return null
    return when {
        has("đánh thức", "thức dậy", "dậy", "wake") -> VoiceIntent("WAKE")
        has("ngủ", "nghỉ", "rest") -> VoiceIntent("REST")
        has("chọc", "cù", "tickle") -> VoiceIntent("TICKLE")
        has("trêu", "tease") -> VoiceIntent("TEASE")
        has("chơi", "đi chơi") -> VoiceIntent("PLAY")
        has("ăn", "cho ăn", "feed") -> VoiceIntent("FEED")
        has("chạm", "vuốt", "sờ", "pet") -> VoiceIntent("PET")
        else -> null
    }
}
