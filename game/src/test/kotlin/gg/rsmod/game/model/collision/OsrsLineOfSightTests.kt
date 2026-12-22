package gg.rsmod.game.model.collision

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** PATHING-REST 06: [CollisionManager.raycast] against rsmod2 LineValidator.rayCast (the OSRS line of sight and walk). */
class OsrsLineOfSightTests {
    private val world = mockk<World>(relaxed = true).also { every { it.collision } returns CollisionManager(ChunkSet(it), createChunksIfNeeded = true) }

    private fun put(impenetrable: Boolean, vararg sides: Pair<Tile, Array<Direction>>) {
        val update = CollisionUpdate.Builder()
        update.setType(CollisionUpdate.Type.ADD)
        for ((tile, dirs) in sides) update.putTile(tile, impenetrable, *dirs)
        world.collision.applyUpdate(update.build())
    }

    private fun solid(tile: Tile, impenetrable: Boolean = true) = put(impenetrable, tile to Direction.NESW)

    private fun wall(tile: Tile, side: Direction, impenetrable: Boolean = true) =
        put(impenetrable, tile to arrayOf(side), tile.step(side) to arrayOf(side.getOpposite()))

    /** The donor's flags for one map: per tile the walls and scenery, once for walking and once for sight. */
    private class DonorMap {
        val walk = HashMap<Pair<Int, Int>, Int>()
        val sight = HashMap<Pair<Int, Int>, Int>()

        fun add(x: Int, z: Int, flag: Int, projectile: Boolean) {
            walk.merge(x to z, flag, Int::or)
            if (projectile) sight.merge(x to z, flag, Int::or)
        }

        /** LineValidator.rayCast, line for line. */
        fun rayCast(srcX: Int, srcZ: Int, destX: Int, destZ: Int, srcSize: Int, destSize: Int, los: Boolean): Boolean {
            val map = if (los) sight else walk
            fun flagged(x: Int, z: Int, flags: Int) = ((map[x to z] ?: 0) and flags) != 0
            fun coordinate(a: Int, b: Int, size: Int) = when { a >= b -> a; a + size - 1 <= b -> a + size - 1; else -> b }
            val startX = coordinate(srcX, destX, srcSize)
            val startZ = coordinate(srcZ, destZ, srcSize)
            val endX = coordinate(destX, srcX, destSize)
            val endZ = coordinate(destZ, srcZ, destSize)
            if (startX == endX && startZ == endZ) return true
            if (los && srcSize == 1 && flagged(startX, startZ, LOC)) return false
            val deltaX = endX - startX
            val deltaZ = endZ - startZ
            val travelEast = deltaX >= 0
            val travelNorth = deltaZ >= 0
            var xFlags = LOC or if (travelEast) W else E
            var zFlags = LOC or if (travelNorth) S else N
            if (abs(deltaX) > abs(deltaZ)) {
                val offsetX = if (travelEast) 1 else -1
                val offsetZ = if (travelNorth) 0 else -1
                var scaledZ = (startZ shl 16) + 32768 + offsetZ
                val tangent = (deltaZ shl 16) / abs(deltaX)
                var currX = startX
                while (currX != endX) {
                    currX += offsetX
                    val currZ = scaledZ ushr 16
                    if (los && currX == endX && currZ == endZ) xFlags = xFlags and LOC.inv()
                    if (flagged(currX, currZ, xFlags)) return false
                    scaledZ += tangent
                    val nextZ = scaledZ ushr 16
                    if (los && currX == endX && nextZ == endZ) zFlags = zFlags and LOC.inv()
                    if (nextZ != currZ && flagged(currX, nextZ, zFlags)) return false
                }
            } else {
                val offsetX = if (travelEast) 0 else -1
                val offsetZ = if (travelNorth) 1 else -1
                var scaledX = (startX shl 16) + 32768 + offsetX
                val tangent = (deltaX shl 16) / abs(deltaZ)
                var currZ = startZ
                while (currZ != endZ) {
                    currZ += offsetZ
                    val currX = scaledX ushr 16
                    if (los && currX == endX && currZ == endZ) zFlags = zFlags and LOC.inv()
                    if (flagged(currX, currZ, zFlags)) return false
                    scaledX += tangent
                    val nextX = scaledX ushr 16
                    if (los && nextX == endX && currZ == endZ) xFlags = xFlags and LOC.inv()
                    if (nextX != currX && flagged(nextX, currZ, xFlags)) return false
                }
            }
            return true
        }
    }

    @Test
    fun `random maps give the same sight and walk lines as the donor`() {
        val random = Random(2212)
        var open = 0
        var closed = 0
        for (map in 0 until 40) {
            val baseX = 1600 + map * 64
            val baseZ = 3200
            val donor = DonorMap()
            val taken = HashSet<Pair<Int, Int>>()
            // Walls and scenery on separate tiles: our matrix cannot tell a wall on a solid tile from the solid tile itself.
            repeat(45) {
                val x = baseX + random.nextInt(1, 23)
                val z = baseZ + random.nextInt(1, 23)
                val projectile = random.nextInt(4) != 0
                if (random.nextInt(3) == 0) {
                    if (!taken.add(x to z)) return@repeat
                    solid(Tile(x, z), projectile)
                    donor.add(x, z, LOC, projectile)
                } else {
                    val north = random.nextBoolean()
                    val other = if (north) x to z + 1 else x + 1 to z
                    if ((x to z) in taken || other in taken) return@repeat
                    taken += x to z
                    taken += other
                    wall(Tile(x, z), if (north) Direction.NORTH else Direction.EAST, projectile)
                    donor.add(x, z, if (north) N else E, projectile)
                    donor.add(other.first, other.second, if (north) S else W, projectile)
                }
            }
            repeat(2000) {
                val a = Tile(baseX + random.nextInt(20), baseZ + random.nextInt(20))
                val b = Tile(baseX + random.nextInt(20), baseZ + random.nextInt(20))
                val aSize = random.nextInt(1, 5)
                val bSize = random.nextInt(1, 5)
                for (los in listOf(true, false)) {
                    val expected = donor.rayCast(a.x, a.z, b.x, b.z, aSize, bSize, los)
                    assertEquals(expected, world.collision.raycast(a, aSize, aSize, b, bSize, bSize, los), "map $map $a/$aSize -> $b/$bSize sight=$los")
                    if (expected) open++ else closed++
                }
            }
        }
        assertTrue(open > 10_000 && closed > 10_000, "both outcomes are covered: $open open, $closed closed")
    }

    @Test
    fun `a target standing in solid scenery can be shot, a target behind a wall cannot`() {
        solid(Tile(3305, 3300))
        assertTrue(world.collision.raycast(Tile(3300, 3300), Tile(3305, 3300), projectile = true))
        assertFalse(world.collision.raycast(Tile(3300, 3300), Tile(3306, 3300), projectile = true), "behind it is out of sight")
        wall(Tile(3304, 3310), Direction.EAST)
        assertFalse(world.collision.raycast(Tile(3300, 3310), Tile(3305, 3310), projectile = true))
    }

    @Test
    fun `a large npc sees from its nearest tile, not from its south-west tile`() {
        // A pillar beside the south-west tile of a 3x3 npc; the player stands east of its north-east corner.
        wall(Tile(3400, 3300), Direction.EAST)
        val npc = Tile(3400, 3300)
        val player = Tile(3406, 3300)
        assertFalse(world.collision.raycast(npc, player, projectile = true))
        assertTrue(world.collision.raycast(npc, 3, 3, player, 1, 1, projectile = true))
    }

    private companion object {
        const val N = 1
        const val E = 2
        const val S = 4
        const val W = 8
        const val LOC = 16
    }
}
