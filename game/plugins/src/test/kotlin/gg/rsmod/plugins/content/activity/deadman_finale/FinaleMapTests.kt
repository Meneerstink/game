package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.testutil.RealMapWorld
import org.junit.Assume.assumeTrue
import org.junit.Before
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The two maps as they are in the cache (OsrsRegionImportTool finale-crater and finale-colosseum). */
class FinaleMapTests {
    private val world get() = RealMapWorld.world

    /** A cache from before the import has no such map squares. */
    @Before
    fun mapPresent() = assumeTrue(world.filestore.data(5, "m53_98") != null)

    @Test
    fun `both teams reach the last square, and nobody leaves the island`() {
        val island = Landing.pocket(world.collision, FinaleArea.LAST_SQUARE.centre(), limit = 60_000)
        assertTrue(island.size > 9000, "${island.size}")
        assertTrue(island.all { FinaleArea.ISLAND.depth(it) == 0 && FinaleArea.inCrater(it) })
        FinaleTeam.values().forEach { team ->
            val free = FinaleArea.tiles(team.spawn).filter { !world.collision.isClipped(it) }
            assertTrue(free.size > 150 && free.all { it in island }, "${team.label}: ${free.size}")
        }
        assertTrue(FinaleArea.tiles(FinaleArea.LAST_SQUARE).count { it in island } > 200)
    }

    @Test
    fun `the arena of the colosseum is shut and the ring inside it is open ground`() {
        val arena = Landing.pocket(world.collision, FinaleArea.RING.centre(), limit = 5000)
        assertEquals(870, arena.size)
        // The four pillars stand on the corners of the ring; DeadmanFinale puts nobody on a blocked tile.
        val ring = FinaleArea.RING
        val corners = listOf(ring.minX, ring.maxX).flatMap { x -> listOf(Tile(x, ring.minZ), Tile(x, ring.maxZ)) }
        assertEquals(corners.toSet(), FinaleArea.tiles(ring).filter { it !in arena }.toSet())
        assertTrue(corners.all { world.collision.isClipped(it) })
        assertEquals(emptyList(), FinaleArea.gladiators().map { it.first }.filter { it !in arena })
    }
}
