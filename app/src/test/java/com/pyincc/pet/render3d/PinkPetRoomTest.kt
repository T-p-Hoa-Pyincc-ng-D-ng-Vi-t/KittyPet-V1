package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 17/12/2026 (chủ dự án): "Phòng background hồng cho nữ"; 18/12: mèo hồng mở lần đầu ở phòng mèo hồng mới.
 * 01/01/2027 Version 1 bước V4 ("dùng Home Tết cho tất cả phiên bản Home 1"): phòng mặc định là Phòng Tết.
 */
class PinkPetRoomTest {
    @Test fun `first start of version 1 opens the Tet room even if another room was picked before`() {
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.DEFAULT)
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = null, tetRoomApplied = false))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "KITTY", tetRoomApplied = false))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "PINK", tetRoomApplied = false))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "NOEL", tetRoomApplied = false))
    }

    @Test fun `after that the room picked in the Decor box is kept`() {
        assertEquals(HomeRoomTheme.LAVENDER, HomeRoomTheme.initial(saved = "LAVENDER", tetRoomApplied = true))
        assertEquals(HomeRoomTheme.KITTY, HomeRoomTheme.initial(saved = "KITTY", tetRoomApplied = true))
        // 28/12/2026 (như iPhone 0.5.7): Phòng Noel đã bỏ; máy đã lưu phòng không còn thì về phòng mặc định.
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "NOEL", tetRoomApplied = true))
        // 30/12/2026: thêm 3 phòng ngủ (ảnh giả 3D) sau Phòng Tết.
        assertEquals(listOf("KITTY", "LAVENDER", "PINK", "TET", "BED_NIGHT", "BED_MINT", "BED_PEACH"),
            HomeRoomTheme.values().map { it.name })
        assertEquals(HomeRoomTheme.BED_MINT, HomeRoomTheme.initial(saved = "BED_MINT", tetRoomApplied = true))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "TET", tetRoomApplied = true))
        assertEquals(HomeRoomTheme.PINK, HomeRoomTheme.initial(saved = "PINK", tetRoomApplied = true))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.initial(saved = "UNKNOWN", tetRoomApplied = true))
        assertEquals(HomeRoomTheme.TET, HomeRoomTheme.fromName(null))
    }
}
