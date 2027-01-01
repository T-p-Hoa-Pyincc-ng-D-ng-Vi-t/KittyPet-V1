package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phòng Home 3D (28/12/2026, chủ dự án: "tạo một không gian Home đẹp nhe 3D có thể gắn các phụ kiện"). */
class Room3dTest {
    private fun file(path: String): File = File(path).takeIf { it.exists() } ?: File("app/$path")
    private fun main(name: String) = file("src/main/java/com/pyincc/pet/$name").readText()

    // 01/01/2027 bước V6: phòng 3D chỉ vào APK bản 6 GB (app/src/room3d/assets), chỉ Phòng mèo hồng (ảnh trong GLB).
    @Test fun `the 6 GB room GLB carries every accessory and only the kitty room is 3D`() {
        val glb = file("src/room3d/assets/rooms/room.glb")
        assertTrue(glb.exists())
        val bytes = glb.readBytes()
        val jsonLength = (bytes[12].toInt() and 0xff) or ((bytes[13].toInt() and 0xff) shl 8) or
            ((bytes[14].toInt() and 0xff) shl 16) or ((bytes[15].toInt() and 0xff) shl 24)
        val json = String(bytes, 20, jsonLength, Charsets.UTF_8)
        assertTrue(json.contains("\"Room_shell\""))
        assertTrue(json.contains("KHR_materials_unlit"))
        Room3dDecor.values().forEach { item -> assertTrue(item.id, json.contains("\"Decor_${item.id}__body\"")) }
        assertFalse(file("src/main/assets/rooms/room.glb").exists())
        assertEquals("kitty", Room3dDecor.room3dId(true, HomeRoomTheme.KITTY))
        HomeRoomTheme.values().filter { it != HomeRoomTheme.KITTY }.forEach { theme ->
            assertEquals(theme.name, null, Room3dDecor.room3dId(true, theme))
        }
        HomeRoomTheme.values().forEach { theme -> assertEquals(theme.name, null, Room3dDecor.room3dId(false, theme)) }
    }

    @Test fun `accessories are shown by default and a hidden one stays hidden`() {
        assertEquals(Room3dDecor.values().toList(), Room3dDecor.shown(emptySet()))
        val shown = Room3dDecor.shown(setOf("tv", "toys"))
        assertFalse(Room3dDecor.TV in shown); assertFalse(Room3dDecor.TOYS in shown)
        assertTrue(Room3dDecor.CAT_TREE in shown)
        assertEquals(listOf("cat_tree", "tv"), Room3dDecor.ids(setOf(Room3dDecor.TV, Room3dDecor.CAT_TREE)))
        assertEquals("lavender", Room3dDecor.themeId(HomeRoomTheme.LAVENDER))
    }

    @Test fun `Home sends the room and its accessories to the 3D page, Outhome does not`() {
        val main = main("MainActivity.kt")
        val web = main("render3d/WebViewPet.kt")
        assertTrue(main.contains("room3d = com.pyincc.pet.render3d.Room3dDecor.room3dId(storeOffer.room3d, roomTheme)"))
        assertTrue(main.contains("testTag(\"home_decor_room3d\")"))
        assertTrue(main.contains("localPreferences.saveHiddenRoomDecor(hiddenRoomDecor)"))
        assertTrue(web.contains("currentRoom?.let { put(\"room3d\", it); put(\"decor\", org.json.JSONArray(currentDecor)) }"))
        // Pet ngoài Home dùng WebViewPet không có room3d: không tải phòng.
        val presence = main("presence/PetPresenceService.kt")
        assertFalse(presence.contains("room3d"))
        // Ảnh phòng 2D vẫn nằm dưới, dự phòng khi phòng 3D không tải được.
        assertTrue(main.contains("RoomBackdrop(theme = roomTheme)"))
    }
}
