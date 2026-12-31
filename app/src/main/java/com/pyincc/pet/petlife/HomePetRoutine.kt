package com.pyincc.pet.petlife

import java.util.Random
import java.util.Collections

enum class HomePetRoutineId { GREETING, THINKING, ANGRY, EATING, SITTING, LYING, HAPPY, CLAPPING, APOLOGIZING, THANKING }

data class HomePetRoutineState(
    val startedAtMs: Long,
    val order: List<HomePetRoutineId>,
    val cursor: Int,
)

data class HomePetRoutine(
    val id: HomePetRoutineId,
    val text: String,
    val animation: PetAnimation,
)

/** One persisted 24-hour rotation shared by Home entry and app restarts. */
object HomePetRoutinePolicy {
    const val SESSION_MS = 24L * 60L * 60L * 1000L
    const val DEFAULT_PET_NAME = "Kitty béo"

    fun next(
        nowMs: Long,
        previous: HomePetRoutineState?,
        petName: String,
        random: Random = Random(),
    ): Pair<HomePetRoutineState, HomePetRoutine?> {
        val active = previous != null &&
            nowMs >= previous.startedAtMs &&
            nowMs - previous.startedAtMs < SESSION_MS &&
            previous.order.distinct().size == previous.order.size &&
            previous.cursor in 0..previous.order.size
        val state = if (active) migrate(requireNotNull(previous), random) else newState(nowMs, random)
        if (state.cursor == state.order.size) return state to null
        val id = state.order[state.cursor]
        val nextState = state.copy(cursor = state.cursor + 1)
        return nextState to routine(id, petName, random)
    }

    fun routine(id: HomePetRoutineId, petName: String, random: Random = Random()): HomePetRoutine {
        val safeName = petName.trim().ifBlank { DEFAULT_PET_NAME }
        val text = when (id) {
            // Pet là bạn đồng hành: không dùng từ game ("boss", "tổng tài"), không câu đuổi hay từ chối người dùng.
            HomePetRoutineId.GREETING -> listOf(
                "Xin chào Sen, Sen đến thăm $safeName à?",
                "$safeName đây, gặp Sen vui quá!",
                "Sen về rồi! $safeName chờ nãy giờ nè.",
            )[random.nextInt(3)]
            HomePetRoutineId.THINKING -> "$safeName đang nghĩ ngợi một chút…"
            HomePetRoutineId.ANGRY -> listOf(
                "Hừm, $safeName hơi dỗi. Vuốt ve tớ một cái là hết ngay!",
                "$safeName phụng phịu chút xíu thôi, chơi với tớ nhé?",
                "Hứ! Mà thôi, $safeName hết dỗi rồi.",
            )[random.nextInt(3)]
            HomePetRoutineId.EATING -> "$safeName đang ăn, ngon quá nè!"
            HomePetRoutineId.SITTING -> "$safeName ngồi nghỉ một chút nhé."
            HomePetRoutineId.LYING -> "$safeName nằm thư giãn một chút."
            HomePetRoutineId.HAPPY -> "$safeName vui vì có Sen ở đây!"
            HomePetRoutineId.CLAPPING -> "$safeName vỗ tay cổ vũ Sen!"
            HomePetRoutineId.APOLOGIZING -> "$safeName xin lỗi Sen nhé."
            HomePetRoutineId.THANKING -> "$safeName cảm ơn Sen đã ở bên!"
        }
        val animation = when (id) {
            HomePetRoutineId.GREETING -> PetAnimation.PLAYFUL
            HomePetRoutineId.THINKING -> PetAnimation.THINKING
            HomePetRoutineId.ANGRY -> PetAnimation.ANGRY
            HomePetRoutineId.EATING -> PetAnimation.EATING
            HomePetRoutineId.SITTING -> PetAnimation.SITTING
            HomePetRoutineId.LYING -> PetAnimation.LYING
            HomePetRoutineId.HAPPY -> PetAnimation.HAPPY
            HomePetRoutineId.CLAPPING -> PetAnimation.CLAPPING
            HomePetRoutineId.APOLOGIZING -> PetAnimation.APOLOGIZING
            HomePetRoutineId.THANKING -> PetAnimation.THANKING
        }
        return HomePetRoutine(id, text, animation)
    }

    private fun migrate(state: HomePetRoutineState, random: Random): HomePetRoutineState {
        val added = HomePetRoutineId.entries.filter { it !in state.order }.toMutableList()
        Collections.shuffle(added, random)
        return state.copy(order = state.order + added)
    }

    /** Explicit interactions also consume their matching random entry; they remain callable. */
    fun markUsed(previous: HomePetRoutineState?, animation: PetAnimation, nowMs: Long): HomePetRoutineState {
        val state = if (previous != null && nowMs >= previous.startedAtMs && nowMs - previous.startedAtMs < SESSION_MS)
            migrate(previous, Random()) else newState(nowMs, Random())
        val used = state.order.take(state.cursor)
        val remaining = state.order.drop(state.cursor)
        val matches = remaining.filter { routine(it, DEFAULT_PET_NAME).animation == animation }
        return state.copy(order = used + matches + (remaining - matches.toSet()), cursor = used.size + matches.size)
    }

    private fun newState(nowMs: Long, random: Random): HomePetRoutineState {
        val order = HomePetRoutineId.entries.toMutableList()
        Collections.shuffle(order, random)
        return HomePetRoutineState(nowMs, order, 0)
    }
}
