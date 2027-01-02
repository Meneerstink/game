package gg.rsmod.plugins.content.mechanics.objteleports

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.message.Message
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Probe
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.ladders.GenericLadders
import gg.rsmod.plugins.content.mechanics.stairs.GenericStairs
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
    fun `the boats and canoes of the table wait for the Deadman timer, doors and ladders do not`() {
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val transport = ObjectTeleports.all().filter(ObjectTeleports::isTransport)
        assertTrue(transport.map { it.id }.containsAll(listOf(42858, 6970, 6969, 17955, 21175)), "$transport")
        assertTrue(transport.none { it.name.orEmpty().contains("ladder") || it.name.orEmpty().contains("stairs") }, "$transport")
    }

    @Test
    fun `a landing on a blocked tile becomes the free tile under the player, else the nearest free one`() {
        val to = Tile(3049, 3208, 0)
        val from = Tile(3048, 3207, 1)
        assertEquals(to, ObjectTeleports.landing(to, from) { true }, "a good landing never moves")
        assertEquals(Tile(3048, 3207, 0), ObjectTeleports.landing(to, from) { it != to })
        assertEquals(Tile(3050, 3208, 0), ObjectTeleports.landing(to, from) { it == Tile(3050, 3208, 0) })
        assertEquals(to, ObjectTeleports.landing(to, from) { false }, "nothing free: unchanged")
        // The Tall tree at 2770,3683: across on the same floor, never the tile he stands on.
        assertEquals(Tile(2773, 3683, 0), ObjectTeleports.landing(Tile(2772, 3683, 0), Tile(2769, 3683, 0)) { it == Tile(2769, 3683, 0) || it == Tile(2773, 3683, 0) })
    }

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
    fun `the Hermit cave has its own entrance and exit apart from the Fremennik dungeon`() {
        val source = Files.readString(Paths.get("src/main/kotlin/gg/rsmod/plugins/content/areas/fremennik/fremmenik_slayer_dungeon.plugin.kts"))
        val world = worldWithLandscapeKeys()
        val slayerEntrance = Tile(2796, 3614)
        val hermitEntrance = Tile(2857, 3578)
        val hermitExit = Tile(2268, 4750)
        assertObject(world, slayerEntrance, 34395)
        assertObject(world, hermitEntrance, 34395)
        assertObject(world, hermitExit, 32738)
        assertTrue(source.contains("Tile(2796, 3614) -> Tile(2808, 10002)"))
        assertTrue(source.contains("Tile(2857, 3578) -> Tile(2269, 4752)"))
        assertTrue(source.contains("if (obj.tile != Tile(2268, 4750)) return@bindObjectOverride false"))
        assertTrue(source.contains("Tile(2858, 3577)"))
        for (landing in listOf(Tile(2808, 10002), Tile(2269, 4752), Tile(2858, 3577))) {
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `stairs reused outside the Magic Guild stay in their own buildings`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))

        for ((x, z) in listOf(2669 to 3243, 2914 to 3539)) {
            val bottom = Tile(x, z, 0)
            val top = Tile(x, z + 1, 1)
            assertObject(world, bottom, 1722)
            assertObject(world, top, 1723)
            val up = assertNotNull(ObjectTeleports.find(bottom, setOf(1722), "Climb-up"))
            val down = assertNotNull(ObjectTeleports.find(top, setOf(1723), "Climb-down"))
            assertEquals(Tile(x, z + 3, 1), ObjectTeleports.destination(up, Tile(x, z - 1, 0)))
            assertEquals(Tile(x, z - 1, 0), ObjectTeleports.destination(down, Tile(x, z + 3, 1)))
        }

        for ((topZ, bottomZ) in listOf(4685 to 4685, 4697 to 4696)) {
            val top = Tile(2921, topZ, 1)
            val bottom = Tile(2921, bottomZ, 0)
            assertObject(world, bottom, 26208)
            val stairs = world.chunks.getOrCreate(top).getEntities<GameObject>(top, EntityType.STATIC_OBJECT).first { it.id == 1723 }
            val from = Tile(2921, topZ + if (topZ == 4685) -1 else 2, 1)
            val landing = assertNotNull(
                GenericStairs.destination(world, stairs, from, GenericStairs.Direction.DOWN)
                    ?: GenericLadders.destination(world, stairs, from, GenericLadders.Direction.DOWN),
            )
            assertEquals(0, landing.height)
            assertTrue(landing.isWithinRadius(bottom, 4), "unexpected landing $landing near $bottom")
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `the Runecrafting Guild and the Wizards Tower are joined by their portals`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(Tile(1696, 5460, 2) to Tile(3106, 3160, 1), Tile(3107, 3160, 1) to Tile(1696, 5461, 2))
        for ((portal, landing) in routes) {
            assertObject(world, portal, 38279)
            val entry = assertNotNull(ObjectTeleports.find(portal, setOf(38279), "Enter"))
            assertEquals(landing, ObjectTeleports.destination(entry, landing))
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `ladders shared with the Barbarian Outpost descend locally`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        for (tile in listOf(Tile(2423, 3442, 1), Tile(2515, 3173, 1), Tile(2630, 3386, 2))) {
            assertObject(world, tile, 3205)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(3205), "Climb-down"))
            assertEquals(Tile(tile.x, tile.z, tile.height - 1), ObjectTeleports.destination(entry, tile))
        }

        val outside = Tile(2766, 3121, 1)
        val ladder = world.chunks.getOrCreate(outside)
            .getEntities<GameObject>(outside, EntityType.STATIC_OBJECT).first { it.id == 3205 }
        val landing = assertNotNull(GenericLadders.destination(world, ladder, Tile(2767, 3121, 1), GenericLadders.Direction.DOWN))
        assertEquals(0, landing.height)
        assertTrue(landing.x in 2764..2768 && landing.z in 3119..3123)
    }

    @Test
    fun `staircases shared with the Magic Guild walk onto the correct floors`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(
            Triple(1722, "Climb-up", Tile(2640, 4682, 1)) to Tile(2640, 4685, 2),
            Triple(1723, "Climb-down", Tile(2640, 4683, 2)) to Tile(2640, 4681, 1),
            Triple(1722, "Climb-up", Tile(2841, 5093, 0)) to Tile(2842, 5096, 1),
            Triple(1723, "Climb-down", Tile(2841, 5094, 1)) to Tile(2841, 5092, 0),
            Triple(1722, "Climb-up", Tile(2853, 5093, 0)) to Tile(2853, 5096, 1),
            Triple(1723, "Climb-down", Tile(2853, 5094, 1)) to Tile(2853, 5092, 0),
        )
        for ((origin, landing) in routes) {
            val (id, option, tile) = origin
            assertObject(world, tile, id)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), option))
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `both Stronghold of Security bone chains exit beside the surface entrance`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val landing = Tile(3081, 3421, 0)
        assertObject(world, Tile(3081, 3420, 0), 16154)
        assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        for (tile in listOf(Tile(2309, 5240, 0), Tile(2350, 5215, 0))) {
            assertObject(world, tile, 16048)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(16048), "Climb-up"))
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
        }
    }

    @Test
    fun `Stronghold of Security stairs back up reach the previous floors entrance rooms`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(
            Triple(16080, Tile(2042, 5246, 0), Tile(1859, 5243, 0)),
            Triple(16114, Tile(2123, 5251, 0), Tile(2042, 5245, 0)),
            Triple(16049, Tile(2358, 5216, 0), Tile(2123, 5252, 0)),
        )
        for ((id, tile, landing) in routes) {
            assertObject(world, tile, id)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), "Climb-up"))
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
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

    @Test
    fun `Trollheim cave entrances and exits lead where Darkan sends them`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val routes = listOf(
            Triple(34395, "Enter", Tile(2920, 3654, 0)) to Tile(2907, 10035, 0),
            Triple(34395, "Enter", Tile(2910, 3637, 0)) to Tile(2907, 10019, 0),
            Triple(34395, "Enter", Tile(2885, 3673, 0)) to Tile(2893, 10074, 0),
            Triple(34395, "Enter", Tile(2847, 3688, 0)) to Tile(2837, 10090, 2),
            Triple(3758, "Exit", Tile(2906, 10036, 0)) to Tile(2922, 3658, 0),
            Triple(3758, "Exit", Tile(2906, 10017, 0)) to Tile(2911, 3636, 0),
            Triple(32738, "Exit", Tile(2892, 10072, 0)) to Tile(2889, 3675, 0),
            Triple(32738, "Exit", Tile(2892, 10072, 2)) to Tile(2889, 3675, 0),
        )
        for ((origin, landing) in routes) {
            val (id, option, tile) = origin
            assertObject(world, tile, id)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), option), "no entry for $id at $tile")
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
            assertTrue(!world.collision.isClipped(landing), "clipped landing: $landing")
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
        // The Hermit cave exit keeps its own plugin route.
        assertNull(ObjectTeleports.find(Tile(2268, 4750, 0), setOf(32738), "Exit"))
    }

    @Test
    fun `Meiyerditch hideout ladder lands beside the hideout trapdoor as in OSRS`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        assertObject(world, Tile(3639, 3249, 0), 18120)
        val routes = listOf(
            Triple(17986, "Climb-up", Tile(3626, 9617, 0)) to Tile(3638, 3249, 0),
        )
        for ((origin, landing) in routes) {
            val (id, option, tile) = origin
            assertObject(world, tile, id)
            val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), option), "no entry for $id at $tile")
            assertEquals(landing, ObjectTeleports.destination(entry, tile))
            assertTrue(!world.collision.isClipped(landing), "clipped landing: $landing")
            assertTrue(Direction.NESW.any { world.collision.canStep(landing, it) }, "no walkable exit at $landing")
        }
    }

    @Test
    fun `Meiyerditch lab stairs land on the nearest free tile connected to the city`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val surfaceStairs = Tile(3643, 3304)
        val labStairs = Tile(3637, 9696)
        val surfaceLanding = Tile(3642, 3302)
        val labLanding = Tile(3637, 9695)
        val up = assertTeleport(world, labStairs, 18050, "Climb-up", surfaceLanding)
        assertTeleport(world, surfaceStairs, 18049, "Climb-down", labLanding)

        assertWalkableLanding(world, surfaceLanding)
        // The landing is sqrt(5) tiles from the surface stairs. Check every strictly closer tile.
        for (dx in -2..2) {
            for (dz in -2..2) {
                if (dx * dx + dz * dz >= 5) continue
                val closer = surfaceStairs.transform(dx, dz)
                assertTrue(world.collision.isClipped(closer), "closer landing is unclipped: $closer")
            }
        }

        val reached = mutableSetOf(surfaceLanding)
        val queue = ArrayDeque(listOf(surfaceLanding))
        while (queue.isNotEmpty()) {
            val tile = queue.removeFirst()
            for (direction in Direction.RS_ORDER) {
                val next = tile.step(direction)
                if (next.x !in 3600..3690 || next.z !in 3255..3350) continue
                if (world.collision.canStep(tile, direction) && reached.add(next)) queue.add(next)
            }
        }
        assertTrue(reached.any { it.z <= 3275 }, "no route south into Meiyerditch from $surfaceLanding")
        val player = routePlayer(world).apply { tile = labLanding }
        assertNotNull(Probe.routePlan(player, up).distance, "could not reach the stairs from $labLanding")
    }

    @Test
    fun `Genie Cave rope lands east of the crevice and the crevice leads back to the rope`() {
        val world = worldWithLandscapeKeys()
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        val surfaceLanding = Tile(3375, 2904)
        val caveLanding = Tile(3373, 9306)
        val rope = assertTeleport(world, Tile(3373, 9305), 10434, "Climb", surfaceLanding)
        val crevice = assertTeleport(world, Tile(3374, 2904), 10416, "Climb-down", caveLanding)
        assertWalkableLanding(world, surfaceLanding)
        assertWalkableLanding(world, caveLanding)

        val player = routePlayer(world)
        player.tile = surfaceLanding
        assertNotNull(Probe.routePlan(player, crevice).distance, "could not reach the crevice from $surfaceLanding")
        player.tile = caveLanding
        assertNotNull(Probe.routePlan(player, rope).distance, "could not reach the rope from $caveLanding")
    }

    @Test
    fun `the walled Wilderness Agility Course is singles-plus and its walls hold the whole course`() {
        val world = worldWithLandscapeKeys()
        val start = Tile(3000, 3950, 0)
        val seen = mutableSetOf(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty()) {
            val tile = queue.removeFirst()
            for (dir in Direction.NESW) {
                if (!world.collision.canStep(tile, dir)) continue
                val next = tile.step(dir)
                if (next.x !in 2970..3030 || next.z !in 3900..3990 || !seen.add(next)) continue
                queue.add(next)
            }
        }
        val outside = seen.filterNot { gg.rsmod.plugins.content.combat.SinglesPlus.contains(it) }
        assertTrue(seen.size > 50, "flood fill from $start reached only ${seen.size} tiles")
        assertTrue(outside.isEmpty(), "course tiles outside singles-plus: ${outside.take(10)}")
        for (tile in listOf(Tile(3004, 3937), Tile(3004, 3949), Tile(3005, 3952), Tile(3001, 3960), Tile(3001, 3945), Tile(2994, 3936), Tile(3005, 3963))) {
            assertTrue(gg.rsmod.plugins.content.combat.SinglesPlus.contains(tile), "obstacle $tile outside singles-plus")
        }
        for (tile in listOf(Tile(2998, 3930), Tile(2998, 3918), Tile(3005, 10362), Tile(3000, 3950, 1))) {
            assertTrue(!gg.rsmod.plugins.content.combat.SinglesPlus.contains(tile), "$tile is not the course")
        }
    }

    private fun worldWithLandscapeKeys(): World {
        assumeTrue(
            "The 667 landscape keys are required for the in-game object and collision checks",
            Files.isRegularFile(Paths.get("..", "..", "data", "xteas", "xteas.json")),
        )
        return RealMapWorld.world
    }

    private fun assertObject(world: World, tile: Tile, id: Int): GameObject {
        val objects = world.chunks.getOrCreate(tile).getEntities<GameObject>(tile, EntityType.STATIC_OBJECT)
        return assertNotNull(objects.firstOrNull { it.id == id }, "expected object $id at $tile, found ${objects.map { it.id }}")
    }

    private fun assertTeleport(world: World, tile: Tile, id: Int, option: String, landing: Tile): GameObject {
        val obj = assertObject(world, tile, id)
        assertTrue(option in obj.getDef(world.definitions).options, "object $id lacks option $option")
        val entry = assertNotNull(ObjectTeleports.find(tile, setOf(id), option), "no entry for $id at $tile")
        assertEquals(landing, ObjectTeleports.destination(entry, tile))
        return obj
    }

    private fun assertWalkableLanding(world: World, tile: Tile) {
        assertTrue(!world.collision.isClipped(tile), "clipped landing: $tile")
        assertTrue(Direction.NESW.any { world.collision.canStep(tile, it) }, "no walkable exit at $tile")
    }

    private fun routePlayer(world: World): Player =
        object : Player(world) {
            override fun handleMessages() = Unit
            override fun write(vararg messages: Message) = Unit
            override fun write(vararg messages: Any) = Unit
            override fun channelFlush() = Unit
            override fun channelClose() = Unit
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

    /** QUESTLAMP-2212: an older rule for the same ladder won, so Maisa's ladder ended in a room without a way out. */
    @Test
    fun `the ladders to Mudknuckles and Maisa land beside their own way back`() {
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        listOf(
            Triple(12389, Tile(2960, 3507), Tile(2981, 9875)),
            Triple(20275, Tile(3315, 2797), Tile(3256, 9226)),
        ).forEach { (id, ladder, landing) ->
            val down = assertNotNull(ObjectTeleports.find(ladder, setOf(id), "Climb-down"))
            assertEquals(landing, ObjectTeleports.destination(down, ladder))
        }
        listOf(
            Triple(12391, Tile(2981, 9876), Tile(2960, 3506)),
            Triple(20286, Tile(3257, 9225), Tile(3315, 2796)),
        ).forEach { (id, ladder, landing) ->
            val up = assertNotNull(ObjectTeleports.find(ladder, setOf(id), "Climb-up"))
            assertEquals(landing, ObjectTeleports.destination(up, ladder))
        }
        // The older plugin of ladder 12389 goes straight down; it has to ask the table first.
        val plugin = java.io.File("src/main/kotlin/gg/rsmod/plugins/content/areas/edgeville/brass_key_door.plugin.kts").readText()
        val ladder = plugin.substringAfter("Objs.LADDER_12389").substringBefore("handleLadder")
        assertTrue(ladder.contains("ObjectTeleports.tryTeleport"))
    }

    @Test
    fun `the whole table validates against the 667 cache and the Chaos Tunnels roster is complete`() {
        val path = Paths.get("..", "..", "data", "cfg", "object-teleports", "object-teleports.json")
        val loaded = ObjectTeleports.load(path)
        assertTrue(loaded > 1000, "table should hold the converted Void roster, was $loaded")

        val rejected = ObjectTeleports.retainValid { id -> ObjectTeleports.optionsOf(definitions, id) }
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

    @Test
    fun `an obstacle crossed both ways sends the player to the other side`() {
        val point = { x: Int, z: Int -> ObjectTeleports.Point(x, z, 1) }
        ObjectTeleports.load(
            listOf(
                ObjectTeleports.Entry(id = 18070, option = "Jump-to", tile = point(3598, 3201), from = point(3598, 3203), to = point(3598, 3201)),
                ObjectTeleports.Entry(id = 18070, option = "Jump-to", tile = point(3598, 3201), from = point(3598, 3201), to = point(3598, 3203)),
            ),
        )
        val clicked = gg.rsmod.game.model.Tile(3598, 3201, 1)
        val southward = ObjectTeleports.find(clicked, setOf(18070), "Jump-to", gg.rsmod.game.model.Tile(3598, 3204, 1))
        val northward = ObjectTeleports.find(clicked, setOf(18070), "Jump-to", gg.rsmod.game.model.Tile(3598, 3200, 1))
        kotlin.test.assertEquals(3201, southward?.to?.z)
        kotlin.test.assertEquals(3203, northward?.to?.z)
    }
}
