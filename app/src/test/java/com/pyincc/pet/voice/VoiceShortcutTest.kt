package com.pyincc.pet.voice
import com.pyincc.pet.petlife.PetAction
import org.junit.Assert.*
import org.junit.Test
class VoiceShortcutTest {
    @Test fun customPhraseResolvesToCanonicalPetAction() {
        val shortcuts = VoiceShortcuts()
        shortcuts.register("Bánh ú", PetAction.REST)
        assertEquals(PetAction.REST, shortcuts.resolve("  BÁNH Ú! "))
        assertNull(shortcuts.resolve("không có"))
    }
    @Test fun blankShortcutIsRejected() {
        assertFalse(VoiceShortcuts().register("   ", PetAction.WAKE))
    }
    @Test fun equivalentPhraseReplacementSurvivesCanonicalSnapshotReload() {
        val aliases = VoiceShortcuts()
        aliases.register("Go", PetAction.WAKE)
        aliases.register("go!", PetAction.REST)
        val reloaded = VoiceShortcuts()
        aliases.snapshot().forEach { (key, action) -> reloaded.register(key, action) }
        assertEquals(1, aliases.snapshot().size)
        assertEquals(PetAction.REST, reloaded.resolve("GO"))
    }
}
