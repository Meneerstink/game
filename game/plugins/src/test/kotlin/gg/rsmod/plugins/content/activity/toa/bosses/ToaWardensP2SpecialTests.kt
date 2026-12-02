package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test

/**
 * TOA-TESTGATEN 07 (kaart TOA rij E47, nachtrun 02-12). Wardens P2 special (OSRS Wiki Tombs of Amascut/Wardens, Phase 2): while the
 * core still has more than 55% of its health the Warden fires the Divine Projectile (prayer-disabling, one of melee/ranged/magic,
 * projectiles 2204/2206/2208); at or below 55% it switches to Imprison: a marker 2210 on every player's tile, and a player still on it
 * 4 ticks later is frozen. The schedule 'every fifth attack' is ONZEKER T20 (unpublished) - the test only fixes the 55% switch.
 */
class ToaWardensP2SpecialTests {
    private fun player(): Player = mockk(relaxed = true) {
        every { attr } returns AttributeMap(); every { isOnline } returns true; every { isDead() } returns false
        every { tile } returns Tile(3201, 3201)
    }

    private fun session(p: Player, corePercent: Int): WardensCombat.Session {
        val f = ToaTestFixture()
        val s = spyk(WardensCombat.Session(f.npc, ToaTestContext(players = listOf(p))))
        every { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } just runs
        every { s.gfx(any(), any()) } just runs
        s.phaseTwoWarden = WardensCombat.Warden.ELIDINIS
        s.coreHealth = s.coreMaximum * corePercent / 100
        WardensCombat.Session::class.java.getDeclaredField("p2Attacks").apply { isAccessible = true }.setInt(s, 4)
        WardensCombat.Session::class.java.getDeclaredMethod("defaultP2").apply { isAccessible = true }.invoke(s)
        return s
    }

    @Test fun `above 55 percent core health the special is the divine projectile`() {
        val p = player()
        val s = session(p, 80)
        verify(exactly = 1) { s.attack(p, any(), any(), 4, any(), any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { s.gfx(2210, any()) }
    }

    @Test fun `at or below 55 percent the special is imprison and freezes a player who stays`() {
        val p = player()
        val s = session(p, 50)
        verify(exactly = 1) { s.gfx(2210, any()) }
        verify(exactly = 0) { s.attack(p, any(), any(), 4, any(), any(), any(), any(), any(), any(), any()) }
        repeat(5) { s.cycle() } // later(4) fires on the fifth cycle (tick 0 + 4)
        verify(atLeast = 1) { p.stopMovement() }
    }
}
