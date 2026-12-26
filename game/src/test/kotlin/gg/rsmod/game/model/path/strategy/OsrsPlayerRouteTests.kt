package gg.rsmod.game.model.path.strategy

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import java.util.ArrayDeque
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * PATHING-DONORS deel 2 (owner 29-11): a player's route as the OSRS client route finder (Darkan engine/pathfinder/RouteFinder.kt):
 * fixed neighbour order, alternative only within 10 tiles of the target (lowest dx2+dz2), at most 25 waypoints.
 */
class OsrsPlayerRouteTests {
    private val world = mockk<World>(relaxed = true).also { every { it.collision } returns CollisionManager(ChunkSet(it), createChunksIfNeeded = true) }

    private fun player() =
        BFSPathFindingStrategy(
            world.collision,
            maxDistance = BFSPathFindingStrategy.PLAYER_MAX_DISTANCE,
            maxNodes = BFSPathFindingStrategy.PLAYER_MAX_NODES,
            osrsPlayerRules = true,
        )

    private fun walk(from: Tile, to: Tile) =
        PathRequest.Builder().setPoints(from, to).setSourceSize(1, 1).setTargetSize(0, 0)
            .clipPathNodes(node = true, link = true).build()

    private fun block(tile: Tile, vararg directions: Direction) {
        val update = CollisionUpdate.Builder()
        update.setType(CollisionUpdate.Type.ADD)
        update.putTile(tile, false, *directions)
        world.collision.applyUpdate(update.build())
    }

    /** Walls all round [tile] (on the tile and on each neighbour's facing side). */
    private fun enclose(tile: Tile) {
        block(tile, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
        block(tile.step(Direction.NORTH), Direction.SOUTH)
        block(tile.step(Direction.SOUTH), Direction.NORTH)
        block(tile.step(Direction.EAST), Direction.WEST)
        block(tile.step(Direction.WEST), Direction.EAST)
    }

    @Test
    fun `an open walk is straight and reaches the tile`() {
        val route = player().calculateRoute(walk(Tile(3200, 3200), Tile(3210, 3200)))
        assertTrue(route.success)
        assertEquals(Tile(3210, 3200), route.tail)
        assertEquals(10, route.path.size)
    }

    @Test
    fun `a walled-in tile gives the nearest tile beside it`() {
        val target = Tile(3300, 3300)
        enclose(target)
        val route = player().calculateRoute(walk(Tile(3295, 3300), target))
        assertFalse(route.success)
        assertEquals(Tile(3299, 3300), route.tail, "west neighbour: dx2+dz2 = 1 and the shortest route")
    }

    @Test
    fun `nothing within 10 tiles of an unreachable target means no route at all`() {
        // The player stands in a closed 1-tile cell; the target is 15 tiles east. OSRS does not move (the old search walked
        // to whatever visited tile was closest).
        val start = Tile(3400, 3400)
        enclose(start)
        val route = player().calculateRoute(walk(start, Tile(3415, 3400)))
        assertFalse(route.success)
        assertTrue(route.path.isEmpty(), "no steps: ${route.path}")
        assertEquals(start, route.tail)
    }

    @Test
    fun `a player who was put on solid scenery walks off it, a wall still stops him`() {
        // Night run 26-12: the last stepping stone of the Werewolf course (3540,9881) is solid; every click after it was refused.
        val stone = Tile(3540, 9881)
        block(stone, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
        val target = Tile(3540, 9885)
        val route = player().calculateRoute(walk(stone, target))
        assertTrue(route.success)
        assertEquals(4, route.path.size)
        // The way back onto the stone stays shut, and a wall north of it is walked around.
        assertFalse(player().calculateRoute(walk(target, stone)).success)
        block(stone.step(Direction.NORTH), Direction.SOUTH)
        val around = player().calculateRoute(walk(stone, target))
        assertTrue(around.success)
        assertFalse(around.path.first() == stone.step(Direction.NORTH))
    }

    @Test
    fun `a route stops at its 25th waypoint`() {
        val start = Tile(3500, 3500)
        // A zigzag of 30 straight runs: E, N, E, N ...
        val path = ArrayDeque<Tile>()
        var t = start
        repeat(30) { i ->
            t = t.step(if (i % 2 == 0) Direction.EAST else Direction.NORTH)
            path.add(t)
        }
        val limited = BFSPathFindingStrategy.limitTurns(start, path)
        assertEquals(25, limited.size)
        assertEquals(path.toList().take(25), limited.toList())
        // A straight run counts once, however long.
        val straight = ArrayDeque((1..40).map { start.transform(it, 0) })
        assertEquals(40, BFSPathFindingStrategy.limitTurns(start, straight).size)
    }
}
