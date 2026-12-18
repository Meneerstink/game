package gg.rsmod.plugins.content.areas.wilderness

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * MA-OSRS-1512/03: the Mage Arena II follower fight times out (Wiki "Fighting the followers"). Donor Zenyte
 * MageArenaBossBase.processNPC: `(!isUnderCombat() && ++counter > 200)` -> the follower leaves without a drop.
 */
class MageArenaIIIdleDespawnTests {
    @Test
    fun `donor value - 200 ticks without a combat target, the 201st leaves`() {
        assertEquals(200, MageArenaIIEncounter.IDLE_DESPAWN_TICKS)
        var count = 0
        var leftAt = -1
        for (tick in 1..300) {
            val (c, leave) = MageArenaIIEncounter.idleTick(count, inCombat = false)
            count = c
            if (leave) { leftAt = tick; break }
        }
        assertEquals(201, leftAt)
    }

    @Test
    fun `ticks in combat do not count, and the count never resets (donor counter)`() {
        var count = 0
        repeat(150) { count = MageArenaIIEncounter.idleTick(count, inCombat = false).first }
        repeat(1000) { val (c, leave) = MageArenaIIEncounter.idleTick(count, inCombat = true); count = c; assertTrue(!leave) }
        assertEquals(150, count)
        repeat(50) { val (c, leave) = MageArenaIIEncounter.idleTick(count, inCombat = false); count = c; assertTrue(!leave) }
        assertEquals(true, MageArenaIIEncounter.idleTick(count, inCombat = false).second)
    }

    @Test
    fun `the follower watch uses the idle counter on the combat target`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/areas/wilderness/MageArenaIIEncounter.kt").readText()
        assertTrue("idleTick(idle, npc.getCombatTarget() != null)" in src && "if (timedOut ||" in src)
    }

    /** MA-OSRS-1512/06: Zenyte MageArenaBossBase.java:87 - owner more than 25 tiles away (straight line) or on another floor. */
    @Test
    fun `donor value - the follower leaves past 25 tiles or on another floor`() {
        assertEquals(25, MageArenaIIEncounter.OWNER_LEAVE_DISTANCE)
        val npc = gg.rsmod.game.model.Tile(3105, 3934, 0)
        assertTrue(!MageArenaIIEncounter.ownerOutOfReach(gg.rsmod.game.model.Tile(3130, 3934, 0), npc)) // 25 straight: stays
        assertTrue(MageArenaIIEncounter.ownerOutOfReach(gg.rsmod.game.model.Tile(3131, 3934, 0), npc)) // 26: leaves
        assertTrue(!MageArenaIIEncounter.ownerOutOfReach(gg.rsmod.game.model.Tile(3122, 3951, 0), npc)) // 17,17 = 24.04: stays
        assertTrue(MageArenaIIEncounter.ownerOutOfReach(gg.rsmod.game.model.Tile(3123, 3952, 0), npc)) // 18,18 = 25.46: leaves
        assertTrue(MageArenaIIEncounter.ownerOutOfReach(gg.rsmod.game.model.Tile(3105, 3934, 1), npc)) // other floor
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/areas/wilderness/MageArenaIIEncounter.kt").readText()
        assertTrue("ownerOutOfReach(player.tile, npc.tile)" in src && "NORMAL_VIEW_DISTANCE" !in src)
    }
}
