package gg.rsmod.plugins.content.inter.gameframe

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.varp.VarpSet
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** RESET-TOTAL-XP-1812: "Reset XP Total" (orb op 8 = opcode 10) puts the XP counter back to 0; "Toggle XP Total" leaves it. */
class XpCounterOrbTests {
    private fun player(counter: Int): Player {
        val player = mockk<Player>(relaxed = true)
        val varps = VarpSet(setOf(XpCounterOrb.COUNTER_VARP))
        varps.setState(XpCounterOrb.COUNTER_VARP, counter)
        every { player.varps } returns varps
        return player
    }

    @Test
    fun `Reset XP Total empties the counter`() {
        val p = player(3_146_700)
        assertTrue(XpCounterOrb.click(p, 10))
        assertEquals(0, p.varps[XpCounterOrb.COUNTER_VARP].state)
    }

    @Test
    fun `Toggle XP Total does not touch the counter`() {
        val p = player(3_146_700)
        assertFalse(XpCounterOrb.click(p, 61))
        assertEquals(3_146_700, p.varps[XpCounterOrb.COUNTER_VARP].state)
    }
}
