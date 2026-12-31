package com.pyincc.pet.ai

import com.pyincc.pet.core.AiCapabilityState
import com.pyincc.pet.core.CapabilityEntitlement
import com.pyincc.pet.petlife.PetAction
import com.pyincc.pet.voice.PetLocalDialogue
import java.util.Locale

/**
 * PyinccCore AI (tên hiển thị từ 18/12/2026, Bước 5): bộ điều phối duy nhất của Pet, chạy trên máy, gần như 0 MB.
 * Một đường đi: chạm/chữ/giọng → câu trả lời có sẵn (bài đã học, câu có sẵn) → plugin người dùng đã bật → AI đám mây khi
 * người dùng yêu cầu và có quyền. Chỉ bộ điều phối này được gọi plugin ([PetPluginRegistry]).
 *
 * Local Pet Core AI: event arbitration, local intent/dialogue first, and cloud escalation guard.
 *
 * This is deliberately not a second AI provider or billing engine. It is the local supervisor that
 * decides what the Pet should do next and prevents duplicate/overlapping work from reaching a
 * Provider unnecessarily.
 */
class PetCoreAiOrchestrator(
    private val localDialogue: PetLocalDialogue = PetLocalDialogue(),
    private val duplicateWindowMs: Long = 700L,
    private val cloudCooldownMs: Long = 15_000L,
    val plugins: PetPluginRegistry = PetPluginRegistry(),
    /**
     * Gemini miễn phí qua Firebase (23/12/2026, [PetCloudAi]): true khi đã cấu hình, có mạng và còn lượt hôm nay.
     * Chỉ dùng khi câu có sẵn và plugin không trả lời được; không thay đường AI nâng cao có entitlement.
     */
    private val freeCloudReady: () -> Boolean = { false },
    private val freeCloudCooldownMs: Long = 3_000L,
) {
    enum class Source { TOUCH, VOICE, TEXT, SYSTEM }
    enum class Route { LOCAL_ACTION, LOCAL_DIALOGUE, PLUGIN, CLOUD_AI, SUPPRESSED, UNAVAILABLE }
    enum class Task { PET_ACTION, VOICE_CAPTURE, PET_SPEECH, CLOUD_AI }

    data class Request(
        val source: Source,
        val action: PetAction? = null,
        val text: String = "",
        val explicitCloudRequest: Boolean = false,
        val nowMs: Long = System.currentTimeMillis(),
    )

    data class Decision(
        val route: Route,
        val action: PetAction? = null,
        val localReply: String? = null,
        val reason: String,
        /** Plugin cần gọi khi [route] là PLUGIN. */
        val pluginId: String? = null,
    )

    private data class ActiveTask(val task: Task, val startedAtMs: Long)

    private var activeTask: ActiveTask? = null
    private var lastAction: PetAction? = null
    private var lastActionAtMs: Long = Long.MIN_VALUE
    private var lastCloudAtMs: Long = Long.MIN_VALUE
    private var lastFreeCloudAtMs: Long = Long.MIN_VALUE

    fun dispatch(request: Request, entitlement: CapabilityEntitlement? = null): Decision {
        val now = request.nowMs

        request.action?.let { action ->
            if (action == lastAction && now - lastActionAtMs in 0..duplicateWindowMs) {
                return Decision(Route.SUPPRESSED, action, reason = "duplicate_action")
            }
            lastAction = action
            lastActionAtMs = now
            // Body requests are synchronous; HomePetBehaviorController reacts at once (21/12/2026, no queue).
            // They do not own or release the asynchronous microphone/TTS task.
            return Decision(Route.LOCAL_ACTION, action, reason = "local_action_first")
        }

        val text = normalize(request.text)
        if (text.isNotBlank()) {
            val localReply = localDialogue.reply(text)
            if (localReply != null) {
                return Decision(Route.LOCAL_DIALOGUE, localReply = localReply, reason = "local_dialogue_match")
            }
        }

        // Phần có sẵn không trả lời được: gọi plugin hiểu câu nếu người dùng đã bật (miễn phí, chạy trên máy).
        if (text.isNotBlank()) plugins.usable(PetPlugin.Kind.SENTENCE_UNDERSTANDING)?.let {
            return Decision(Route.PLUGIN, reason = "local_no_answer_plugin_enabled", pluginId = it.id)
        }

        if (!request.explicitCloudRequest) {
            if (text.isNotBlank() && request.source != Source.SYSTEM && freeCloudReady()) {
                if (lastFreeCloudAtMs != Long.MIN_VALUE && now - lastFreeCloudAtMs < freeCloudCooldownMs) {
                    return Decision(Route.SUPPRESSED, reason = "free_cloud_cooldown")
                }
                if (!claim(Task.CLOUD_AI, now, allowInterrupt = false)) {
                    return Decision(Route.SUPPRESSED, reason = "cloud_task_busy")
                }
                lastFreeCloudAtMs = now
                return Decision(Route.CLOUD_AI, reason = FREE_CLOUD_REASON)
            }
            return Decision(Route.UNAVAILABLE, reason = "local_capability_insufficient_no_cloud_request")
        }

        if (!cloudAllowed(entitlement, now)) {
            return Decision(Route.UNAVAILABLE, reason = "provider_not_entitled_or_unavailable")
        }
        if (lastCloudAtMs != Long.MIN_VALUE && now - lastCloudAtMs < cloudCooldownMs) {
            return Decision(Route.SUPPRESSED, reason = "cloud_cooldown")
        }
        if (!claim(Task.CLOUD_AI, now, allowInterrupt = false)) {
            return Decision(Route.SUPPRESSED, reason = "cloud_task_busy")
        }
        lastCloudAtMs = now
        return Decision(Route.CLOUD_AI, reason = "explicit_cloud_escalation")
    }

    /** Start a non-AI device task only when it does not conflict with an active higher priority task. */
    fun tryStart(task: Task, nowMs: Long = System.currentTimeMillis()): Boolean =
        claim(task, nowMs, allowInterrupt = task == Task.PET_ACTION || task == Task.VOICE_CAPTURE)

    fun finish(task: Task) {
        if (activeTask?.task == task) activeTask = null
    }

    fun activeTask(): Task? = activeTask?.task

    fun reset() {
        activeTask = null
        lastAction = null
        lastActionAtMs = Long.MIN_VALUE
        lastCloudAtMs = Long.MIN_VALUE
        lastFreeCloudAtMs = Long.MIN_VALUE
    }

    private fun claim(task: Task, nowMs: Long, allowInterrupt: Boolean): Boolean {
        val current = activeTask
        if (current == null) {
            activeTask = ActiveTask(task, nowMs)
            return true
        }
        if (current.task == task) return false
        val currentPriority = priority(current.task)
        val nextPriority = priority(task)
        if (allowInterrupt && nextPriority > currentPriority) {
            activeTask = ActiveTask(task, nowMs)
            return true
        }
        return false
    }

    private fun priority(task: Task): Int = when (task) {
        Task.PET_ACTION -> 100
        Task.VOICE_CAPTURE -> 80
        Task.PET_SPEECH -> 60
        Task.CLOUD_AI -> 10
    }

    private fun cloudAllowed(entitlement: CapabilityEntitlement?, nowMs: Long): Boolean {
        if (entitlement == null || !entitlement.enabled) return false
        if (entitlement.expiresAt?.toEpochMilli()?.let { it <= nowMs } == true) return false
        return when (entitlement.state) {
            AiCapabilityState.FULL_CAPABILITY,
            AiCapabilityState.LIMITED_CAPABILITY,
            AiCapabilityState.QUOTA_WARNING -> true
            AiCapabilityState.QUOTA_EXHAUSTED -> entitlement.paidCreditFallbackEnabled
            AiCapabilityState.EXPIRED,
            AiCapabilityState.OFFLINE -> false
        }
    }

    companion object {
        /** Lý do của [Route.CLOUD_AI] khi đi đường Gemini miễn phí (không cần entitlement). */
        const val FREE_CLOUD_REASON = "free_cloud_fallback"
    }

    private fun normalize(text: String): String = text
        .lowercase(Locale.forLanguageTag("vi-VN"))
        .replace(Regex("[.,!?;:]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
