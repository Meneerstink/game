package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals

class PohDoorTests {
    private val door = Tile(100, 100, 0)
    private val across = listOf(Tile(99, 100, 0), Tile(100, 101, 0), Tile(101, 100, 0), Tile(100, 99, 0))

    @Test
    fun `one click goes through a dungeon door from every tile in front of it`() {
        across.forEachIndexed { rot, other ->
            val dx = other.x - door.x
            val dz = other.z - door.z
            // On the door tile, beside it and a step further back.
            val near = listOf(door, door.transform(dz, dx), door.transform(-dz, -dx), door.transform(-dx, -dz))
            near.forEach { assertEquals(other, PohLevels.throughDoor(it, door, rot), "rotation $rot from $it") }
            val far = listOf(other, other.transform(dz, dx), other.transform(dx, dz))
            far.forEach { assertEquals(door, PohLevels.throughDoor(it, door, rot), "rotation $rot back from $it") }
        }
    }
}
