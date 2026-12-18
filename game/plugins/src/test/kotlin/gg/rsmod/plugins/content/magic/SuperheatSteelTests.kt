package gg.rsmod.plugins.content.magic

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.magic.superheat.Superheat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * HERC-SUPERHEAT-STAAL-1812: donor Kronos-184 SuperheatItem.java - steel from Smithing 30 with coal, smithing xp = smelting xp
 * (steel was 0, bronze 12.5), gold x2.5 with goldsmith gauntlets (Smithing cape perk = 56.2).
 */
class SuperheatSteelTests {
    @Test
    fun `iron ore turns into steel only from smithing 30 with coal`() {
        assertFalse(Superheat.ironMakesSteel(29, 2))
        assertFalse(Superheat.ironMakesSteel(30, 0))
        assertTrue(Superheat.ironMakesSteel(30, 1))
    }

    @Test
    fun `smithing xp equals the furnace xp`() {
        assertEquals(6.2, Superheat.smithingXp(Items.BRONZE_BAR, false))
        assertEquals(12.5, Superheat.smithingXp(Items.IRON_BAR, false))
        assertEquals(17.5, Superheat.smithingXp(Items.STEEL_BAR, false))
        assertEquals(22.5, Superheat.smithingXp(Items.GOLD_BAR, false))
        assertEquals(56.2, Superheat.smithingXp(Items.GOLD_BAR, true))
        assertEquals(50.0, Superheat.smithingXp(Items.RUNE_BAR, true))
    }
}
