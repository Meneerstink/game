package gg.rsmod.plugins.content.areas.kourend

import com.google.gson.JsonParser
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.plugin.Plugin
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.content.areas.wilderness.WildernessBossTestSupport
import gg.rsmod.plugins.content.skills.agility.RooftopCourses
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** KOUREND-RESTEN-2512: boats, teleports, passages, library, sulphur mine and the Shayzien course next to the cache they stand in. */
class KourendRestTests {
    private val definitions = WildernessBossTestSupport.definitions

    private fun options(id: Int) = definitions.get(ObjectDef::class.java, id).options.filterNotNull().map { it.lowercase() }

    @Test
    fun `the fixed item and npc ids are the ones of the import`() {
        fun name(item: Int) = definitions.get(ItemDef::class.java, item).name.lowercase()
        assertEquals("book of arcane knowledge", name(KourendItems.BOOK_OF_ARCANE_KNOWLEDGE))
        assertEquals("volcanic sulphur", name(KourendItems.VOLCANIC_SULPHUR))
        assertEquals("rada's census", name(KourendItems.libraryBook(13524)))
        assertEquals("transportation incantations", name(KourendItems.libraryBook(13537)))
        assertEquals("soul journey", name(KourendItems.libraryBook(19637)))
        val port = definitions.get(NpcDef::class.java, KourendNpcs.VEOS_PORT_SARIM)
        val quay = definitions.get(NpcDef::class.java, KourendNpcs.VEOS_PISCARILIUS)
        assertTrue(port.options.any { it.equals("Port Piscarilius", true) } && port.options.any { it.equals("Land's End", true) }, "${port.options.toList()}")
        assertTrue(quay.options.any { it.equals("Port Sarim", true) } && quay.options.any { it.equals("Land's End", true) }, "${quay.options.toList()}")
        assertEquals(2, definitions.get(NpcDef::class.java, KourendNpcs.GAS_CLOUD).size)
    }

    @Test
    fun `every Veos sails to the other one and to Land's End`() {
        val veos = KourendFerries.FERRIES.filter { it.npc == KourendNpcs.VEOS_PORT_SARIM || it.npc == KourendNpcs.VEOS_PISCARILIUS }
        assertEquals(4, veos.size)
        assertTrue(veos.all { it.fare == 0 })
    }

    @Test
    fun `every passage object offers its option`() {
        val rows = JsonParser().parse(File("../../data/cfg/object-teleports/batch-kourend.json").readText()).asJsonObject["teleports"].asJsonArray.map { it.asJsonObject }
        assertTrue(rows.size >= 25)
        rows.forEach { r -> assertTrue(r["option"].asString.lowercase() in options(r["id"].asInt), "${r["name"].asString} ${r["id"]}: ${options(r["id"].asInt)}") }
    }

    @Test
    fun `sixteen books in the library never share a shelf and Biblia knows every place`() {
        assertEquals(353, ArceuusLibrary.shelves.size)
        assertEquals(15, ArceuusLibrary.books.size)
        assertTrue(ArceuusLibrary.starts.isNotEmpty())
        repeat(50) {
            ArceuusLibrary.shuffle()
            val at = ArceuusLibrary.books.keys.associateWith { assertNotNull(ArceuusLibrary.shelfOf(it)) }
            assertEquals(at.size, at.values.toSet().size)
            at.forEach { (book, tile) ->
                assertEquals(book, ArceuusLibrary.bookAt(tile))
                assertTrue(ArceuusLibrary.inside(tile))
            }
        }
        assertEquals("bottom floor, north-eastern bay", ArceuusLibrary.place(Tile(1655, 3825, 0)))
        assertEquals("top floor, central area", ArceuusLibrary.place(Tile(1632, 3807, 2)))
    }

    @Test
    fun `the gas touches the three by three around its tile`() {
        assertTrue(SulphurMine.touches(Tile(1440, 3869), Tile(1441, 3868)))
        assertTrue(!SulphurMine.touches(Tile(1440, 3869), Tile(1442, 3869)))
        assertEquals(SulphurMine.REGION, SulphurMine.CLOUDS.map { it.regionId }.distinct().single())
        assertTrue("mine" in options(SulphurMine.ROCK))
    }

    @Test
    fun `the Shayzien laps pay what the Wiki says`() {
        assertEquals(153.5, RooftopCourses.Course.SHAYZIEN.xp.sum(), 0.01)
        assertEquals(507.5, RooftopCourses.Course.SHAYZIEN_ADVANCED.xp.sum(), 0.01)
    }

    /** Every script of this list binds something on the objects of the import; a shortcut that finds no option would only log. */
    @Test
    fun `the obstacles, shortcuts and small objects answer their options`() {
        val world = mockk<World>(relaxed = true)
        val repo = PluginRepository(world)
        every { world.definitions } returns definitions
        every { world.plugins } returns repo
        every { world.executePlugin(any(), any()) } answers { secondArg<Plugin.() -> Unit>()(Plugin(firstArg())) }
        listOf("skills.agility.Shayzien_course_plugin", "areas.kourend.Kourend_passages_plugin", "areas.kourend.Kourend_small_objects_plugin", "areas.kourend.Sulphur_mine_plugin")
            .forEach { WildernessBossTestSupport.script("gg.rsmod.plugins.content.$it", repo, world) }
        val dead = ((listOf(70869) + (70871..70881)) + listOf(62736, 62737, 70120, 69617, 69618, 69620, 69621, 70530, 69623, 74140, 74141, 70460) +
            listOf(68051, 70606, 70607, 67942, 67469, 67970, 69232, 69231, 70529, 70775, 68806, 66560, 67827, 69177, 69905))
            .filter { repo.boundObjectOptions(it).isEmpty() }
        assertEquals(emptyList(), dead.map { "$it ${options(it)}" })
    }
}
