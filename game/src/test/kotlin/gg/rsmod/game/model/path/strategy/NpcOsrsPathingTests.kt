package gg.rsmod.game.model.path.strategy

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * PATHING-DONORS deel 3 (owner 29-11): every npc now moves with [NaivePathFindingStrategy] (OSRS: diagonal first, then straight,
 * no detour - Darkan DumbRouteFinder). Ranged/magic npcs stop at their range, melee npcs need a wall-free edge.
 */
class NpcOsrsPathingTests {
    private val world = mockk<World>(relaxed = true).also { every { it.collision } returns CollisionManager(ChunkSet(it), createChunksIfNeeded = true) }

    private fun npc(): Npc =
        mockk<Npc>(relaxed = true).also {
            every { it.getSize() } returns 1
            every { it.world } returns world
            every { it.walkMask } returns 0
        }

    private fun attack(from: Tile, to: Tile, range: Int) =
        NaivePathFindingStrategy(world.collision, npc()).calculateRoute(
            PathRequest.Builder()
                .setPoints(from, to)
                .setSourceSize(1, 1)
                .setTargetSize(1, 1)
                .setTouchRadius(range)
                .setProjectilePath(range > 2)
                .clipPathNodes(node = true, link = true)
                .apply { if (range == 1) clipDiagonalTiles() }
                .clipOverlapTiles()
                .build(),
        )

    private fun block(tile: Tile, vararg directions: Direction) {
        val update = CollisionUpdate.Builder()
        update.setType(CollisionUpdate.Type.ADD)
        update.putTile(tile, false, *directions)
        world.collision.applyUpdate(update.build())
    }

    @Test
    fun `a melee npc comes in diagonally first, not in an L`() {
        val route = attack(Tile(3200, 3200), Tile(3205, 3203), 1)
        assertTrue(route.success)
        assertEquals(Tile(3201, 3201), route.path.first(), "first step is the diagonal")
        assertEquals(Tile(3204, 3203), route.tail, "ends west of the target, beside it")
    }

    @Test
    fun `a ranged npc stops at its range instead of walking up to melee`() {
        val route = attack(Tile(3300, 3300), Tile(3315, 3300), 7)
        assertTrue(route.success)
        assertEquals(Tile(3308, 3300), route.tail, "7 tiles from the target")
    }

    @Test
    fun `a melee npc behind a fence has not arrived (safespot, N417 can drop the target)`() {
        val npcTile = Tile(3400, 3400)
        val target = Tile(3401, 3400)
        block(npcTile, Direction.EAST)
        block(target, Direction.WEST)
        val route = attack(npcTile, target, 1)
        assertFalse(route.success)
        assertTrue(route.path.isEmpty(), "no detour round the fence: ${route.path}")
    }

    @Test
    fun `a big npc with its target under it and a wall on one side steps out the free way (Graardor 29-11)`() {
        // 4x4 at 3500,3500 (x 3500-3503), player under its west half at 3501,3500; wall west of x 3499 for the whole body height.
        for (z in 3500..3503) block(Tile(3499, z), Direction.EAST)
        for (z in 3500..3503) block(Tile(3500, z), Direction.WEST)
        val route =
            NaivePathFindingStrategy(world.collision, npc()).calculateRoute(
                PathRequest.Builder()
                    .setPoints(Tile(3500, 3500), Tile(3501, 3500))
                    .setSourceSize(4, 4)
                    .setTargetSize(1, 1)
                    .setTouchRadius(1)
                    .clipPathNodes(node = true, link = true)
                    .clipDiagonalTiles()
                    .clipOverlapTiles()
                    .build(),
            )
        assertTrue(route.success, "stepped out: ${route.path}")
        assertEquals(Tile(3500, 3501), route.tail, "one step north clears the player (south-west corner 3500,3501)")
    }

    @Test
    fun `a scripted walk without collision leaves a blocked tile, the same walk with collision does not`() {
        // COX-VESPULA-SOLDIERS 03-12: a soldier hatched on its grub's solid tile never reached its own spot.
        val start = Tile(3600, 3600)
        val all = arrayOf(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)
        for (x in 3599..3603) for (z in 3599..3603) block(Tile(x, z), *all)
        fun walk(clip: Boolean) =
            NaivePathFindingStrategy(world.collision, npc()).calculateRoute(
                PathRequest.Builder().setPoints(start, Tile(3603, 3605)).setSourceSize(3, 3).setTargetSize(0, 0)
                    .clipPathNodes(node = clip, link = clip).build(),
            )
        assertFalse(walk(clip = true).success)
        val free = walk(clip = false)
        assertTrue(free.success)
        assertEquals(Tile(3603, 3605), free.tail)
        assertEquals(5, free.path.size, "diagonal first, then straight: ${free.path}")
    }
}
