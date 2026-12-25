package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The parts of the finale that are numbers: the fog, the teams and when the second phase starts. */
class DeadmanFinaleTests {
    @Test
    fun `the fog leaves the island alone first, then goes to the north and into the last square`() {
        val start = DeadmanFinale.FOG_START
        val north = start + DeadmanFinale.CLOSING_TICKS
        assertEquals(FinaleArea.ISLAND, DeadmanFinale.zoneAt(0))
        assertEquals(FinaleArea.ISLAND, DeadmanFinale.zoneAt(start))
        assertEquals(FinaleArea.NORTH, DeadmanFinale.zoneAt(north))
        assertEquals(FinaleArea.LAST_SQUARE, DeadmanFinale.zoneAt(north + DeadmanFinale.LAST_TICKS))
        assertEquals(FinaleArea.LAST_SQUARE, DeadmanFinale.zoneAt(100_000))
        val zones = (start..north + DeadmanFinale.LAST_TICKS).map { DeadmanFinale.zoneAt(it) }
        zones.zipWithNext().forEach { (a, b) -> assertTrue(b.minX >= a.minX && b.minZ >= a.minZ && b.maxX <= a.maxX && b.maxZ <= a.maxZ, "$a -> $b") }
    }

    @Test
    fun `both teams can walk ahead of the fog`() {
        // The southern edge never moves faster than a walking player (one tile a tick).
        val zones = (0..DeadmanFinale.FOG_START + DeadmanFinale.CLOSING_TICKS).map { DeadmanFinale.zoneAt(it).minZ }
        assertTrue(zones.zipWithNext().all { (a, b) -> b - a <= 1 })
        FinaleTeam.values().forEach { team -> assertEquals(0, FinaleArea.ISLAND.depth(team.spawn.centre())) }
    }

    @Test
    fun `fog hits one to three at the edge and up to ten deep inside`() {
        assertEquals(0, FinaleFog.maxDamage(0, 100))
        assertEquals(1, FinaleFog.maxDamage(1, 1))
        assertEquals(3, FinaleFog.maxDamage(15, 6))
        assertEquals(3, FinaleFog.maxDamage(15, 500))
        assertEquals(10, FinaleFog.maxDamage(16, 1))
        assertEquals(0, DeadmanFinale.arenaFog(DeadmanFinale.COLOSSEUM_FOG - 1))
        assertEquals(1, DeadmanFinale.arenaFog(DeadmanFinale.COLOSSEUM_FOG))
        assertEquals(10, DeadmanFinale.arenaFog(100_000))
    }

    @Test
    fun `fog cells lie outside the safe zone and stay few`() {
        assertTrue(FinaleFog.cells(FinaleArea.ISLAND).isEmpty())
        for (ticks in listOf(150, 400, 700, 900)) {
            val zone = DeadmanFinale.zoneAt(ticks)
            val cells = FinaleFog.cells(zone)
            assertTrue(cells.isNotEmpty() && cells.size < 450, "$ticks: ${cells.size}")
            assertTrue(cells.all { cell -> (0..2).all { dx -> (0..2).all { dz -> zone.depth(cell.x + dx, cell.z + dz) > 0 } } })
            val edge = FinaleFog.edge(zone)
            assertTrue(edge.isNotEmpty() && edge.size < 320, "$ticks: ${edge.size}")
            assertTrue(edge.all { zone.depth(it) == 1 && it !in cells })
        }
    }

    @Test
    fun `the teams are equal and the second phase starts at a third, at most a hundred`() {
        assertEquals(listOf(4, 3), DeadmanFinale.divide((1..7).toList()).groupingBy { it.second }.eachCount().values.toList())
        assertEquals(2, DeadmanFinale.secondPhaseAt(2))
        assertEquals(2, DeadmanFinale.secondPhaseAt(8))
        assertEquals(10, DeadmanFinale.secondPhaseAt(30))
        assertEquals(100, DeadmanFinale.secondPhaseAt(2000))
    }

    @Test
    fun `the gladiators close the ring on all four sides`() {
        val ring = FinaleArea.gladiators()
        assertEquals(48, ring.map { it.first }.toSet().size)
        assertTrue(ring.all { FinaleArea.RING.depth(it.first) == 1 && FinaleArea.inColosseum(it.first) })
    }

    @Test
    fun `the crater is no part of the surface multicombat map`() {
        assertFalse(MultiCombatZones.covers(FinaleArea.SOUTH_WEST.minX, FinaleArea.SOUTH_WEST.minZ))
        assertTrue(FinaleArea.inCrater(FinaleArea.LAST_SQUARE.centre()))
        assertFalse(FinaleArea.contains(Tile(3137, 3628)))
        assertTrue(MultiCombatZones.covers(3200, 6100))
    }
}
