package com.pyincc.pet.petlife

import java.time.LocalTime
import java.util.Random

/** Semantic Pet reaction contract. Renderer adapters consume this contract; they do not define it. */
enum class PetAnimation {
    IDLE,
    STANDING,
    SITTING,
    LYING,
    THINKING,
    ANGRY,
    HAPPY,
    EATING,
    SLEEP,
    LISTENING,
    PLAYFUL,
    CLAPPING,
    APOLOGIZING,
    THANKING,
    // 26/12/2026 (chủ dự án: "chuyển qua build repo android y như bản iphone"): động tác của bản iPhone 0.5.6
    // Thêm ở cuối để tên cũ giữ nguyên. ANGRY cũ vẫn là "vươn vai" (clip RaiseHand);
    // giận dỗi thật dùng clip Angry mới là SULKING.
    DANCING,
    BALLET,
    SULKING,
    CRYING,
    GROOVING,
    STRETCHING,
    WALKING_AROUND,
    EXCITED,
    SHY,
    SURPRISED,
    YAWNING,
    BORED,
    DIZZY,
    TIRED,
}

/** Default HomePet animation policy. The renderer may only map these to real GLB clips. */
object PetIdleAnimationPolicy {
    private val daytimePool = listOf(
        PetAnimation.IDLE,
        PetAnimation.STANDING,
        PetAnimation.SITTING,
        PetAnimation.EATING,
        PetAnimation.THINKING,
    )

    // 17/12/2026, chủ dự án: "Thời gian pet ngủ sửa lại 23 - 6h" (thay 21:00–06:00 của 02/12).
    private val sleepStarts = LocalTime.of(23, 0)
    private val sleepEnds = LocalTime.of(6, 0)

    fun isSleepWindow(time: LocalTime): Boolean =
        !time.isBefore(sleepStarts) || time.isBefore(sleepEnds)

    fun choose(time: LocalTime, random: Random = Random()): PetAnimation =
        if (isSleepWindow(time)) PetAnimation.SLEEP else daytimePool[random.nextInt(daytimePool.size)]
}

enum class PetInteractionTarget { PET, BED, FOOD, BALL, ROOM }

enum class PetExpression { NEUTRAL, HAPPY, DELIGHTED, PLAYFUL, SAD, ANGRY, SLEEPY, CURIOUS }

enum class PetAiEvent { PETTED, TEASED, PLAYED, FED, WOKEN, PUT_TO_REST }

enum class PetStoryTone { SAD, ANGRY, NEUTRAL }

enum class PetSound { NONE, LAUGH, SIGH }

data class PetInteractionResult(
    val action: PetAction,
    val animation: PetAnimation,
    val expression: PetExpression,
    val aiEvent: PetAiEvent?,
)

data class PetStoryReaction(
    val expression: PetExpression,
    val animation: PetAnimation,
    val sound: PetSound,
)

/** One deterministic semantic resolver for tap/voice/training actions. */
class PetInteractionEngine {
    fun reactToStory(tone: PetStoryTone): PetStoryReaction = when (tone) {
        PetStoryTone.SAD -> PetStoryReaction(PetExpression.SAD, PetAnimation.LISTENING, PetSound.SIGH)
        PetStoryTone.ANGRY -> PetStoryReaction(PetExpression.ANGRY, PetAnimation.LISTENING, PetSound.NONE)
        PetStoryTone.NEUTRAL -> PetStoryReaction(PetExpression.NEUTRAL, PetAnimation.IDLE, PetSound.NONE)
    }

    fun interact(target: PetInteractionTarget, action: PetAction): PetInteractionResult {
        require(target != PetInteractionTarget.ROOM) { "Room is not an interactive Pet action target" }
        return when (action) {
            PetAction.PET -> PetInteractionResult(action, PetAnimation.HAPPY, PetExpression.HAPPY, PetAiEvent.PETTED)
            PetAction.TICKLE -> PetInteractionResult(action, PetAnimation.PLAYFUL, PetExpression.DELIGHTED, PetAiEvent.TEASED)
            PetAction.TEASE -> PetInteractionResult(action, PetAnimation.PLAYFUL, PetExpression.PLAYFUL, PetAiEvent.TEASED)
            PetAction.PLAY -> PetInteractionResult(action, PetAnimation.PLAYFUL, PetExpression.PLAYFUL, PetAiEvent.PLAYED)
            PetAction.FEED -> PetInteractionResult(action, PetAnimation.EATING, PetExpression.HAPPY, PetAiEvent.FED)
            PetAction.WAKE -> PetInteractionResult(action, PetAnimation.LISTENING, PetExpression.CURIOUS, PetAiEvent.WOKEN)
            PetAction.REST -> PetInteractionResult(action, PetAnimation.SLEEP, PetExpression.SLEEPY, PetAiEvent.PUT_TO_REST)
        }
    }
}
