package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.items.osrs.AncientGodsword
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AUDIT-3012: distances to a large monster were measured to his south-west corner. From his north or east side the granite maul never smashed, the
 * Ancient godsword's mark broke at once, and nobody beyond fifteen tiles of Zebak's corner could shoot him.
 */
class BodyReachTests {
    private val body = Tile(3200, 3200)

    private fun monster(size: Int): Npc = mockk<Npc>(relaxed = true).also {
        every { it.tile } returns body
        every { it.getSize() } returns size
    }

    private fun player(tile: Tile): Player = mockk<Player>(relaxed = true).also {
        every { it.tile } returns tile
        every { it.getSize() } returns 1
    }

    @Test
    fun `every side of a body is as near as its corner`() {
        for (size in listOf(1, 3, 5, 9)) for (radius in listOf(1, 2, 15)) {
            val npc = monster(size)
            val last = size - 1
            for (along in 0..last) {
                for ((tile, name) in listOf(
                    body.transform(-radius, along) to "west", body.transform(last + radius, along) to "east",
                    body.transform(along, -radius) to "south", body.transform(along, last + radius) to "north",
                )) {
                    assertEquals(true, Combat.bodyWithin(tile, npc, radius), "$name size=$size radius=$radius")
                    assertEquals(false, Combat.bodyWithin(tile, npc, radius - 1), "$name size=$size one less than $radius")
                    assertEquals(true, Combat.bodiesWithin(player(tile), npc, radius), "$name size=$size radius=$radius")
                    assertEquals(true, Combat.bodiesWithin(npc, player(tile), radius), "$name, the monster asks")
                    assertEquals(false, Combat.bodiesWithin(player(tile), npc, radius - 1), "$name size=$size")
                }
            }
            assertEquals(false, Combat.bodyWithin(body.transform(0, 0, 1), npc, 15), "another floor")
        }
    }

    @Test
    fun `the mark of the Ancient godsword holds beside a large monster and breaks five tiles away`() {
        val npc = monster(7)
        assertEquals(false, AncientGodsword.escaped(player(body.transform(7, 6)), npc), "beside his east side")
        assertEquals(false, AncientGodsword.escaped(player(body.transform(10, 0)), npc), "four tiles")
        assertEquals(true, AncientGodsword.escaped(player(body.transform(11, 0)), npc), "five tiles")
        val foe = monster(1)
        assertEquals(false, AncientGodsword.escaped(player(body.transform(4, 0)), foe))
        assertEquals(true, AncientGodsword.escaped(player(body.transform(-5, 0)), foe))
    }
}
