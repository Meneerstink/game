package gg.rsmod.plugins.content.mechanics.objteleports

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.plugins.content.quests.foundation.extra.HauntedMine
import gg.rsmod.plugins.testutil.RealMapWorld
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The sourced object-teleport table (converted from Void's teles data) against the real revision-667
 * object definitions: every entry that survives validation advertises its option in this cache, and
 * the Chaos Tunnels roster (all rifts, exits and the 109 portals) survives completely.
 */
class ObjectTeleportsTests {
    @Test
    fun `shared 32015 ladders return to their own surface entrances`() {
        val world = worldWithLandscapeKeys()
        val monastery = Tile(2621, 9661)
        val ardougne = Tile(2566, 9631)
        assertObject(world, monastery, 32015)
        assertObject(world, Tile(2621, 3261), 1754)
        assertObject(world, ardougne, 32015)
        assertObject(world, Tile(2566, 3231), 1754)

        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val entry = assertNotNull(ObjectTeleports.find(monastery, setOf(32015), "Climb-up"))
        val monasteryLanding = Tile(2622, 3261)
        assertEquals(monasteryLanding, ObjectTeleports.destination(entry, monastery))
        assertTrue(Direction.NESW.any { world.collision.canStep(monasteryLanding, it) })

        val cellarEntry = assertNotNull(ObjectTeleports.find(ardougne, setOf(32015), "Climb-up"))
        val ardougneLanding = Tile(2567, 3231)
        assertEquals(ardougneLanding, ObjectTeleports.destination(cellarEntry, Tile(2567, 9631)))
        assertTrue(Direction.NESW.any { world.collision.canStep(ardougneLanding, it) })
    }

    @Test
    fun `shared ladder exits at the Shadow Dungeon and Grand Tree match their map entrances`() {
        val source = Files.readString(Paths.get("src/main/kotlin/gg/rsmod/plugins/content/areas/draynor/wizards_tower_basement.plugin.kts"))
        val routes = listOf(
            Triple(Tile(2629, 5072), Tile(2547, 3422), 6560 to Tile(2547, 3421)),
            Triple(Tile(2463, 9897), Tile(2464, 3497), 2446 to Tile(2463, 3497)),
        )
        val world = worldWithLandscapeKeys()
        for ((origin, landing, entrance) in routes) {
            val (entranceId, entranceTile) = entrance
            assertObject(world, origin, 32015)
            assertObject(world, entranceTile, entranceId)
            assertTrue(source.contains("Tile(${origin.x}, ${origin.z}) -> player.handleLadder(x = ${landing.x}, z = ${landing.z})"))
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `sourced stairs and ladders have walkable landings in both directions`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(
            Triple(4624, "Climb-down", Tile(2899, 3566, 0)) to Tile(2206, 4934, 1),
            Triple(4627, "Climb-up", Tile(2205, 4935, 1)) to Tile(2898, 3565, 0),
            Triple(22164, "Climb-down", Tile(3819, 2843, 0)) to Tile(3830, 9254, 0),
            Triple(22372, "Climb", Tile(3831, 9254, 0)) to Tile(3819, 2844, 0),
            // SWEEP-LOCS-LADDERS/12: Skretzo shortest-path transports.tsv:1174 'Climb-up Goo covered vine 23703' 2150,5279,0 -> 2123,5252,0;
            // the 667 vine is 16112 on plane 0 (16113 is its stacked Climb-down copy on planes 1-3, unreachable).
            Triple(16112, "Climb-up", Tile(2150, 5278, 0)) to Tile(2123, 5252, 0),
        )
        for ((origin, landing) in routes) {
            val (id, option, tile) = origin
            assertObject(world, tile, id)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), option))
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
            assertTrue(!world.collision.isClipped(landing), "clipped landing: $landing")
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `Haunted Mine stairs return from both light and dark landings`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(
            MineStairs(Tile(2692, 4436), Tile(2691, 4438), Tile(2755, 4452), Tile(2758, 4454), Tile(2709, 4591), Tile(2712, 4593)),
            MineStairs(Tile(2746, 4436), Tile(2749, 4439), Tile(2812, 4452), Tile(2811, 4454), Tile(2731, 4561), Tile(2730, 4563)),
        )
        for (route in routes) {
            assertObject(world, route.top, 4971)
            assertEquals(route.lightLanding, HauntedMine.deepestStairLanding(route.top, hasGlowingFungus = true))
            assertEquals(route.darkLanding, HauntedMine.deepestStairLanding(route.top, hasGlowingFungus = false))
            for ((id, stairs) in listOf(4973 to route.lightStairs, 4972 to route.darkStairs)) {
                assertObject(world, stairs, id)
                val entry = assertNotNull(ObjectTeleports.find(stairs, setOf(id), "Walk-up"))
                assertEquals(route.topLanding, ObjectTeleports.destination(entry, stairs))
            }
            for (landing in listOf(route.topLanding, route.lightLanding, route.darkLanding)) {
                assertTrue(!world.collision.isClipped(landing), "clipped landing: $landing")
                assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
            }
        }
        assertNull(HauntedMine.deepestStairLanding(Tile(2692, 4436, 1), hasGlowingFungus = true))
    }

    private fun worldWithLandscapeKeys(): World {
        assumeTrue(
            "The 667 landscape keys are required for the in-game object and collision checks",
            Files.isRegularFile(Paths.get("..", "..", "data", "xteas", "xteas.json")),
        )
        return RealMapWorld.world
    }

    private fun assertObject(world: World, tile: Tile, id: Int) {
        val placedIds = world.chunks.getOrCreate(tile)
            .getEntities<GameObject>(tile, EntityType.STATIC_OBJECT)
            .map { it.id }
        assertTrue(id in placedIds, "expected object $id at $tile, found $placedIds")
    }

    private data class MineStairs(
        val top: Tile,
        val topLanding: Tile,
        val lightStairs: Tile,
        val lightLanding: Tile,
        val darkStairs: Tile,
        val darkLanding: Tile,
    )

    @Test
    fun `destination follows Void semantics for to, delta and near`() {
        val from = Tile(3100, 3500, 0)
        val fixed = ObjectTeleports.Entry(id = 1, option = "Enter", tile = point(0, 0), to = point(3293, 5480))
        assertEquals(Tile(3293, 5480, 0), ObjectTeleports.destination(fixed, from))

        val shifted = ObjectTeleports.Entry(id = 1, option = "Climb-down", tile = point(0, 0), delta = ObjectTeleports.Point(52, 6407, 0))
        assertEquals(Tile(3152, 9907, 0), ObjectTeleports.destination(shifted, from))

        val upstairs = ObjectTeleports.Entry(id = 1, option = "Climb-up", tile = point(0, 0), delta = ObjectTeleports.Point(0, 0, 1))
        assertEquals(Tile(3100, 3500, 1), ObjectTeleports.destination(upstairs, from))

        val near = ObjectTeleports.Entry(id = 1, option = "Enter", tile = point(0, 0), to = point(3090, 3510), near = ObjectTeleports.Area(3, 2))
        assertEquals(Tile(3092, 3510, 0), ObjectTeleports.destination(near, from))
    }

    @Test
    fun `an entry only matches its own id, tile and option`() {
        ObjectTeleports.load(listOf(ObjectTeleports.Entry(id = 28892, option = "Enter", tile = point(3165, 3561), to = point(3293, 5480))))
        val tile = Tile(3165, 3561, 0)
        assertNotNull(ObjectTeleports.find(tile, setOf(28892), "enter"))
        assertNull(ObjectTeleports.find(tile, setOf(28891), "Enter"))
        assertNull(ObjectTeleports.find(tile, setOf(28892), "Examine"))
        assertNull(ObjectTeleports.find(Tile(3165, 3561, 1), setOf(28892), "Enter"))
    }

    @Test
    fun `the whole table validates against the 667 cache and the Chaos Tunnels roster is complete`() {
        val path = Paths.get("..", "..", "data", "cfg", "object-teleports", "object-teleports.json")
        val loaded = ObjectTeleports.load(path)
        assertTrue(loaded > 1000, "table should hold the converted Void roster, was $loaded")

        val rejected = ObjectTeleports.retainValid { id -> definitions.getNullable(ObjectDef::class.java, id)?.options?.toList() }
        rejected.forEach { println("rejected: ${it.name} (${it.id}) ${it.option} at ${it.tile} from ${it.source}") }
        println("object teleports: ${ObjectTeleports.size} accepted, ${rejected.size} rejected")

        val chaosRejected = rejected.filter { it.source?.contains("chaos_tunnels") == true }
        assertTrue(chaosRejected.isEmpty(), "Chaos Tunnels entries rejected: $chaosRejected")
        val rifts = listOf(28891, 28892, 28893)
        // The five rifts actually placed in the revision-667 map (runObjectPlacementProbeTool "name rift").
        // 3130,3588 and 3176,3585 are not in Void's older data; the owner reported the level-9 rift dead.
        val riftTiles = listOf(Tile(3059, 3550), Tile(3119, 3571), Tile(3130, 3588), Tile(3165, 3561), Tile(3176, 3585))
        riftTiles.forEach { tile ->
            assertNotNull(ObjectTeleports.find(tile, rifts, "Enter"), "rift at $tile has no accepted entry")
        }
    }

    private fun point(
        x: Int,
        z: Int,
    ) = ObjectTeleports.Point(x, z, 0)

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
