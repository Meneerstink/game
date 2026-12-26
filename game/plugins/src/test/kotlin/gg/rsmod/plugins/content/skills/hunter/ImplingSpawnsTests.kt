package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Npcs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Night run 26-12: OSRS Wiki "Impling", Spawn mechanics - no impling stood anywhere in the world before. */
class ImplingSpawnsTests {
    @Test
    fun `a cycle is four high, N mid, 2N low and one low at each of the eleven fixed points`() {
        val random = Random(26)
        val sizes = HashSet<Int>()
        repeat(500) {
            val plan = ImplingSpawns.plan(random::nextInt)
            val rolled = plan.size - ImplingSpawns.LOW_POINTS.size
            assertEquals("4 + 3N", 0, (rolled - 4) % 3)
            sizes += (rolled - 4) / 3
            assertEquals(ImplingSpawns.LOW_POINTS, plan.takeLast(11).map { it.second })
            assertTrue(plan.takeLast(11).all { (npc, _) -> ImplingSpawns.LOW.rows.any { it.first == npc } })
            assertTrue(plan.dropLast(11).all { it.second in ImplingSpawns.POINTS })
        }
        assertEquals((5..10).toSet(), sizes)
    }

    @Test
    fun `the tables hold the wiki chances and every impling can be caught`() {
        fun chances(table: ImplingSpawns.Table) = (0 until table.total).groupingBy(table::pick).eachCount()
        assertEquals(100, ImplingSpawns.LOW.total)
        assertEquals(100, ImplingSpawns.MID.total)
        assertEquals("101 without the lucky impling", 100, ImplingSpawns.HIGH.total)
        assertEquals(20, chances(ImplingSpawns.LOW)[Npcs.BABY_IMPLING])
        assertEquals(37, chances(ImplingSpawns.MID)[Npcs.ECLECTIC_IMPLING])
        assertEquals(1, chances(ImplingSpawns.MID)[Npcs.NINJA_IMPLING])
        assertEquals(10, chances(ImplingSpawns.HIGH)[Npcs.DRAGON_IMPLING])
        for (table in listOf(ImplingSpawns.LOW, ImplingSpawns.MID, ImplingSpawns.HIGH)) {
            table.rows.forEach { (npc, _) -> assertNotNull("npc $npc", ImplingData.byNpc(npc)) }
        }
    }

    @Test
    fun `the points are the wiki pins this world has`() {
        assertEquals(40, ImplingSpawns.POINTS.size)
        assertEquals(40, ImplingSpawns.POINTS.toSet().size)
        assertTrue(Tile(2481, 4442) in ImplingSpawns.LOW_POINTS)
    }
}
