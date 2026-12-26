package gg.rsmod.plugins.content.areas.kourend

import com.displee.cache.CacheLibrary
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.GameObject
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

/**
 * KOUREND-RESTEN-2512: every passage stands on the tile the table names, and every place a player or monster is put on is open ground on the
 * real map with the server's own floors (a bridge floor counts one level lower, DefinitionSet.collisionTile).
 */
class KourendRouteTests {
    private fun rows(path: String) = JsonParser().parse(File("../../data/cfg/$path").readText()).let { if (it.isJsonArray) it.asJsonArray else it.asJsonObject["teleports"].asJsonArray }.map { it.asJsonObject }

    private fun tile(o: JsonObject) = Tile(o["x"].asInt, o["z"].asInt, o["height"].asInt)

    @Test
    fun `every passage object stands on its tile`() {
        val wrong = rows("object-teleports/batch-kourend.json").filter { r -> tile(r["tile"].asJsonObject).let { objects(it).none { o -> o == r["id"].asInt } } }.map { r ->
            val t = tile(r["tile"].asJsonObject)
            "${r["name"].asString} $t is on ${(0..3).filter { h -> r["id"].asInt in objects(Tile(t.x, t.z, h)) }}"
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    @Test
    fun `every landing is open ground`() {
        val landings = rows("object-teleports/batch-kourend.json").map { it["name"].asString to tile(it["to"].asJsonObject) } +
            (KourendTeleports.XERIC + KourendTeleports.MEMORIES + KourendTeleports.NEXUS).map { it.name to it.tile } +
            KourendFerries.FERRIES.map { "ferry ${it.option}" to it.at } +
            listOf("veos" to Tile(3053, 3246), "veos quay" to Tile(1824, 3690), "woodcutting guild" to KourendTeleports.WOODCUTTING_GUILD, "farming guild" to KourendTeleports.FARMING_GUILD, "djr" to Tile(1455, 3657))
        assertEquals("", landings.distinctBy { it.second }.mapNotNull { (n, t) -> closed(n, t, 12) }.joinToString("\n"))
    }

    @Test
    fun `every monster below ground stands free`() {
        assertEquals("", rows("npcs/kourend-dungeon-spawns.json").mapNotNull { closed(it["name"].asString, tile(it), 9) }.joinToString("\n"))
    }

    @Test
    fun `the shortcuts and the Shayzien course start and end on open ground`() {
        val tiles =
            listOf(
                Tile(1614, 3570), Tile(1610, 3570), Tile(1607, 3571), Tile(1603, 3571), Tile(1724, 3551), Tile(1720, 3551), Tile(1742, 3854), Tile(1752, 3854),
                Tile(1769, 3849), Tile(1774, 3849), Tile(1761, 3874), Tile(1761, 3872), Tile(1776, 3884), Tile(1776, 3880),
                Tile(1554, 3632, 3), Tile(1553, 3633, 3), Tile(1541, 3633, 2), Tile(1537, 3633, 2), Tile(1528, 3633, 2), Tile(1523, 3639, 2), Tile(1523, 3643, 3),
                Tile(1524, 3644, 3), Tile(1538, 3644, 2), Tile(1540, 3644, 2), Tile(1552, 3644, 2), Tile(1554, 3642, 2), Tile(1554, 3639, 0),
                Tile(1521, 3637, 2), Tile(1511, 3637, 2), Tile(1510, 3635, 2), Tile(1510, 3630, 2), Tile(1510, 3628, 2), Tile(1510, 3625, 2), Tile(1510, 3622, 2),
                Tile(1510, 3620, 2), Tile(1511, 3619, 2), Tile(1521, 3619, 2), Tile(1522, 3620, 2), Tile(1522, 3626, 0),
                Tile(1711, 9824), Tile(1711, 9820), Tile(1689, 9801), Tile(1687, 9801), Tile(1708, 9800), Tile(1702, 9800),
            ) + SulphurMine.CLOUDS
        assertEquals("", tiles.mapNotNull { closed("tile", it, 2) }.joinToString("\n"))
    }

    /** Null when at least [enough] tiles can be walked from [tile]; else what is there on the other floors. */
    private fun closed(name: String, tile: Tile, enough: Int): String? {
        if (walk(tile, enough) >= enough) return null
        return "$name $tile walks ${walk(tile, enough)}, other floors ${(0..3).associateWith { walk(Tile(tile.x, tile.z, it), enough) }}, objects ${objects(tile)}, " +
            "near ${(1..4).flatMap { r -> (-r..r).flatMap { x -> (-r..r).map { z -> tile.transform(x, z) } } }.distinct().filter { walk(it, enough) >= enough }.take(4)}"
    }

    private fun walk(from: Tile, enough: Int): Int {
        load(from)
        val seen = hashSetOf(from)
        val queue = ArrayDeque(listOf(from))
        while (queue.isNotEmpty() && seen.size < enough) {
            val t = queue.removeFirst()
            for (d in Direction.NESW) {
                val n = t.step(d)
                // A step has to be possible both ways: open space outside the map has no floor to come back to.
                if (n in seen || !world.collision.canStep(t, d) || !world.collision.canStep(n, d.getOpposite())) continue
                seen += n
                queue += n
            }
        }
        return seen.size
    }

    private fun objects(tile: Tile): List<Int> {
        load(tile)
        return world.chunks.get(tile)!!.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT).map { it.id }
    }

    private fun load(tile: Tile) {
        for (dx in -8..8 step 8) for (dz in -8..8 step 8) world.chunks.getOrCreate(tile.transform(dx, dz))
    }

    companion object {
        private lateinit var world: World

        @BeforeClass
        @JvmStatic
        fun open() {
            val w = World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true))
            w.filestore = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
            w.definitions.loadAll(w.filestore)
            val xteas = XteaKeyService()
            xteas.init(mockk(relaxed = true), w, ServerProperties().loadMap(mapOf("path" to Paths.get("..", "..", "data", "xteas").toString())))
            @Suppress("UNCHECKED_CAST")
            (World::class.java.getDeclaredField("services").apply { isAccessible = true }.get(w) as MutableList<Service>) += xteas
            world = w
        }

        @AfterClass
        @JvmStatic
        fun close() = world.filestore.close()
    }
}
