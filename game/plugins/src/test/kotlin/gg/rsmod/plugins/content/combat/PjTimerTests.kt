package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * N97 (owner VRAGEN 54 = B, 2026-10-21): 17 ticks (10.2 s) between players. SPELER-20261229-32: 8 ticks (4.8 s, OSRS Wiki "PJ timer") as soon as
 * a monster is on either side, so after a fight with one monster the next can be attacked as soon as in OSRS.
 */
class PjTimerTests {
    @Test
    fun `the PJ window is 17 ticks between players and 8 with a monster`() {
        val player = mockk<Player>()
        val npc = mockk<Npc>()
        assertEquals(17, Combat.pjTicks(player, player))
        assertEquals(8, Combat.pjTicks(npc, player))
        assertEquals(8, Combat.pjTicks(player, npc))
        assertEquals(8, Combat.pjTicks(npc, npc))
    }
}
