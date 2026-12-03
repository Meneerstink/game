package gg.rsmod.plugins.content.mechanics.pvp.breach

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Breach audit 2026-09-27, found by the in-engine test run (BreachSim): the npc route search for large and blocked monsters.
 * Open ground (no collision) around (3200, 3500); only the walker's size and the tiles other bodies cover matter here.
 */
class BreachPathingTests {
    private val collision = CollisionManager(ChunkSet(mockk<World>(relaxed = true)))

    private fun route(
        start: Tile,
        size: Int,
        target: Tile,
        bodies: Set<Tile>? = null,
    ) = BFSPathFindingStrategy(collision, bodies, null).calculateRoute(
        PathRequest.Builder().setPoints(start, target).setSourceSize(size, size).setTargetSize(1, 1)
            .setProjectilePath(false).setTouchRadius(1).clipPathNodes(node = true, link = true).clipDiagonalTiles().clipOverlapTiles().build(),
    )

    private fun borders(
        corner: Tile,
        size: Int,
        target: Tile,
    ): Boolean {
        val gx = maxOf(0, target.x - (corner.x + size - 1), corner.x - target.x)
        val gz = maxOf(0, target.z - (corner.z + size - 1), corner.z - target.z)
        return maxOf(gx, gz) == 1 && !(gx == 1 && gz == 1)
    }

    @Test
    fun `a 2x2 to 5x5 monster routes to a tile where its body touches the player, never onto him`() {
        val target = Tile(3210, 3502, 0)
        for (size in 2..5) {
            val r = route(Tile(3200, 3500, 0), size, target)
            assertTrue(r.success, "size $size found no route")
            assertTrue(borders(r.tail, size, target), "size $size ends at ${r.tail}, not next to the player")
        }
    }

    /**
     * Breach test 03-12 21:42 (Dwarven Mine): a player with a staff clicked Attack on a 5x5 breach monster 11 and 20 tiles away and
     * stood still without any message, while 2x2 and 3x3 monsters were reached. The player's route (OSRS rules, range 10, projectile).
     */
    @Test
    fun `a player routes towards a 1x1 to 5x5 monster beyond his attack range`() {
        val start = Tile(3200, 3500, 0)
        for (size in 1..5) {
            for (target in listOf(Tile(3197, 3511, 0), Tile(3224, 3504, 0))) {
                val r =
                    BFSPathFindingStrategy(
                        collision,
                        maxDistance = BFSPathFindingStrategy.PLAYER_MAX_DISTANCE,
                        maxNodes = BFSPathFindingStrategy.PLAYER_MAX_NODES,
                        osrsPlayerRules = true,
                    ).calculateRoute(
                        PathRequest.Builder().setPoints(start, target).setSourceSize(1, 1).setTargetSize(size, size)
                            .setProjectilePath(true).setTouchRadius(10).clipPathNodes(node = true, link = true).clipOverlapTiles().build(),
                    )
                assertTrue(r.success && r.path.isNotEmpty(), "size $size at $target: success=${r.success} steps=${r.path.size} tail=${r.tail}")
            }
        }
    }

    @Test
    fun `a route goes around a standing npc instead of through it`() {
        val target = Tile(3206, 3500, 0)
        val man = setOf(Tile(3203, 3500, 0), Tile(3203, 3501, 0))
        val r = route(Tile(3200, 3500, 0), 2, target, man)
        assertTrue(r.success)
        r.path.forEach { step ->
            for (x in 0..1) for (z in 0..1) assertTrue(step.transform(x, z) !in man, "step $step walks through the npc")
        }
    }
    @Test
    fun `cache wall flags reject large breach landings in every wall orientation`() {
        // CollisionMatrix.isClipped rejects ANY directional flag, so the existing usable check already rejects walls.
        val corner = Tile(3300, 3800, 0)
        for (size in 2..5) for (direction in listOf(Direction.EAST, Direction.NORTH, Direction.NORTH_EAST, Direction.NORTH_WEST)) {
            val world = mockk<World>(relaxed = true)
            val chunks = ChunkSet(world)
            val map = CollisionManager(chunks)
            every { world.chunks } returns chunks
            every { world.collision } returns map
            every { world.filestore.data(any<Int>(), any<String>()) } returns byteArrayOf(1)
            assertTrue(DeadmanBreach.fits(world, corner, size), "open ground fits size $size")
            // Only flag the far side of the internal edge: a correct link check considers both tiles.
            val from = if (direction == Direction.NORTH_WEST) corner.transform(1, 0) else corner
            val other = from.step(direction)
            map.applyUpdate(CollisionUpdate.Builder().apply {
                setType(CollisionUpdate.Type.ADD)
                putTile(other, false, direction.getOpposite())
            }.build())
            assertFalse(map.isClipped(corner), "a wall does not clip the tile itself")
            assertTrue(map.isClipped(other), "a directional wall flag is already clipped in this engine")
            assertFalse(DeadmanBreach.fits(world, corner, size), "size $size must not cross an internal $direction wall")
            assertTrue(DeadmanBreach.fits(world, corner, 1), "a wall outside a 1x1 body does not invalidate its tile")
        }
    }

}
