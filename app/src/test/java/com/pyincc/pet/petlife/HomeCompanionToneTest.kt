package com.pyincc.pet.petlife

import java.util.Random
import org.junit.Assert.assertFalse
import org.junit.Test

/** Pet là bạn đồng hành: không từ game, không câu đuổi hay từ chối người dùng. */
class HomeCompanionToneTest {
    private val banned = listOf("boss", "tổng tài", "đi ra đi", "không chơi với", "miễn tiếp", "đừng phiền")

    @Test fun routineLinesStayFriendly() {
        HomePetRoutineId.entries.forEach { id ->
            repeat(30) { seed ->
                val text = HomePetRoutinePolicy.routine(id, "Kitty béo", Random(seed.toLong())).text.lowercase()
                banned.forEach { word -> assertFalse("$id: $text", text.contains(word)) }
            }
        }
    }
}
