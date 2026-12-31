package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Npcs
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** OSRS Wiki "Kalphite Queen/Strategies": 1/20 a hit, only near a cocoon. */
class KalphiteCocoonsTests {
    @Test
    fun `thirteen cocoons, each worker hatches beside its own, only on the queen's floor`() {
        assertEquals(13, KalphiteCocoons.COCOONS.map { it.tile }.toSet().size)
        assertTrue(KalphiteCocoons.COCOONS.all { it.tile.getDistance(it.hatch) == 2 })
        assertTrue(KalphiteCocoons.near(Tile(3480, 9495, 0)).isNotEmpty())
        assertTrue(KalphiteCocoons.near(Tile(3480, 9495, 2)).isEmpty())
        assertTrue(KalphiteCocoons.near(Tile(3300, 9495, 0)).isEmpty())
    }

    @Test
    fun `only the queen rolls, one in twenty`() {
        val player = mockk<Player>(relaxed = true)
        val asked = mutableListOf<Int>()
        fun hit(id: Int) {
            val npc = mockk<Npc>(relaxed = true)
            every { npc.id } returns id
            every { npc.isDead() } returns false
            KalphiteCocoons.onQueenHit(player, npc) { bound -> asked += bound; 1 }
        }
        hit(Npcs.KALPHITE_WORKER)
        assertEquals(emptyList(), asked)
        hit(Npcs.KALPHITE_QUEEN)
        hit(Npcs.KALPHITE_QUEEN_1160)
        assertEquals(listOf(20, 20), asked)
    }
}
