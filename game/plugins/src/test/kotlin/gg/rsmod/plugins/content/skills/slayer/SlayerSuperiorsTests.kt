package gg.rsmod.plugins.content.skills.slayer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS-ONTBREKEND-2012/13: the superior Slayer monsters (OSRS Wiki 'Superior slayer monster'). */
class SlayerSuperiorsTests {
    @Test
    fun `the roster is the 24 imported superiors, each once`() {
        assertEquals((15383..15403).toList() + listOf(15411, 15412, 15414), SlayerSuperiors.ROSTER.map { it.id })
        assertEquals(24, SlayerSuperiors.BY_ID.size)
        assertEquals(SlayerSuperiors.ROSTER.map { it.id }, SlayerSuperiors.IDS.toList())
        assertEquals((15383..15403).toList(), SlayerSuperiorCombat.ids.toList(), "wyrm, drake and hydra superiors fight in KaruulmCombat")
    }

    @Test
    fun `a kill finds its superior by the cache name of the monster, case free`() {
        assertEquals(15401, SlayerSuperiors.forInferior("Abyssal demon")?.id)
        assertEquals(15391, SlayerSuperiors.forInferior("bloodveld")?.id)
        assertEquals(15392, SlayerSuperiors.forInferior("Mutated Bloodveld")?.id)
        assertEquals(15399, SlayerSuperiors.forInferior("Gargoyle")?.id)
        assertNull(SlayerSuperiors.forInferior("Goblin"))
        assertNull(SlayerSuperiors.forInferior("Greater abyssal demon"))
    }

    @Test
    fun `unique chance is 1 in 200 minus (slayer level + 55) squared over 125, in sixteenths`() {
        // Wiki: Crushing hand 1/171.2, Greater abyssal demon 1/43.2, Nuclear smoke devil 1/24.77.
        assertEquals(2739, SlayerSuperiors.uniqueTotal(SlayerSuperiors.BY_ID.getValue(15383)))
        assertEquals(691, SlayerSuperiors.uniqueTotal(SlayerSuperiors.BY_ID.getValue(15401)))
        assertEquals(396, SlayerSuperiors.uniqueTotal(SlayerSuperiors.BY_ID.getValue(15398)))
        SlayerSuperiors.ROSTER.forEach { assertTrue(SlayerSuperiors.uniqueTotal(it) > 18, it.name) }
    }

    @Test
    fun `the OSRS chances and leave timers`() {
        assertEquals(200, SlayerSuperiors.CHANCE)
        assertEquals(180, SlayerSuperiors.KRYSTILIA_CHANCE)
        assertEquals(200, SlayerSuperiors.IDLE_TICKS)
        assertEquals("Bigger and Badder", SlayerSuperiors.UNLOCK_NAME)
        assertEquals(listOf(25477, 26157, 23755, 23751), SlayerSuperiors.UNIQUES)
    }

    @Test
    fun `every superior gives more Slayer xp than zero and has a death animation`() {
        SlayerSuperiors.ROSTER.forEach {
            assertTrue(it.slayerXp > 0 && it.hp > 0 && it.maxHit > 0 && it.deathAnim > 0, it.name)
            assertEquals(5, it.defence.size, it.name)
        }
    }

    @Test
    fun `the eternal ring never loses a charge and is made at 75 Crafting for 15 xp`() {
        assertEquals(0, SlayerRings.charges(SlayerRings.ETERNAL_RING))
        assertNull(SlayerRings.replacement(SlayerRings.ETERNAL_RING))
        assertEquals(75, SlayerRings.ETERNAL_RING_LEVEL)
        assertEquals(15.0, SlayerRings.ETERNAL_RING_XP)
        assertEquals(SlayerRings.ETERNAL_GEM, SlayerSuperiors.ETERNAL_GEM)
    }
}
