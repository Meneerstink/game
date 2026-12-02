package gg.rsmod.plugins.content.activity.toa.het

import gg.rsmod.plugins.api.Skills
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TOA-TESTGATEN 06 (kaart TOA rij E40, nachtrun 02-12). OSRS Wiki Path of Het / Orb of Darkness: orbs enter from the edge of the room and
 * travel in a straight line across it; a hit drains Attack, Strength and Defence by 10 and the other combat stats by 8.
 */
class HetOrbTests {
    @Test fun `every orb starts on the edge it leaves and crosses the whole floor in a straight line, on every layout`() {
        for (l in HetLayouts.ALL) for (dir in HetDir.values()) for (pickLow in listOf(true, false)) {
            val start = HetIds.orbStart(dir, l) { if (pickLow) it.first else it.last }
            assertTrue(start.x in l.minX..l.maxX && start.z in l.minZ..l.maxZ, "${l.name} $dir start $start on the floor")
            val back = start.step(dir.opposite)
            assertTrue(back.x !in l.minX..l.maxX || back.z !in l.minZ..l.maxZ, "${l.name} $dir: $start is on the edge it comes from")
            var p = start
            var steps = 0
            while (p.step(dir).let { it.x in l.minX..l.maxX && it.z in l.minZ..l.maxZ }) { p = p.step(dir); steps++ }
            if (dir.dx == 0) assertEquals(start.x, p.x) else assertEquals(start.z, p.z)
            assertEquals(if (dir.dx == 0) l.maxZ - l.minZ else l.maxX - l.minX, steps, "${l.name} $dir crosses the whole floor")
        }
    }

    @Test fun `an orb hit drains melee stats by 10 and ranged and magic by 8`() {
        assertEquals(
            listOf(Skills.ATTACK to 10, Skills.STRENGTH to 10, Skills.DEFENCE to 10, Skills.RANGED to 8, Skills.MAGIC to 8),
            HetIds.ORB_DRAIN,
        )
        assertTrue(HetIds.ORB_DRAIN.none { it.first == Skills.PRAYER || it.first == Skills.CONSTITUTION })
    }
}
