package com.pyincc.pet.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bước 5 (18/12/2026): chỉ PyinccCore AI gọi plugin, chỉ khi người dùng đã bật và phần có sẵn không trả lời được. */
class PetPluginsTest {
    private fun sentence(installed: Boolean = true, enabled: Boolean = true, costsMoney: Boolean = false) = PetPlugin(
        "sentence", "Hiểu câu", PetPlugin.Kind.SENTENCE_UNDERSTANDING, 40_000_000L, "Apache-2.0", "files/plugins/sentence",
        installed = installed, enabled = enabled, costsMoney = costsMoney,
    )
    private fun ask(core: PetCoreAiOrchestrator, text: String) =
        core.dispatch(PetCoreAiOrchestrator.Request(PetCoreAiOrchestrator.Source.TEXT, text = text, nowMs = 1_000L))

    @Test fun `V1 ships no plugin and never calls one`() {
        val core = PetCoreAiOrchestrator()
        assertTrue(core.plugins.all().isEmpty())
        assertEquals(PetCoreAiOrchestrator.Route.UNAVAILABLE, ask(core, "kéo đi").route)
    }

    @Test fun `built-in answers come first, the enabled plugin only when they have none`() {
        val core = PetCoreAiOrchestrator(plugins = PetPluginRegistry(listOf(sentence())))
        assertEquals(PetCoreAiOrchestrator.Route.LOCAL_DIALOGUE, ask(core, "xin chào").route)
        val decision = ask(core, "kéo đi")
        assertEquals(PetCoreAiOrchestrator.Route.PLUGIN, decision.route)
        assertEquals("sentence", decision.pluginId)
    }

    @Test fun `a plugin that is off, removed or costs money is never called`() {
        listOf(sentence(enabled = false), sentence(installed = false), sentence(costsMoney = true)).forEach {
            val core = PetCoreAiOrchestrator(plugins = PetPluginRegistry(listOf(it)))
            assertEquals(PetCoreAiOrchestrator.Route.UNAVAILABLE, ask(core, "kéo đi").route)
        }
    }

    @Test fun `user can turn a plugin off and remove it, but cannot turn on a paid one`() {
        val registry = PetPluginRegistry(listOf(sentence(), sentence(costsMoney = true).copy(id = "paid", enabled = false)))
        assertFalse(registry.setEnabled("paid", true))
        assertTrue(registry.setEnabled("sentence", false))
        assertNull(registry.usable(PetPlugin.Kind.SENTENCE_UNDERSTANDING))
        assertTrue(registry.setEnabled("sentence", true))
        assertTrue(registry.uninstall("sentence"))
        assertNull(registry.usable(PetPlugin.Kind.SENTENCE_UNDERSTANDING))
        assertFalse(registry.setEnabled("sentence", true))
    }

    @Test fun `a plugin without name, size, licence or storage is not used`() {
        val core = PetCoreAiOrchestrator(plugins = PetPluginRegistry(listOf(sentence().copy(license = ""))))
        assertEquals(PetCoreAiOrchestrator.Route.UNAVAILABLE, ask(core, "kéo đi").route)
    }
}
