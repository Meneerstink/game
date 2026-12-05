package gg.rsmod.plugins.content.mechanics.hud

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RUNELITE-PLUGINS-12/07: RuneLite Boss Timers, server half. The boss list is RuneLite's Boss enum (by npc name, pet item as
 * icon); the client gets `bosst|<pet>|<ticks>|<name>` with this server's own respawn delay.
 */
class BossTimersTests {

    @Test
    fun `the RuneLite bosses are in the list with their pet`() {
        assertEquals("Pet general graardor", BossTimers.BOSSES["general graardor"])
        assertEquals("Prince black dragon", BossTimers.BOSSES["king black dragon"])
        assertEquals("Pet dark core", BossTimers.BOSSES["corporeal beast"])
        assertEquals("Vet'ion jr.", BossTimers.BOSSES["calvar'ion"])
        assertTrue(BossTimers.BOSSES.keys.all { it == it.lowercase() }, "keys are lower case npc names")
        assertTrue("man" !in BossTimers.BOSSES)
    }

    @Test
    fun `payload carries pet, ticks and name and never an extra field`() {
        assertEquals("bosst|12816|150|General Graardor", BossTimers.payload(12816, 150, "General Graardor"))
        assertEquals("bosst|-1|50|A b", BossTimers.payload(-1, 50, "A|b"))
    }

    @Test
    fun `Boss Timers is in the plugin list, on by default`() {
        assertTrue("bosstimers" in ClientHudConfig.PLUGINS)
        assertTrue("itemcharges" in ClientHudConfig.PLUGINS)
    }
}
