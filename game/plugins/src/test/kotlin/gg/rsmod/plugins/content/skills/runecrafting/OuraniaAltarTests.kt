package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.plugins.content.skills.runecrafting.OuraniaAltar.Craft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OuraniaAltarTests {
    @Test
    fun `the rolls of Mod Ash's example at level 20`() {
        // "For a player with level 20, values 0-7 would give a soul rune, 8-22 give a blood rune, 23-54 give a death rune, 55-109 a law rune."
        val expected = mapOf(0..7 to Craft.SOUL, 8..22 to Craft.BLOOD, 23..54 to Craft.DEATH, 55..109 to Craft.LAW)
        for ((rolls, craft) in expected) for (roll in rolls) assertEquals(craft, OuraniaAltar.pick(20, roll), "roll $roll")
        assertEquals(Craft.AIR, OuraniaAltar.pick(20, 9_999))
    }

    @Test
    fun `every band covers the whole range and rises`() {
        assertEquals(listOf(1, 10, 20, 30, 40, 50, 60, 70, 80, 90, 99), OuraniaAltar.BANDS.map { it.first })
        for ((level, bounds) in OuraniaAltar.BANDS) {
            assertEquals(Craft.values().size, bounds.size, "band $level")
            assertTrue(bounds.toList().zipWithNext().all { (a, b) -> a < b }, "band $level")
            assertEquals(OuraniaAltar.RANGE, bounds.last(), "band $level")
        }
    }

    @Test
    fun `level bands switch at ten and at ninety-nine, a boost above 99 keeps the last`() {
        assertEquals(Craft.DEATH, OuraniaAltar.pick(9, 7))
        assertEquals(Craft.BLOOD, OuraniaAltar.pick(10, 7))
        assertEquals(Craft.BLOOD, OuraniaAltar.pick(98, 700))
        assertEquals(Craft.SOUL, OuraniaAltar.pick(99, 700))
        assertEquals(Craft.SOUL, OuraniaAltar.pick(104, 899))
        assertEquals(Craft.AIR, OuraniaAltar.pick(0, 9_999))
    }
}
