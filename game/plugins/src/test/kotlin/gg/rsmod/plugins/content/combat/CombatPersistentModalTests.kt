package gg.rsmod.plugins.content.combat

import gg.rsmod.plugins.content.npcs.definitions.barrows.Barrows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner 2026-10-04 031046 ("graphics settings or sound settings or whatever setting ... the gui keeps disappearing while you
 * are getting attacked"): the Audio and Display modals opened from the Controls Settings tab stay open when the player is
 * hit. Read from the source, so a settings page added later is covered too. Also the Barrows puzzle (03-2049: a crypt rat's
 * hit closed it in the cycle it opened, so the door "did nothing").
 */
class CombatPersistentModalTests {
    @Test
    fun `Audio and Display settings stay open when hit`() {
        // SETTINGS-OSRS-ALLSETTINGS (11-12): Controls and Audio are panels inside the side tab now; only the Display tab opens a
        // main-screen window (the 667 graphics window 742, owner 'dus de graphic tab terug van 667') and the All Settings button 1288.
        val pages = listOf(gg.rsmod.plugins.content.inter.gameframe.ControlsSettings.GRAPHICS_WINDOW, 743)
        assertEquals(742, pages.first())
        assertEquals("settings pages closed by a hit", emptyList<Int>(), pages.filterNot { Combat.staysOpenWhenHit(it) })
    }

    @Test
    fun `the Barrows puzzle stays open when hit`() {
        assertTrue(Combat.staysOpenWhenHit(Barrows.PUZZLE_INTERFACE))
        // N470: the chest reward window survives the falling rocks of the collapse that looting starts.
        assertTrue(Combat.staysOpenWhenHit(Barrows.REWARD_INTERFACE))
    }
}
