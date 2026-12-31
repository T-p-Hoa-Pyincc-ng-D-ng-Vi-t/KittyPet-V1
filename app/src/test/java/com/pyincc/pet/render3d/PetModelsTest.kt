package com.pyincc.pet.render3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

/** Một bản app cho mọi Pet: mỗi Pet trong danh sách có model.glb, trang 3D chỉ đọc đúng các file đó. */
class PetModelsTest {
    @Test fun `unknown or unsafe Pet names fall back to the default Pet`() {
        assertEquals("pet1", PetModels.safeId(null))
        assertEquals("pet1", PetModels.safeId("../pinkpet"))
        assertEquals("kitty", PetModels.safeId("kitty"))
    }

    @Test fun `page hash carries the renderer hint and the Pet name`() {
        assertEquals("#pet=kitty", PetModels.pageHash("kitty", compatibility = false))
        assertEquals("#cpu&pet=pet1", PetModels.pageHash("pet1", compatibility = true))
        assertEquals("#pet=pet1", PetModels.pageHash("x/y", compatibility = false))
    }

    @Test fun `WebView may read only the listed Pet models`() {
        assertTrue(PetModels.isPetAssetRequest("/assets/pets/kitty/model.glb"))
        assertTrue(PetModels.isPetAssetRequest("/assets/pets/pet1/model.glb"))
        assertTrue(PetModels.isPetAssetRequest("/assets/pets/kitty/skins/sleep.webp"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pets/pet1/skins/pink.webp"))
        assertTrue(PetModels.isPetAssetRequest("/assets/pets/pet1/skins/sleep.webp"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pets/pet1/skins/other.webp"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pets/pet1/portrait-original.webp"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pets/other/model.glb"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pets/kitty/../../x.glb"))
        assertFalse(PetModels.isPetAssetRequest("/assets/pinkpet.glb"))
    }

    @Test fun `every listed Pet ships a model, every skin its texture and every choice a portrait`() {
        val root = sequenceOf(Path.of("src/main/assets"), Path.of("app/src/main/assets")).first(Files::exists)
        PetModels.all.forEach { assertTrue(it.id, Files.isRegularFile(root.resolve(PetModels.assetPath(it.id)))) }
        PetModels.choices.forEach { (choice, _) ->
            PetModels.skinTexturePath(choice)?.let { assertTrue(it, Files.isRegularFile(root.resolve(it))) }
            assertTrue(choice.key, Files.isRegularFile(root.resolve(PetModels.portraitPath(choice))))
        }
    }

    @Test fun `Home starts with Pet 1 in its own fur and a saved choice survives a restart`() {
        assertEquals(PetModels.Choice("pet1", PetModels.ORIGINAL), PetModels.parse(null))
        assertEquals(PetModels.Choice("kitty", PetModels.ORIGINAL), PetModels.parse(PetModels.Choice("kitty", PetModels.ORIGINAL).key))
        // 19/12/2026: skin lông hồng của Pet 1 đã bỏ; lựa chọn cũ đã lưu quay về Pet 1 nguyên mẫu.
        assertEquals(PetModels.Choice("pet1", PetModels.ORIGINAL), PetModels.parse("pet1:pink"))
        assertEquals(PetModels.DEFAULT, PetModels.parse("cat:x:y"))
        assertEquals(2, PetModels.choices.size)
    }

    @Test fun `a sleeping Pet swaps to its closed-eye texture and back`() {
        val kitty = PetModels.Choice("kitty", PetModels.ORIGINAL)
        val pet1 = PetModels.Choice("pet1", PetModels.ORIGINAL)
        assertEquals(PetModels.SLEEP_FACE, PetModels.skinFor(kitty, sleeping = true))
        assertEquals(PetModels.ORIGINAL, PetModels.skinFor(kitty, sleeping = false))
        assertEquals(PetModels.SLEEP_FACE, PetModels.skinFor(pet1, sleeping = true))
        assertEquals(PetModels.ORIGINAL, PetModels.skinFor(pet1, sleeping = false))
    }
}
