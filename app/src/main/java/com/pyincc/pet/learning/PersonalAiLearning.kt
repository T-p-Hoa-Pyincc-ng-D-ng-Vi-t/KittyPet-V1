package com.pyincc.pet.learning

import java.time.Instant

/** Loại điều Pet đã học. */
enum class LearningKind { KNOWLEDGE, MEMORY, PREFERENCE, LANGUAGE_STYLE, INTERACTION_STYLE, ROUTINE, SKILL }

/** Nguồn của điều Pet đã học: lời Sen nói hoặc gõ khi trò chuyện với Pet. */
enum class LearningSource { INTERACTION }

/** Một điều Pet đã học và Sen đã xác nhận. */
data class LearnedItem(
    val kind: LearningKind,
    val value: String,
    val confidence: Double,
    val source: LearningSource,
    val learnedAt: Instant,
    val practiceCount: Int = 1,
)
