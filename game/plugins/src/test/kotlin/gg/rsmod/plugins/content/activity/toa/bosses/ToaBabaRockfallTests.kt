package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test

/**
 * TOA-TESTGATEN 03 (kaart TOA rij E29, nachtrun 02-12): Ba-Ba Rockfall (Strategies 1338-1349): a rock is telegraphed on the tile of
 * every player when cast, only a player still on that tile when it lands is hit, and two debris piles appear with 10 hp per
 * room participant. The 4-tick fall uses the short shadow 2251 (RuneLite BabaDetector).
 */
class ToaBabaRockfallTests {
    @Test fun `a rock falls on each player's tile, only players who stay are hit, and two debris piles spawn`() {
        var moverTile = Tile(3195, 3195)
        val stayer = mockk<Player>(relaxed = true) {
            every { isOnline } returns true; every { isDead() } returns false; every { tile } returns Tile(3190, 3190)
        }
        val mover = mockk<Player>(relaxed = true) {
            every { isOnline } returns true; every { isDead() } returns false; every { tile } answers { moverTile }
        }
        val f = ToaTestFixture()
        val s = spyk(BabaCombat.Session(f.npc, ToaTestContext(players = listOf(stayer, mover), partySize = 2)))
        s.nextAttack = Int.MAX_VALUE
        every { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } just runs
        every { s.gfx(any(), any()) } just runs
        every { s.spawn(any(), any(), any(), any(), any()) } returns null
        val debris = listOf(Tile(3210, 3210), Tile(3214, 3210))

        s.rockfall(4, 24, debris)
        verify(exactly = 4) { s.gfx(2251, any()) } // 2 player tiles + 2 debris tiles, short shadow for a 4-tick fall
        moverTile = Tile(3197, 3195)
        repeat(3) { s.cycle() }
        verify(exactly = 0) { s.attack(any(), any(), null, any(), any(), any(), false, any(), any(), any(), any()) }
        repeat(3) { s.cycle() }
        verify(exactly = 1) { s.attack(stayer, any(), null, any(), any(), any(), false, any(), any(), any(), any()) }
        verify(exactly = 0) { s.attack(mover, any(), null, any(), any(), any(), false, any(), any(), any(), any()) }
        debris.forEach { t -> verify(exactly = 1) { s.spawn(11784, t, match { it.hp == 20 }, false, false) } }
    }

    @Test fun `a slower fall uses the long shadow`() {
        val f = ToaTestFixture()
        val s = spyk(BabaCombat.Session(f.npc, ToaTestContext()))
        every { s.gfx(any(), any()) } just runs
        s.rockfall(6, 24, listOf(Tile(3210, 3210), Tile(3214, 3210)))
        verify(exactly = 2) { s.gfx(2250, any()) }
    }
}
