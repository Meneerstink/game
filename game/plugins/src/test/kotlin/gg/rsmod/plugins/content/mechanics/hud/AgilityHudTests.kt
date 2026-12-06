package gg.rsmod.plugins.content.mechanics.hud

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * RUNELITE-PLUGINS-12/31: the server half of RuneLite's Agility plugin - the lap message and which agility scripts are shortcuts
 * (drawn only with "Highlight agility shortcuts") and which are courses.
 */
class AgilityHudTests {

    @Test
    fun `lap payload carries the lap xp and the xp to the next level`() {
        assertEquals("agilap|86|1200", AgilityHud.payload(86, 1200))
        assertEquals("agilap|0|0", AgilityHud.payload(0, 0))
    }

    @Test
    fun `shortcut scripts and course scripts are told apart`() {
        val p = "gg.rsmod.plugins.content.skills.agility."
        assertTrue(AgilityHud.isShortcutScript(p + "Agility_shortcuts_plugin\$1"))
        assertTrue(AgilityHud.isShortcutScript(p + "Sourced_shortcuts_plugin\$bind\$1"))
        assertTrue(AgilityHud.isShortcutScript(p + "Grapple_shortcuts_plugin\$3"))
        assertTrue(AgilityHud.isShortcutScript(p + "Cliffsides_plugin\$1"))
        assertTrue(AgilityHud.isShortcutScript(p + "ShortcutSupportKt\$shortcut\$1"))
        assertFalse(AgilityHud.isShortcutScript(p + "Gnome_agility_plugin\$4"))
        assertFalse(AgilityHud.isShortcutScript(p + "Agility_pyramid_plugin\$2"))
        assertFalse(AgilityHud.isShortcutScript(p + "Werewolf_agility_plugin\$1"))
    }

    @Test
    fun `the obstacle list goes in pieces that each fit a hud payload and together hold every id`() {
        val courses = (2000 until 2150).joinToString(",")
        val shortcuts = (9000 until 9080).joinToString(",")
        val chunks = AgilityHud.chunks("agilo|$courses|$shortcuts")
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= gg.rsmod.game.model.hud.ClientHud.MAX_PAYLOAD }, chunks.toString())
        assertTrue(chunks.first().startsWith("agilo|"))
        assertTrue(chunks.drop(1).all { it.startsWith("agilo+|") })
        val gotCourses = chunks.flatMap { it.substringAfter('|').substringBefore('|').split(',').filter { s -> s.isNotEmpty() } }
        val gotShortcuts = chunks.flatMap { it.substringAfter('|').substringAfter('|').split(',').filter { s -> s.isNotEmpty() } }
        assertEquals(courses.split(','), gotCourses)
        assertEquals(shortcuts.split(','), gotShortcuts)
        assertEquals(listOf("agilo||"), AgilityHud.chunks("agilo||"))
    }

    @Test
    fun `Agility is in the plugin list, on by default`() {
        assertTrue("agility" in ClientHudConfig.PLUGINS)
        assertTrue(ClientHudConfig.SETTINGS.any { it.key == "agility.overlayColor" && it.default == "ff00ff00" })
    }
}
