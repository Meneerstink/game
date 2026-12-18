package gg.rsmod.plugins.content.mechanics.npcwalk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * HERC-NPC-RONDLOOP-1OP8: OSRS wander rate 1 in 8 per server tick (donor TSPS-241 NPCMovementCoordinator.ts:9/59,
 * docs/npc-spawns.md "Wander rate"); was a fixed 15..30 ticks.
 */
class NpcRandomWalkTests {
    @Test
    fun `the donor odds - 1 in 8, cap 100`() {
        assertEquals(8, NpcRandomWalk.WANDER_ODDS)
        assertEquals(100, NpcRandomWalk.MAX_DELAY)
    }

    @Test
    fun `a hit on the first roll is 1 tick, a hit on the third is 3`() {
        assertEquals(1, NpcRandomWalk.nextDelay { 0 })
        val rolls = ArrayDeque(listOf(5, 7, 0))
        assertEquals(3, NpcRandomWalk.nextDelay { bound -> assertEquals(7, bound); rolls.removeFirst() })
    }

    @Test
    fun `never a hit stops at the cap`() {
        assertEquals(NpcRandomWalk.MAX_DELAY, NpcRandomWalk.nextDelay { 1 })
    }

    @Test
    fun `fixed random - P(1 tick) is 1 in 8 and the mean is 8`() {
        val random = Random(18122026L)
        val n = 200_000
        val delays = IntArray(n) { NpcRandomWalk.nextDelay { random.nextInt(it + 1) } }
        val pOne = delays.count { it == 1 }.toDouble() / n
        val mean = delays.average()
        assertTrue("P(1)=$pOne", pOne in 0.120..0.130)
        assertTrue("mean=$mean", mean in 7.85..8.15)
        // The old fixed 15..30 never walked within 14 ticks; now a walk starts within 14 ticks ~85% of the time (1 - (7/8)^14).
        val within14 = delays.count { it <= 14 }.toDouble() / n
        assertTrue("within14=$within14", within14 in 0.84..0.86)
    }
}
