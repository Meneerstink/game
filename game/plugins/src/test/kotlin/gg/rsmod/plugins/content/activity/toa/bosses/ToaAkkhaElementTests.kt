package gg.rsmod.plugins.content.activity.toa.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.spyk
import io.mockk.verify
import kotlin.test.Test

/**
 * TOA-TESTGATEN 02 (kaart TOA rij E24, nachtrun 02-12): Akkha's quadrant effects after an elemental hit and his Defence floor.
 * Wiki Akkha / Strategies 1108-1153: Fire = burn (5 per hit, spreads to players next to the burning one), Shadow = -3 to the
 * combat stats + small extra hits, Defence never drained below 70.
 */
class ToaAkkhaElementTests {
    private fun player(tile: Tile): Player = mockk(relaxed = true) {
        every { isOnline } returns true
        every { isDead() } returns false
        every { this@mockk.tile } returns tile
    }

    /** A spy whose own [ToaEncounter.attack] is recorded but does nothing (the engine hit path is covered elsewhere). */
    private fun session(vararg players: Player): AkkhaCombat.Session {
        val f = ToaTestFixture()
        val s = spyk(AkkhaCombat.Session(f.npc, ToaTestContext(players = players.toList())))
        every { s.attack(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()) } just runs
        every { s.gfx(any(), any()) } just runs
        return s
    }

    // centre = spawn (3200,3200) + (1,1) = 3201,3201: west+north = FIRE, east+north = SHADOW.
    @Test fun `Fire quadrant burns four times for 5 and the burn spreads to an adjacent player`() {
        val burning = player(Tile(3195, 3205)); val neighbour = player(Tile(3196, 3205)); val far = player(Tile(3190, 3210))
        val s = session(burning, neighbour, far)
        s.elementalHit(burning, 20, showGraphic = false)
        repeat(AkkhaCombat.STATS.speed * 5) { s.cycle() }
        verify(exactly = 4) { s.attack(burning, 5, null, any(), any(), any(), false, any(), 5, any(), any()) }
        verify(atLeast = 1) { s.attack(neighbour, 5, null, any(), any(), any(), false, any(), 5, any(), any()) }
        verify(exactly = 0) { s.attack(far, 5, null, any(), any(), any(), false, any(), 5, any(), any()) }
    }

    @Test fun `a second Fire hit while burning does not stack a second burn`() {
        val p = player(Tile(3195, 3205))
        val s = session(p)
        s.elementalHit(p, 20, showGraphic = false); s.cycle(); s.elementalHit(p, 20, showGraphic = false)
        repeat(AkkhaCombat.STATS.speed * 5) { s.cycle() }
        verify(exactly = 4) { s.attack(p, 5, null, any(), any(), any(), false, any(), 5, any(), any()) }
    }

    @Test fun `Shadow quadrant drains attack strength defence ranged and magic by 3 and adds three hits of 3`() {
        val p = player(Tile(3205, 3205))
        val skills = mockk<gg.rsmod.game.model.skill.SkillSet>(relaxed = true)
        every { p.skills } returns skills
        val s = session(p)
        s.elementalHit(p, 20, showGraphic = false)
        repeat(10) { s.cycle() }
        listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE, Skills.RANGED, Skills.MAGIC).forEach { skill ->
            verify(exactly = 1) { skills.alterCurrentLevel(skill, -3, any()) }
        }
        verify(exactly = 3) { s.attack(p, 3, null, any(), any(), any(), false, any(), 3, any(), any()) }
        verify(exactly = 0) { s.attack(p, 5, null, any(), any(), any(), false, any(), 5, any(), any()) }
    }

    @Test fun `Akkha's Defence is restored to the floor of 70 every tick`() {
        val f = ToaTestFixture()
        every { f.npc.stats.getCurrentLevel(2) } returns 40
        val s = AkkhaCombat.Session(f.npc, ToaTestContext())
        s.cycle()
        verify { f.npc.stats.setCurrentLevel(2, 70) }
    }
}
