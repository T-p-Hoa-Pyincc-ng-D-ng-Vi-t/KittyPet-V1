package com.pyincc.pet.petlife

import java.time.LocalTime
import com.pyincc.pet.render3d.PetAnimationPresentationPolicy
import java.util.Random

data class HomePetNow(
    val epochMillis: Long,
    val localTime: LocalTime,
)

enum class HomePetPhase {
    INACTIVE,
    SCHEDULED_SLEEP,
    ACTIVE,
    INACTIVITY_ROUTINE,
    BEDTIME_SPEECH,
    INACTIVITY_SLEEP,
}

enum class HomePetSpeechPurpose { ROUTINE, INTERACTION, BEDTIME, GREETING }

object HomePetRuntimeGate {
    fun isActive(
        homeSelected: Boolean,
        appForeground: Boolean,
        petAtHome: Boolean,
        homeSurfaceMounted: Boolean,
    ): Boolean = homeSelected && appForeground && petAtHome && homeSurfaceMounted
}

data class HomePetSpeech(
    val token: Int,
    val text: String,
    val audible: Boolean,
    val purpose: HomePetSpeechPurpose,
)

data class HomePetBehaviorState(
    val phase: HomePetPhase,
    val animation: PetAnimation,
    val version: Int,
    val deadlineAtMs: Long?,
    val transitionToken: Int,
    val sessionToken: Int,
    val speech: HomePetSpeech?,
    val actionInProgress: Boolean,
)

/**
 * Home-only behavior state machine.
 *
 * It owns scheduling and transition validity. Rendering and speech adapters only
 * acknowledge completion by token; they never start a background behavior loop.
 */
class HomePetBehaviorController(
    private val petName: () -> String,
    initialRoutineState: HomePetRoutineState?,
    private val random: Random = Random(),
    private val language: () -> com.pyincc.pet.localization.UiLanguage = { com.pyincc.pet.localization.UiLanguage.VIETNAMESE },
    initialGreetingState: HomeGreetingState? = null,
) {
    private data class PendingInteraction(
        val animation: PetAnimation,
        val text: String?,
        val audible: Boolean,
        val requestedAtMs: Long,
    )

    private var savedRoutineState = initialRoutineState
    private var savedGreetingState = initialGreetingState
    private var pendingInteraction: PendingInteraction? = null
    private var pendingInactivityDeadlineAtMs: Long? = null
    private var bodyCompleted = false
    private var finalRoutineVoiceEnabled = false
    /** Bộ động tác khi mở phòng (PetActionGroups.OPENING): các động tác còn lại của bộ đang chạy. */
    private val openingQueue = ArrayDeque<PetAnimation>()
    var lastOpeningGroup: Int? = null
        private set
    private var nextVersion = 0
    private var nextTransitionToken = 0
    private var nextSessionToken = 0
    private var nextSpeechToken = 0

    var state: HomePetBehaviorState = HomePetBehaviorState(
        phase = HomePetPhase.INACTIVE,
        animation = PetAnimation.STANDING,
        version = 0,
        deadlineAtMs = null,
        transitionToken = 0,
        sessionToken = 0,
        speech = null,
        actionInProgress = false,
    )
        private set

    fun routineState(): HomePetRoutineState? = savedRoutineState
    fun greetingState(): HomeGreetingState? = savedGreetingState

    fun enterHome(now: HomePetNow, latestRoutineState: HomePetRoutineState? = savedRoutineState): HomePetBehaviorState {
        savedRoutineState = latestRoutineState
        openingQueue.clear()
        pendingInteraction = null
        pendingInactivityDeadlineAtMs = null
        bodyCompleted = false
        val sleeping = PetIdleAnimationPolicy.isSleepWindow(now.localTime)
        state = HomePetBehaviorState(
            phase = if (sleeping) HomePetPhase.SCHEDULED_SLEEP else HomePetPhase.ACTIVE,
            animation = if (sleeping) PetAnimation.SLEEP else PetAnimation.STANDING,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            sessionToken = ++nextSessionToken,
            speech = null,
            actionInProgress = false,
        )
        return state
    }

    fun homeSceneReady(
        sessionToken: Int,
        now: HomePetNow,
        voiceEnabled: Boolean,
        /** 26/12/2026 (giống iPhone 0.5.6): câu chào riêng thay câu chào thường (làm quen lần đầu, mừng Sen quay lại, câu Sen dạy). */
        // Chỉ gọi khi Pet thật sự chào (để lời chào làm quen lần đầu không bị đánh dấu đã chào mà Pet chưa nói).
        greeting: (() -> Pair<PetAnimation, String>?)? = null,
    ): HomePetBehaviorState {
        if (state.sessionToken != sessionToken || state.phase != HomePetPhase.ACTIVE) return state
        if (state.animation != PetAnimation.STANDING || state.speech != null || state.deadlineAtMs != null) return state
        return startOpeningGroup(startGreeting(now, voiceEnabled, greeting?.invoke()))
    }

    /** Chủ dự án 21/12/2026: mở Home là Pet luôn chào một câu kèm động tác (xem [HomeGreetingPolicy]). */
    private fun startGreeting(now: HomePetNow, voiceEnabled: Boolean, override: Pair<PetAnimation, String>? = null): HomePetBehaviorState {
        val date = java.time.Instant.ofEpochMilli(now.epochMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val (next, policyGreeting) = HomeGreetingPolicy.next(date, now.localTime, savedGreetingState, petName(), language(), random)
        savedGreetingState = next
        val greeting = override?.takeIf { it.second.isNotBlank() }?.let { (animation, text) -> policyGreeting.copy(animation = animation, text = text) } ?: policyGreeting
        pendingInactivityDeadlineAtMs = null
        bodyCompleted = false
        state = state.copy(
            phase = HomePetPhase.ACTIVE,
            animation = greeting.animation,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            speech = newSpeech(greeting.text, voiceEnabled, HomePetSpeechPurpose.GREETING),
            actionInProgress = true,
        )
        return state
    }

    fun leaveHome(): HomePetBehaviorState {
        openingQueue.clear()
        pendingInteraction = null
        pendingInactivityDeadlineAtMs = null
        bodyCompleted = false
        state = HomePetBehaviorState(
            phase = HomePetPhase.INACTIVE,
            animation = PetAnimation.STANDING,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            sessionToken = ++nextSessionToken,
            speech = null,
            actionInProgress = false,
        )
        return state
    }

    fun interact(
        animation: PetAnimation,
        now: HomePetNow,
        text: String? = null,
        audible: Boolean = false,
    ): HomePetBehaviorState {
        if (state.phase == HomePetPhase.INACTIVE) return state
        val interaction = PendingInteraction(animation, text?.trim()?.takeIf(String::isNotEmpty), audible, now.epochMillis)
        if (state.actionInProgress && state.phase == HomePetPhase.ACTIVE) {
            // Chủ dự án 21/12/2026 (thay quy tắc xếp hàng 14/12): "người dùng đụng vào mèo, thì hành động ưu tiên là
            // phản ứng lại, chứ không sếp trong hàng đợi". Chạm cắt động tác đang chạy (cả bộ mở phòng) và phản ứng ngay.
            // Chỉ bỏ qua chạm dồn quá sát (dưới [TOUCH_SPAM_GAP_MS]) để Pet không giật liên tục.
            pendingInactivityDeadlineAtMs = now.epochMillis + INACTIVITY_MS
            if (now.epochMillis - lastInteractionStartedAtMs < TOUCH_SPAM_GAP_MS) return state
            pendingInteraction = null
            return startInteraction(interaction)
        }
        if (state.actionInProgress) {
            // Pet đang làm động tác chuẩn bị đi ngủ: chạm thì Pet thôi ngủ và làm động tác của chạm ngay.
            pendingInactivityDeadlineAtMs = now.epochMillis + INACTIVITY_MS
            return startInteraction(interaction)
        }
        return if (state.animation == PetAnimation.SLEEP ||
            state.phase == HomePetPhase.SCHEDULED_SLEEP ||
            state.phase == HomePetPhase.INACTIVITY_SLEEP
        ) {
            pendingInteraction = interaction
            // Thức dậy chính là phản ứng của chạm: chạm dồn ngay sau đó không cắt động tác thức dậy.
            lastInteractionStartedAtMs = now.epochMillis
            pendingInactivityDeadlineAtMs = now.epochMillis + INACTIVITY_MS
            bodyCompleted = false
            state.copy(
                phase = HomePetPhase.ACTIVE,
                animation = PetAnimation.STANDING,
                version = ++nextVersion,
                deadlineAtMs = null,
                transitionToken = ++nextTransitionToken,
                speech = null,
                actionInProgress = true,
            ).also { state = it }
        } else {
            pendingInactivityDeadlineAtMs = now.epochMillis + INACTIVITY_MS
            startInteraction(interaction)
        }
    }

    /**
     * Động tác lẻ khi Pet đứng chờ (HomeIdleActions, 14/12/2026). Không nói, không tính là người dùng
     * chạm, không dời mốc 5 phút đi ngủ. Bỏ qua khi Pet đang làm việc khác hoặc đã quá mốc.
     */
    fun idleAction(animation: PetAnimation, now: HomePetNow): HomePetBehaviorState {
        if (state.phase != HomePetPhase.ACTIVE || state.actionInProgress || state.speech != null) return state
        if (pendingInteraction != null || openingQueue.isNotEmpty()) return state
        val deadline = state.deadlineAtMs ?: return state
        if (now.epochMillis >= deadline || animation == state.animation) return state
        bodyCompleted = false
        if (!PetAnimationPresentationPolicy.isTransientAction(animation)) {
            // Ngồi, nằm, đứng: đổi tư thế, giữ nguyên mốc đi ngủ.
            state = state.copy(animation = animation, version = ++nextVersion, deadlineAtMs = deadline,
                transitionToken = ++nextTransitionToken, speech = null, actionInProgress = false)
            return state
        }
        pendingInactivityDeadlineAtMs = deadline
        state = state.copy(animation = animation, version = ++nextVersion, deadlineAtMs = null,
            transitionToken = ++nextTransitionToken, speech = null, actionInProgress = true)
        return state
    }

    fun bodyActionFinished(version: Int, now: HomePetNow): HomePetBehaviorState {
        if (state.phase == HomePetPhase.INACTIVE || state.version != version || !state.actionInProgress) return state
        if (state.phase != HomePetPhase.ACTIVE && state.phase != HomePetPhase.INACTIVITY_ROUTINE) return state
        bodyCompleted = true
        if (state.speech?.audible == true) return state
        return completeCurrentAction(now)
    }

    fun speechFinished(token: Int, now: HomePetNow): HomePetBehaviorState {
        val speech = state.speech ?: return state
        if (speech.token != token) return state
        if (state.phase == HomePetPhase.BEDTIME_SPEECH) return sleepAfterInactivity()

        state = state.copy(speech = null)
        return if (bodyCompleted) completeCurrentAction(now) else state
    }

    fun inactivityElapsed(
        transitionToken: Int,
        now: HomePetNow,
        voiceEnabled: Boolean,
    ): HomePetBehaviorState {
        val deadline = state.deadlineAtMs ?: return state
        if (state.phase != HomePetPhase.ACTIVE ||
            state.transitionToken != transitionToken ||
            now.epochMillis < deadline
        ) return state
        finalRoutineVoiceEnabled = voiceEnabled
        return startRoutine(HomePetPhase.INACTIVITY_ROUTINE, now, voiceEnabled)
    }

    private fun startRoutine(
        phase: HomePetPhase,
        now: HomePetNow,
        voiceEnabled: Boolean,
    ): HomePetBehaviorState {
        val (nextRoutineState, routine) = HomePetRoutinePolicy.next(
            nowMs = now.epochMillis,
            previous = savedRoutineState,
            petName = petName(),
            random = random,
        )
        savedRoutineState = nextRoutineState
        if (routine == null) {
            return if (phase == HomePetPhase.INACTIVITY_ROUTINE) startBedtimeSpeech(voiceEnabled)
            else state.copy(animation = PetAnimation.STANDING, speech = null, actionInProgress = false,
                deadlineAtMs = now.epochMillis + INACTIVITY_MS, transitionToken = ++nextTransitionToken).also { state = it }
        }
        pendingInactivityDeadlineAtMs = null
        bodyCompleted = false
        state = state.copy(
            phase = phase,
            animation = routine.animation,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            speech = newSpeech(routine.text, voiceEnabled, HomePetSpeechPurpose.ROUTINE),
            actionInProgress = true,
        )
        return state
    }

    private var lastInteractionStartedAtMs = Long.MIN_VALUE / 2

    private fun startInteraction(interaction: PendingInteraction): HomePetBehaviorState {
        openingQueue.clear() // người dùng chạm thì ngắt bộ động tác mở phòng
        lastInteractionStartedAtMs = interaction.requestedAtMs
        savedRoutineState = HomePetRoutinePolicy.markUsed(savedRoutineState, interaction.animation, interaction.requestedAtMs)
        pendingInteraction = null
        bodyCompleted = false
        state = state.copy(
            phase = HomePetPhase.ACTIVE,
            animation = interaction.animation,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            speech = interaction.text?.let {
                newSpeech(it, interaction.audible, HomePetSpeechPurpose.INTERACTION)
            },
            actionInProgress = true,
        )
        return state
    }

    /**
     * Mở phòng: chạy ngẫu nhiên 1 trong 4 bộ động tác, không lặp bộ vừa chạy (chủ dự án 10/12/2026).
     * Câu chào khi mở Home (luôn có, 21/12/2026) đi kèm động tác đầu, rồi tới các động tác của bộ.
     */
    private fun startOpeningGroup(afterRoutine: HomePetBehaviorState): HomePetBehaviorState {
        if (afterRoutine.phase != HomePetPhase.ACTIVE) return afterRoutine
        val index = PetActionGroups.pick(lastOpeningGroup, random)
        lastOpeningGroup = index
        val group = PetActionGroups.OPENING[index]
        openingQueue.clear()
        if (afterRoutine.actionInProgress && PetAnimationPresentationPolicy.isTransientAction(afterRoutine.animation)) {
            // Động tác của lời chào chạy trước, rồi tới các động tác của bộ (bỏ động tác trùng).
            openingQueue.addAll(group.filter { it != afterRoutine.animation })
            return afterRoutine
        }
        // Không có lời chào (hoặc lời chào là tư thế ngồi/nằm): bộ động tác thay động tác của lời chào.
        openingQueue.addAll(group.drop(1))
        bodyCompleted = false
        state = afterRoutine.copy(
            phase = HomePetPhase.ACTIVE,
            animation = group.first(),
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            actionInProgress = true,
        )
        return state
    }

    private fun completeCurrentAction(now: HomePetNow): HomePetBehaviorState {
        pendingInteraction?.let { pending -> return startInteraction(pending) }
        bodyCompleted = false
        if (state.phase == HomePetPhase.ACTIVE && openingQueue.isNotEmpty()) {
            state = state.copy(
                animation = openingQueue.removeFirst(),
                version = ++nextVersion,
                deadlineAtMs = null,
                transitionToken = ++nextTransitionToken,
                speech = null,
                actionInProgress = true,
            )
            return state
        }
        return when (state.phase) {
            HomePetPhase.INACTIVITY_ROUTINE -> startBedtimeSpeech(finalRoutineVoiceEnabled)
            HomePetPhase.ACTIVE -> state.copy(
                animation = if (PetAnimationPresentationPolicy.isTransientAction(state.animation)) PetAnimation.STANDING else state.animation,
                version = if (PetAnimationPresentationPolicy.isTransientAction(state.animation)) ++nextVersion else state.version,
                deadlineAtMs = pendingInactivityDeadlineAtMs ?: (now.epochMillis + INACTIVITY_MS),
                transitionToken = ++nextTransitionToken,
                speech = null,
                actionInProgress = false,
            ).also {
                pendingInactivityDeadlineAtMs = null
                state = it
            }
            else -> state
        }
    }

    private fun startBedtimeSpeech(audible: Boolean): HomePetBehaviorState {
        pendingInactivityDeadlineAtMs = null
        val safeName = petName().trim().ifBlank { HomePetRoutinePolicy.DEFAULT_PET_NAME }
        val text = "$safeName buồn ngủ rồi, ngủ một chút nhé. Chạm là tớ dậy ngay."
        state = state.copy(
            phase = HomePetPhase.BEDTIME_SPEECH,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            speech = newSpeech(text, audible, HomePetSpeechPurpose.BEDTIME),
            actionInProgress = false,
        )
        return state
    }

    private fun sleepAfterInactivity(): HomePetBehaviorState {
        bodyCompleted = false
        pendingInactivityDeadlineAtMs = null
        state = state.copy(
            phase = HomePetPhase.INACTIVITY_SLEEP,
            animation = PetAnimation.SLEEP,
            version = ++nextVersion,
            deadlineAtMs = null,
            transitionToken = ++nextTransitionToken,
            speech = null,
            actionInProgress = false,
        )
        return state
    }

    private fun newSpeech(
        text: String,
        audible: Boolean,
        purpose: HomePetSpeechPurpose,
    ) = HomePetSpeech(++nextSpeechToken, text, audible, purpose)

    companion object {
        /** Chủ dự án 08/12/2026: 5 phút không tương tác thì Pet ngủ (thay mốc 3 phút cũ). */
        const val INACTIVITY_MS = 5L * 60L * 1000L
        /** Chạm dồn sát nhau dưới mốc này khi Pet vừa bắt đầu phản ứng thì bỏ qua (chạm đôi, rung tay). */
        const val TOUCH_SPAM_GAP_MS = 400L
    }
}
