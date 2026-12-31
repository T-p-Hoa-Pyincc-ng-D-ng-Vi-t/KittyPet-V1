package com.pyincc.pet.render3d

import com.pyincc.pet.petlife.PetAnimation
import kotlin.math.ceil

internal data class PetAnimationPresentation(
    val clip: String,
    val speed: Float = 1f,
    val loop: Boolean = true,
    val durationMs: Long? = null,
)

/** Keeps semantic Pet actions separate from exact, case-sensitive GLB clip details. */
internal object PetAnimationPresentationPolicy {
    private const val LOOPED_ACTION_DURATION_MS = 5_000L
    private const val COMPLETION_GRACE_MS = 80L
    val defaultBody = PetAnimationPresentation("Idle")

    private fun oneShot(clip: String, speed: Float, sourceDurationMs: Long) =
        PetAnimationPresentation(
            clip = clip,
            speed = speed,
            loop = false,
            durationMs = ceil(sourceDurationMs / speed.toDouble()).toLong() + COMPLETION_GRACE_MS,
        )

    private fun activeLoop(clip: String, speed: Float) =
        PetAnimationPresentation(clip, speed = speed, loop = true, durationMs = 5_000L)

    fun forAnimation(animation: PetAnimation): PetAnimationPresentation = when (animation) {
        PetAnimation.IDLE -> PetAnimationPresentation("Idle")
        PetAnimation.STANDING -> defaultBody
        PetAnimation.SITTING -> PetAnimationPresentation("SitIdle")
        PetAnimation.LYING -> PetAnimationPresentation("LieOnBackIdle", speed = .8f)
        // Chủ dự án 09/12/2026: dùng lại thông số hiển thị của APK 0.1.28–0.1.31 (camera + tốc độ clip).
        PetAnimation.THINKING -> activeLoop("ThinkChin", speed = 1.15f)
        PetAnimation.ANGRY -> activeLoop("RaiseHand", speed = 1.30f)
        PetAnimation.HAPPY -> activeLoop("Laugh", speed = 1.30f)
        PetAnimation.EATING -> activeLoop("Eat", speed = 1.30f)
        PetAnimation.SLEEP -> PetAnimationPresentation("Sleep", speed = .65f)
        PetAnimation.LISTENING -> defaultBody
        PetAnimation.CLAPPING -> activeLoop("Clap", speed = 1.15f)
        PetAnimation.APOLOGIZING -> oneShot("Apologize", 1f, 2_800L)
        PetAnimation.THANKING -> oneShot("ThankYou", 1f, 2_400L)
        PetAnimation.PLAYFUL -> activeLoop("Hello", speed = 1.30f)
        // 26/12/2026: thông số lấy đúng từ bản iPhone 0.5.6 (ios/KittyPet/PetClips.swift, nhánh ios-demo).
        PetAnimation.DANCING -> oneShot("Dance", 1f, 6_000L)
        PetAnimation.BALLET -> oneShot("Ballet", 1f, 7_000L)
        PetAnimation.SULKING -> oneShot("Angry", 1f, 4_000L)
        PetAnimation.CRYING -> PetAnimationPresentation("Cry", speed = 1f, loop = true, durationMs = 6_500L)
        // Nhún theo nhạc: clip nhảy chạy chậm 0,7, một lần.
        PetAnimation.GROOVING -> oneShot("Dance", .7f, 6_000L)
        PetAnimation.STRETCHING -> oneShot("RaiseHand", 1f, 2_400L)
        PetAnimation.WALKING_AROUND -> oneShot("WalkBackForth", 1f, 6_330L)
        PetAnimation.EXCITED -> PetAnimationPresentation("Clap", speed = 1.2f, loop = true, durationMs = 2_600L)
        PetAnimation.SHY -> oneShot("Apologize", .8f, 2_800L)
        PetAnimation.SURPRISED -> PetAnimationPresentation("ThinkChin", speed = 1f, loop = true, durationMs = 2_000L)
        PetAnimation.YAWNING -> oneShot("RaiseHand", .6f, 2_400L)
        PetAnimation.BORED -> PetAnimationPresentation("SitIdle", speed = 1f, loop = true, durationMs = 4_000L)
        PetAnimation.DIZZY -> PetAnimationPresentation("ThinkChin", speed = 1.2f, loop = true, durationMs = 2_200L)
        PetAnimation.TIRED -> PetAnimationPresentation("SitIdle", speed = .7f, loop = true, durationMs = 4_000L)
    }

    val walking = PetAnimationPresentation("Walk", speed = 1.08f)

    private val transientActions = setOf(
        PetAnimation.THINKING, PetAnimation.ANGRY, PetAnimation.HAPPY,
        PetAnimation.EATING, PetAnimation.PLAYFUL,
        PetAnimation.CLAPPING, PetAnimation.APOLOGIZING, PetAnimation.THANKING,
        PetAnimation.DANCING, PetAnimation.BALLET, PetAnimation.SULKING, PetAnimation.CRYING, PetAnimation.GROOVING,
        PetAnimation.STRETCHING, PetAnimation.WALKING_AROUND, PetAnimation.EXCITED, PetAnimation.SHY,
        PetAnimation.SURPRISED, PetAnimation.YAWNING, PetAnimation.BORED, PetAnimation.DIZZY, PetAnimation.TIRED,
    )

    fun isTransientAction(animation: PetAnimation): Boolean = animation in transientActions

    fun completionDelayMs(animation: PetAnimation): Long =
        if (animation == PetAnimation.STANDING) 2_580L
        else (forAnimation(animation).durationMs ?: LOOPED_ACTION_DURATION_MS) +
            // Động tác hai bước của bản iPhone (26/12/2026): cộng bước đầu.
            (if (isTransientAction(animation)) intro(animation, null)?.durationMs ?: 0L else 0L)

    fun intro(animation: PetAnimation, previous: PetAnimation?): PetAnimationPresentation? = when {
        animation == PetAnimation.SITTING && previous != PetAnimation.SITTING -> oneShot("Sit", 1f, 1_800L)
        // 19/12/2026: nằm xuống rồi mới ngủ (như Pet 2D cũ), thay vì đổi thẳng sang tư thế ngủ.
        animation == PetAnimation.SLEEP && previous != null && previous != PetAnimation.SLEEP -> oneShot("SleepDown", 1f, 2_400L)
        animation == PetAnimation.LYING && previous != PetAnimation.LYING -> oneShot("LieOnBack", 1f, 2_500L)
        animation == PetAnimation.STANDING && previous == PetAnimation.SLEEP -> oneShot("Wake", 1f, 2_500L)
        animation == PetAnimation.STANDING && previous == PetAnimation.LYING -> oneShot("GetUp", 1f, 2_500L)
        animation == PetAnimation.STANDING && previous == PetAnimation.SITTING -> oneShot("Stand", 1f, 1_800L)
        // 26/12/2026, như bản iPhone 0.5.6: động tác hai bước (bước đầu chạy một lần rồi mới tới bước giữ).
        animation == PetAnimation.EXCITED -> oneShot("Hello", 1.15f, 2_800L)
        animation == PetAnimation.SURPRISED -> oneShot("RaiseHand", 1.3f, 2_400L)
        animation == PetAnimation.DIZZY -> PetAnimationPresentation("WalkBackForth", speed = 1.8f, loop = true, durationMs = 2_600L)
        animation == PetAnimation.BORED || animation == PetAnimation.TIRED -> oneShot("Sit", 1f, 1_800L)
        else -> null
    }

}

internal object PetRoamPolicy {
    fun canWalk(roam: Boolean, inspectionActive: Boolean, animation: PetAnimation,
                actionInProgress: Boolean = false): Boolean =
        roam && !inspectionActive && !actionInProgress &&
            (animation == PetAnimation.IDLE || animation == PetAnimation.STANDING)
}

internal object PetOrientationPolicy {
    const val FRONT_YAW = HomeSceneLayout.CAMERA_FACING_YAW

    fun yaw(moving: Boolean, heading: Float): Float = if (moving) heading else FRONT_YAW

    fun initialYaw(roam: Boolean): Float = if (roam) FRONT_YAW else 0f
}

/** Render-clock sequencing: play a pose transition once, then retain its matching loop. */
internal class PetBodyPlayback {
    private var animation: PetAnimation? = null
    private var version = -1
    private var intro: PetAnimationPresentation? = null
    private var hold = PetAnimationPresentationPolicy.defaultBody
    private var introEndsAt = 0L
    private var completionAt = Long.MAX_VALUE

    fun select(next: PetAnimation, interactionVersion: Int, timeNanos: Long): PetAnimationPresentation {
        if (next != animation || interactionVersion != version) {
            intro = PetAnimationPresentationPolicy.intro(next, animation)
            animation = next
            version = interactionVersion
            hold = PetAnimationPresentationPolicy.forAnimation(next)
            introEndsAt = intro?.durationMs?.let { timeNanos + it * 1_000_000L } ?: 0L
            completionAt = (intro ?: hold).durationMs?.let { timeNanos + it * 1_000_000L } ?: (timeNanos + PetAnimationPresentationPolicy.completionDelayMs(next) * 1_000_000L)
            // Động tác hai bước (26/12/2026): xong khi hết cả bước đầu lẫn bước giữ.
            val introMs = intro?.durationMs
            val holdMs = hold.durationMs
            if (introMs != null && holdMs != null && PetAnimationPresentationPolicy.isTransientAction(next)) {
                completionAt = timeNanos + (introMs + holdMs) * 1_000_000L
            }
        }
        return intro?.takeIf { timeNanos < introEndsAt }
            ?: if (PetAnimationPresentationPolicy.isTransientAction(next) && timeNanos >= completionAt) PetAnimationPresentationPolicy.defaultBody else hold
    }

    fun isComplete(timeNanos: Long): Boolean = completionAt != Long.MAX_VALUE && timeNanos >= completionAt
}
