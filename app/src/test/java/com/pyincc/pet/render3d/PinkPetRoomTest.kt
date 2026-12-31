package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Test

/** 17/12/2026 (chủ dự án): "Phòng background hồng cho nữ"; 18/12: mèo hồng mở lần đầu ở phòng mèo hồng mới. */
class PinkPetRoomTest {
    @Test fun `first start with the pink cat opens the kitty room even if another room was picked before`() {
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = null, pinkRoomApplied = false))
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = "PINK", pinkRoomApplied = false))
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = "NOEL", pinkRoomApplied = false))
    }

    @Test fun `after that the room picked in the Decor box is kept`() {
        assertEquals(HomeRoomTheme.LAVENDER, HomeRoomTheme.initial(saved = "LAVENDER", pinkRoomApplied = true))
        // 28/12/2026 (như iPhone 0.5.7): Phòng Noel đã bỏ, máy đã lưu phòng Noel thì về phòng mèo hồng.
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = "NOEL", pinkRoomApplied = true))
        // 30/12/2026: thêm 3 phòng ngủ (ảnh giả 3D) sau Phòng Tết.
        assertEquals(listOf("KITTY", "LAVENDER", "PINK", "TET", "BED_NIGHT", "BED_MINT", "BED_PEACH"),
            HomeRoomTheme.values().map { it.name })
        assertEquals(HomeRoomTheme.BED_MINT, HomeRoomTheme.initial(saved = "BED_MINT", pinkRoomApplied = true))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "TET", pinkRoomApplied = true))
        assertEquals(HomeRoomTheme.PINK, HomeRoomTheme.initial(saved = "PINK", pinkRoomApplied = true))
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = "UNKNOWN", pinkRoomApplied = true))
    }
}
