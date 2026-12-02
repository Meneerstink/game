package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.World
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.plugins.content.activity.cox.rooms.CoxDuration
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * COX-TESTGATEN 01 (kaart COX rij E09, nachtrun 02-12). OSRS Wiki Chambers of Xeric 'Reward system': points for damage dealt (5 per
 * hitpoint, the full OSRS hitpoints since RAIDTIJD-OSRS 29-11); 'If a player dies in a raid, they will lose 40% of the points that they
 * had before their death. If the player dies with none, or extremely few, personal points (less than 5% of the total points before
 * death), the team's overall points are reduced instead by 5%.'
 */
class CoxPointsTests {
    private fun raid() = CoxRaid(1, CoxLayout(null, false, emptyList()), mockk<InstancedMap>(), mockk<World>(relaxed = true), "test")

    @Test fun `damage pays five points per hitpoint for trash and bosses alike at OSRS hitpoints`() {
        assertEquals(100, CoxDuration.BOSS_HP_PERCENT)
        assertEquals(250, CoxDuration.pointsFor(50, boss = false))
        assertEquals(250, CoxDuration.pointsFor(50, boss = true))
        assertEquals(0, CoxDuration.pointsFor(0, boss = true))
    }

    @Test fun `points are personal, case-insensitive and never go down by an add`() {
        val r = raid()
        r.addPoints("Alice", 1000); r.addPoints("alice", 500); r.addPoints("ALICE", -300); r.addPoints("Bob", 0)
        assertEquals(1500, r.points["alice"]); assertEquals(null, r.points["bob"])
        r.addPoints("alice", Int.MAX_VALUE)
        assertEquals(Int.MAX_VALUE, r.points["alice"])
    }

    @Test fun `a death costs 40 percent of the dead raider's own points`() {
        val r = raid()
        r.addPoints("alice", 10_000); r.addPoints("bob", 10_000)
        CoxRaids.deathPenalty(r, "Alice")
        assertEquals(6_000, r.points["alice"]); assertEquals(10_000, r.points["bob"])
    }

    @Test fun `a death with under 5 percent of the total costs the whole team 5 percent instead`() {
        val r = raid()
        r.addPoints("alice", 400); r.addPoints("bob", 10_000)
        CoxRaids.deathPenalty(r, "alice")
        assertEquals(380, r.points["alice"]); assertEquals(9_500, r.points["bob"])
        val empty = raid()
        CoxRaids.deathPenalty(empty, "carl")
        assertEquals(0, empty.points["carl"] ?: 0)
    }
}
