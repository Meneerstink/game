package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.testutil.RealMapWorld
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** LANCERING-TESTPLAN 12: clicked from the tile behind the barrier's own tile, the player walked away from it (traversal run 18-11, 11 FAILs). */
class EnergyBarrierTests {
    private val rows = listOf(1604 to 5265, 1605 to 5265, 1606 to 5265, 1610 to 5289, 1611 to 5289)
    private val columns = listOf(1625 to 5301, 1625 to 5302, 1634 to 5253, 1634 to 5254, 1649 to 5302, 1649 to 5303)

    @Test
    fun `a row is crossed from every tile that reaches it`() {
        for ((x, z) in rows) {
            val own = Tile(x, z)
            val south = Tile(x, z - 1)
            for (from in listOf(Tile(x, z + 1), own)) assertEquals(own to south, energyBarrierCrossing(from, own, rot = 3))
            for (from in listOf(Tile(x, z - 2), south)) assertEquals(south to own, energyBarrierCrossing(from, own, rot = 3))
        }
    }

    @Test
    fun `a column is crossed from every tile that reaches it`() {
        for ((x, z) in columns) {
            val own = Tile(x, z)
            val east = Tile(x + 1, z)
            for (from in listOf(Tile(x - 1, z), own)) assertEquals(own to east, energyBarrierCrossing(from, own, rot = 2))
            for (from in listOf(Tile(x + 2, z), east)) assertEquals(east to own, energyBarrierCrossing(from, own, rot = 2))
        }
    }

    @Test
    fun `the real barriers stand where the crossing expects them`() {
        val world = RealMapWorld.world
        for ((spots, rot) in listOf(rows to 3, columns to 2)) {
            for ((x, z) in spots) {
                val barrier = world.getObject(Tile(x, z), ObjectType.LENGTHWISE_WALL)
                assertEquals("barrier at $x,$z", 47236, barrier?.id)
                assertEquals("rotation at $x,$z", rot, barrier?.rot)
                assertTrue(energyBarrierCrossing(Tile(x, z), Tile(x, z), rot).let { (near, far) -> near.getDistance(far) == 1 })
            }
        }
    }
}
