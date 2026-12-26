package gg.rsmod.plugins.content.mechanics.ladders

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.StaticObject
import gg.rsmod.game.model.region.Chunk
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [GenericLadders] against real ladder definitions (1747 "Climb-up", 1746 "Climb-down" - the same
 * pair the hand-written handlers use) on a mocked map, so the evidence rule can be pinned without
 * loading regions: a destination exists only where a counterpart ladder exists.
 */
class GenericLaddersTests {
    private val up = 1747
    private val down = 1746

    @Test
    fun `the real ladder pair advertises the expected directions`() {
        assertTrue(GenericLadders.isLadder(definitions.get(ObjectDef::class.java, up)))
        assertEquals(GenericLadders.Direction.UP, definitions.get(ObjectDef::class.java, up).options.firstNotNullOf { GenericLadders.optionDirection(it) })
        assertEquals(GenericLadders.Direction.DOWN, definitions.get(ObjectDef::class.java, down).options.firstNotNullOf { GenericLadders.optionDirection(it) })
    }

    @Test
    fun `a real vine id is recognised the same way a ladder is`() {
        // obj 27126 "Vine", confirmed with ObjectPlacementProbeTool (2026-09-18) to sit at the same
        // tile as its Climb-down counterpart (27130/27129) one floor up, the same shape as a ladder.
        val vine = definitions.get(ObjectDef::class.java, 27126)
        assertTrue(GenericLadders.isLadder(vine))
        assertEquals(GenericLadders.Direction.UP, vine.options.firstNotNullOf { GenericLadders.optionDirection(it) })
    }

    @Test
    fun `climbing up lands on the same tile one floor higher when a climb-down ladder is there`() {
        val ladder = obj(up, Tile(3200, 3200, 0))
        val counterpart = obj(down, Tile(3200, 3200, 1))
        val world = worldWith(ladder, counterpart)

        val destination = GenericLadders.destination(world, ladder, from = Tile(3201, 3200, 0), direction = GenericLadders.Direction.UP)

        assertEquals(Tile(3201, 3200, 1), destination)
    }

    @Test
    fun `climbing down a surface ladder lands beside its mirrored dungeon ladder`() {
        val ladder = obj(down, Tile(2594, 3086, 0))
        val counterpart = obj(up, Tile(2594, 9486, 0)) // Wizards' Tower basement: z + 6400
        val world = worldWith(ladder, counterpart)

        val destination = GenericLadders.destination(world, ladder, from = Tile(2594, 3087, 0), direction = GenericLadders.Direction.DOWN)

        assertEquals(Tile(2594, 9487, 0), destination)
    }

    @Test
    fun `climbing up from a dungeon ladder mirrors back to the surface`() {
        val ladder = obj(up, Tile(2594, 9486, 0))
        val counterpart = obj(down, Tile(2594, 3086, 0))
        val world = worldWith(ladder, counterpart)

        val destination = GenericLadders.destination(world, ladder, from = Tile(2595, 9486, 0), direction = GenericLadders.Direction.UP)

        assertEquals(Tile(2595, 3086, 0), destination)
    }

    @Test
    fun `a ladder with no counterpart anywhere yields no destination`() {
        val ladder = obj(down, Tile(3000, 3000, 0))
        val world = worldWith(ladder)

        assertNull(GenericLadders.destination(world, ladder, from = Tile(3001, 3000, 0), direction = GenericLadders.Direction.DOWN))
    }

    @Test
    fun `a clipped landing tile falls back to a walkable tile beside the counterpart`() {
        val ladder = obj(up, Tile(3200, 3200, 0))
        val counterpart = obj(down, Tile(3200, 3200, 1))
        val world = worldWith(ladder, counterpart, clipped = setOf(Tile(3201, 3200, 1), Tile(3200, 3199, 1)))

        val destination = GenericLadders.destination(world, ladder, from = Tile(3201, 3200, 0), direction = GenericLadders.Direction.UP)

        // 998ebc9a6: never the clipped tile, never the counterpart itself. Night run 26-12: a tile straight beside the counterpart, so
        // the ladder back can be used from it; of the two free sides (north, west) the one nearest to the mirrored start.
        assertEquals(Tile(3200, 3201, 1), destination)
    }

    // OSRS-GEBIED-WERKING-2412: the flights of the Tower of Magic (Arceuus) only say "Climb", three tiles apart.
    private val towerFoot = 69127
    private val towerTop = 69126

    @Test
    fun `a flight that only says Climb goes to its other end`() {
        assertTrue(GenericLadders.climbsOnly(definitions.get(ObjectDef::class.java, towerFoot)))
        val foot = obj(towerFoot, Tile(1614, 3794, 0))
        val top = obj(towerTop, Tile(1611, 3794, 1))
        val world = worldWith(foot, top)

        assertEquals(1, GenericLadders.destination(world, foot, Tile(1613, 3794, 0), GenericLadders.Direction.UP)?.height)
        assertNull(GenericLadders.destination(world, foot, Tile(1613, 3794, 0), GenericLadders.Direction.DOWN))
        assertEquals(0, GenericLadders.destination(world, top, Tile(1612, 3794, 1), GenericLadders.Direction.DOWN)?.height)
    }

    @Test
    fun `the top of one flight does not take the next flight up`() {
        val foot = obj(towerFoot, Tile(1614, 3794, 0))
        val top = obj(towerTop, Tile(1611, 3794, 1))
        val nextFoot = obj(towerFoot, Tile(1613, 3794, 1))
        val nextTop = obj(towerTop, Tile(1614, 3794, 2))
        val world = worldWith(foot, top, nextFoot, nextTop)

        assertNull(GenericLadders.destination(world, top, Tile(1611, 3793, 1), GenericLadders.Direction.UP))
        assertEquals(2, GenericLadders.destination(world, nextFoot, Tile(1613, 3793, 1), GenericLadders.Direction.UP)?.height)
    }

    @Test
    fun `the ladder of a walled tower lands inside the tower, not on the air outside the wall`() {
        // Night run 26-12: watchtower of Shayzien, 2x2 inside: walls 70703 (shape 2), ladder up 70718 and down 70717 at 1474,3673.
        val ladder = StaticObject(70718, 10, 3, Tile(1474, 3673, 0))
        val back = StaticObject(70717, 10, 3, Tile(1474, 3673, 1))
        val next = StaticObject(70718, 10, 0, Tile(1473, 3672, 1))
        val walls = listOf(StaticObject(70703, 2, 3, Tile(1473, 3672, 1)), StaticObject(70703, 2, 0, Tile(1473, 3673, 1)),
            StaticObject(70703, 2, 2, Tile(1474, 3672, 1)), StaticObject(70703, 2, 1, Tile(1474, 3673, 1)))
        val real = CollisionManager(ChunkSet(mockk<World>(relaxed = true)))
        (walls + back + next).forEach { o ->
            real.applyUpdate(CollisionUpdate.Builder().apply { setType(CollisionUpdate.Type.ADD); putObject(definitions, o) }.build())
        }
        val world = worldWith(ladder, back, next)
        every { world.collision } returns real
        val inside = setOf(Tile(1473, 3673, 1), Tile(1474, 3672, 1))
        for (from in inside) {
            val landing = GenericLadders.destination(world, ladder, Tile(from.x, from.z, 0), GenericLadders.Direction.UP)
            assertTrue(landing in inside, "from $from landed on $landing")
            assertTrue(GenericLadders.usableFrom(world, checkNotNull(landing), back), "the ladder back can be used from $landing")
        }
    }

    private fun obj(
        id: Int,
        tile: Tile,
    ): GameObject = StaticObject(id, 10, 0, tile)

    private fun worldWith(
        vararg objects: GameObject,
        clipped: Set<Tile> = emptySet(),
    ): World {
        val world = mockk<World>(relaxed = true)
        val chunks = mockk<ChunkSet>()
        val chunk = mockk<Chunk>()
        val collision = mockk<CollisionManager>()
        every { world.definitions } returns definitions
        every { world.chunks } returns chunks
        every { world.collision } returns collision
        every { chunks.get(any<Tile>(), any()) } returns chunk
        every { chunk.getEntities<GameObject>(any<Tile>(), *anyVararg<EntityType>()) } answers {
            val tile = firstArg<Tile>()
            objects.filter { it.tile == tile }
        }
        every { collision.isClipped(any()) } answers { firstArg<Tile>() in clipped }
        // Landings are judged by isUsableLanding (998ebc9a6): open ground unless the tile itself is clipped.
        every { collision.isBlocked(any(), any(), any()) } answers { firstArg<Tile>() in clipped }
        every { collision.canTraverse(any(), any(), any(), any()) } answers { firstArg<Tile>() !in clipped }
        every { collision.canStep(any(), any()) } answers { firstArg<Tile>() !in clipped && firstArg<Tile>().step(secondArg()) !in clipped }
        return world
    }

    companion object {
        private val definitions = DefinitionSet()

        private lateinit var store: CacheLibrary

        @BeforeClass
        @JvmStatic
        fun loadCache() {
            store = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            definitions.loadAll(store)
            assertNotEquals(0, definitions.getCount(ObjectDef::class.java))
        }
    }
}
