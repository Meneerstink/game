package gg.rsmod.plugins.content.mechanics.pvp.breach

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.service.Service
import gg.rsmod.game.service.xtea.XteaKeyService
import gg.rsmod.util.ServerProperties
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * BREACHES-VOLLEDIG/07 (owner 03-12 21:09, "speler staat in een muur"): every spawner's own flood fill is walkable from THAT
 * spawner, but a player arrives at the first spawner (breachtele, and the way in). Measured red 03-12 21:18 before the fix:
 * North-west of the Al Kharid Mine 245/673 and West of Draynor Manor 444/718 landing tiles were not walkable from there.
 * On the real map, every landing tile of every localised site must be walkable from the site's first spawner.
 */
class BreachLandingReachTests {
    @Test
    fun `every landing tile of every localised breach site is walkable from the first spawner, on the real map`() {
        val locs = DeadmanBreach.loadLocations(File(Paths.get("..", "..", "data", "cfg", "deadman", "breach-locations.json").toString()))
        val problems =
            locs.localised.mapNotNull { l ->
                load(l.spawners)
                val landing = DeadmanBreach.landingOf(WORLD, l.spawners)
                val walk = walkable(l.spawners.first(), box(l.spawners))
                val cut = landing.filter { it !in walk }
                if (cut.isEmpty()) null else "${l.name}: ${cut.size}/${landing.size} landing tiles not walkable from ${l.spawners.first()} (e.g. ${cut.first()})"
            }
        assertEquals(emptyList(), problems)
    }

    @Test
    fun `every localised site keeps a real landing area after the walk filter`() {
        val small =
            DeadmanBreach.loadLocations(File(Paths.get("..", "..", "data", "cfg", "deadman", "breach-locations.json").toString()))
                .localised.mapNotNull { l ->
                    load(l.spawners)
                    // Sites outside this map (Varlamore, Isle of Souls) had no landing before the filter either; open() skips them.
                    val before = l.spawners.flatMap { s -> DeadmanBreach.around(WORLD, s, DeadmanBreach.LOCAL_SPAWN_RADIUS) }.distinct().size
                    val n = DeadmanBreach.landingOf(WORLD, l.spawners).size
                    if (n == before || n >= MIN_LANDING) null else "${l.name}: $n of $before landing tiles"
                }
        assertEquals(emptyList(), small)
    }

    /**
     * BREACHES-VOLLEDIG/09 (testserver 03-12 21:53): from 3022,9818 in the Dwarven Mine the player's Attack on monsters landed at
     * 3026,9832 (5x5) and 3019,9832 gave 'I can't reach that!'. Measured: 3022,9818 is a rock tile (an admin tele put the player
     * there), not walkable; from the breachtele arrival every route exists. The player's own route search, as PawnPathAction asks it.
     */
    @Test
    fun `dwarven mine - the player's route reaches the northern landing from the arrival side`() {
        val spawners = listOf(Tile(3020, 9809, 0), Tile(3026, 9826, 0), Tile(3042, 9813, 0))
        load(spawners)
        val walk = walkable(spawners.first(), box(spawners))
        val out = StringBuilder()
        assertFalse(Tile(3022, 9818, 0) in walk, "the tile of the red run is a rock tile")
        for (from in listOf(Tile(3020, 9810, 0))) {
            for ((target, size) in listOf(Tile(3026, 9832, 0) to 5, Tile(3019, 9832, 0) to 1)) {
                for (projectile in listOf(true, false)) {
                    val r =
                        gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy(
                            WORLD.collision,
                            maxDistance = gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy.PLAYER_MAX_DISTANCE,
                            maxNodes = gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy.PLAYER_MAX_NODES,
                            osrsPlayerRules = true,
                        ).calculateRoute(
                            gg.rsmod.game.model.path.PathRequest.Builder().setPoints(from, target).setSourceSize(1, 1).setTargetSize(size, size)
                                .setProjectilePath(projectile).setTouchRadius(if (projectile) 8 else 1).clipPathNodes(node = true, link = true)
                                .apply { if (!projectile) clipDiagonalTiles() }.clipOverlapTiles().build(),
                        )
                    if (!r.success) {
                        out.append("$from -> $target size $size projectile=$projectile: no route (fromWalkable=${from in walk} targetWalkable=${target in walk}); ")
                    }
                }
            }
        }
        assertEquals("", out.toString())
    }

    private fun box(spawners: List<Tile>): IntArray {
        val m = DeadmanBreach.LOCAL_SPAWN_RADIUS + REACH_MARGIN
        return intArrayOf(spawners.minOf { it.x } - m, spawners.maxOf { it.x } + m, spawners.minOf { it.z } - m, spawners.maxOf { it.z } + m)
    }

    private fun load(spawners: List<Tile>) {
        val b = box(spawners)
        val h = spawners.first().height
        for (x in b[0]..b[1] step 8) for (z in b[2]..b[3] step 8) WORLD.chunks.getOrCreate(Tile(x, z, h))
        WORLD.chunks.getOrCreate(Tile(b[1], b[3], h))
    }

    /** Breadth-first over the server's own step rule, inside the box. */
    private fun walkable(
        from: Tile,
        b: IntArray,
    ): Set<Tile> {
        val seen = hashSetOf(from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty()) {
            val t = queue.removeFirst()
            for (d in Direction.NESW) {
                val n = t.step(d)
                if (n.x < b[0] || n.x > b[1] || n.z < b[2] || n.z > b[3] || n in seen || !WORLD.collision.canStep(t, d)) continue
                seen += n
                queue += n
            }
        }
        return seen
    }

    companion object {
        /** How far beyond the spawners' landing square a walk around an obstacle may go (the same margin as production). */
        private const val REACH_MARGIN = DeadmanBreach.LANDING_WALK_MARGIN

        /** Enough floor for a breach's monsters (up to 5x5) to land apart; the smallest real site had 268 tiles before the filter. */
        private const val MIN_LANDING = 100
        private lateinit var WORLD: World

        @BeforeClass
        @JvmStatic
        fun load() {
            val w = World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true))
            w.filestore = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            w.definitions.loadAll(w.filestore)
            val xteas = XteaKeyService()
            xteas.init(mockk(relaxed = true), w, ServerProperties().loadMap(mapOf("path" to Paths.get("..", "..", "data", "xteas").toString())))
            @Suppress("UNCHECKED_CAST")
            val services = World::class.java.getDeclaredField("services").apply { isAccessible = true }.get(w) as MutableList<Service>
            services += xteas
            WORLD = w
        }

        @AfterClass
        @JvmStatic
        fun close() {
            WORLD.filestore.close()
        }
    }
}
