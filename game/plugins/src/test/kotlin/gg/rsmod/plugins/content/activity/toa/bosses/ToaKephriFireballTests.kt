package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TOA-TESTGATEN 04 (kaart TOA rij E33, nachtrun 02-12). Kephri fireball (Wiki Strategies 940-950 + RuneLite KephriDetector): the bomb
 * lands on the tiles shown when it is cast (shadow 1447 = 4 ticks), only a player still on such a tile is hit, with magic damage
 * that Protect from Magic reduces (1/3 kept), never made safe. Swarms (wiki Kephri_Shield_Spawn_locations.png): six 3-tile spawn
 * sites on the arena edge (NE, SE, S, SW, NW, N), used clockwise from a random start.
 */
class ToaKephriFireballTests {
    private fun player(tile: () -> Tile): Player = mockk(relaxed = true) {
        every { isOnline } returns true; every { isDead() } returns false; every { this@mockk.tile } answers { tile() }
    }

    @Test fun `a fireball hits only players still on the shown tiles, as reducible magic`() {
        var moverAt = Tile(3195, 3195)
        val stayer = player { Tile(3190, 3190) }
        val mover = player { moverAt }
        val f = ToaTestFixture()
        val s = spyk(KephriCombat.Session(f.npc, ToaTestContext(players = listOf(stayer, mover))))
        every { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } just runs
        every { s.gfx(any(), any()) } just runs
        s.autoDirector = {}; s.specialDirector = {}
        s.fireball(s.players().map { Tile(it.tile) }, 4, 24, 1, 3)
        verify(exactly = 2) { s.gfx(1447, any()) }
        moverAt = Tile(3197, 3195)
        repeat(3) { s.cycle() }
        verify(exactly = 0) { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) }
        repeat(2) { s.cycle() }
        verify(exactly = 1) { s.attack(stayer, any(), CombatClass.MAGIC, any(), 1, 3, false, any(), any(), any(), any()) }
        verify(exactly = 0) { s.attack(mover, any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test fun `swarms spawn clockwise on the six 3-tile edge sites`() {
        val f = ToaTestFixture()
        val s = spyk(KephriCombat.Session(f.npc, ToaTestContext()))
        val schedule = slot<List<Pair<Int, Tile>>>()
        every { s.swarms(capture(schedule), any(), any(), any()) } just runs
        s.rechargeDirector(s)
        val c = Tile(3202, 3202) // spawn 3200,3200 + (2,2)
        val sites = listOf(
            (2..4).map { c.transform(7, it) }, (-6..-4).map { c.transform(7, it) }, (0..2).map { c.transform(it, -9) },
            (-6..-4).map { c.transform(-8, it) }, (2..4).map { c.transform(-8, it) }, (0..2).map { c.transform(it, 7) })
        val siteOf = schedule.captured.map { (_, t) -> sites.indexOfFirst { site -> site.any { it.x == t.x && it.z == t.z } } }
        assertTrue(siteOf.none { it < 0 }, "every swarm starts on one of the six edge sites: ${schedule.captured}")
        siteOf.zipWithNext().forEach { (a, b) -> assertEquals((a + 1) % 6, b, "clockwise order $siteOf") }
        assertTrue(schedule.captured.zipWithNext().all { (a, b) -> b.first >= a.first }, "spawn ticks never go back")
    }
}
