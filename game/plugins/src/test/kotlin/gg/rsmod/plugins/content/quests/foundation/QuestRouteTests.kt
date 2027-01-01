package gg.rsmod.plugins.content.quests.foundation

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.service.Service
import gg.rsmod.game.service.xtea.XteaKeyService
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import gg.rsmod.util.ServerProperties
import io.mockk.mockk
import org.junit.AfterClass
import org.junit.BeforeClass
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** QUESTHELPER-PIJL (owner 2026-12-31): the Quest Helper's arrow over stairs and into and out of dungeons, on the real map. */
class QuestRouteTests {
    private fun wayIn(x: Int, z: Int, height: Int = 0) = (QuestRoute.wayIn(WORLD, Tile(x, z, height)) as? QuestRoute.Via)?.loc

    private fun wayOn(from: Tile, goal: Tile): QuestRoute.Route = QuestRoute.wayOn(WORLD, from, QuestRoute.pocket(WORLD, from), goal)

    @Test
    fun `from the surface the arrow shows the ladder or cave that leads to a dungeon step`() {
        assertEquals(Tile(2960, 3507, 0), wayIn(2980, 9871), "Mudknuckles")
        assertEquals(Tile(3315, 2797, 0), wayIn(3222, 9248), "Maisa")
        assertEquals(Tile(3233, 2888, 0), wayIn(3237, 9317), "Azzanadra in the Jaldraocht Pyramid")
        assertEquals(Tile(3103, 3159, 0), wayIn(3103, 3163, 2), "Grayzag on the top floor of the Wizards' Tower: a staircase of two by two, he stands in a corner")
    }

    @Test
    fun `the tunnel of the pyramid lands on Azzanadra's floor`() {
        assertEquals(QuestRoute.Direct, wayOn(Tile(3233, 9313, 0), Tile(3237, 9317, 0)))
    }

    @Test
    fun `inside a dungeon the arrow shows the way out to a step on the surface`() {
        val out = wayOn(Tile(2980, 9871, 0), Tile(3222, 3218, 0))
        assertTrue(out is QuestRoute.Via && out.loc.z > 6400 && out.loc.isWithinRadius(Tile(2980, 9871, 0), 64), "way out: ${(out as? QuestRoute.Via)?.loc}")
    }

    /** Not a rule but a list: which quest steps off the surface have no known way (a boat or a quest's own trip). */
    @Test
    fun `most quest steps off the surface have a way in`() {
        val started = System.nanoTime()
        val goals =
            FoundationQuests.HELPERS.flatMap { q -> q.steps.mapNotNull { s -> (s.fight?.tile ?: s.location ?: s.search?.tile)?.let { q.name to it } } }
                .filter { !QuestRoute.onSurface(it.second) }.distinctBy { it.second }
        val unknown = goals.filter { QuestRoute.wayIn(WORLD, it.second) == QuestRoute.Unknown }
        println("QUESTROUTE ${goals.size} steps off the surface, ${unknown.size} without a way, ${(System.nanoTime() - started) / 1_000_000} ms")
        unknown.forEach { println("QUESTROUTE no way: ${it.first} ${it.second}") }
        assertTrue(unknown.size * 2 < goals.size, "no way to ${unknown.size} of ${goals.size}")
    }

    companion object {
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
            ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
            QuestRoute.load(Paths.get("..", "..", "data", "cfg", "quest_ways.tsv").toFile())
            WORLD = w
        }

        @AfterClass
        @JvmStatic
        fun close() {
            WORLD.filestore.close()
        }
    }
}
