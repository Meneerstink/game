package gg.rsmod.plugins.content.mechanics.music

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import gg.rsmod.game.tools.importer.OsrsMusicBatchImportTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import java.io.File

/** ZULRAH-GEEN-MUZIEK-2412 (owner 24-12): every square imported from OSRS plays the OSRS track of that square. */
class OsrsMusicBatchImportTests {
    private val yml = ObjectMapper(YAMLFactory()).readValue(File("../../data/cfg/music/music_by_region.yaml"), Map::class.java)

    private fun regions(index: Int): List<Int> =
        yml.values.map { it as Map<*, *> }.filter { it["index"] == index }.flatMap { track ->
            (track["areas"] as List<*>).mapNotNull { (it as? Map<*, *>)?.get("region") as? Int }
        }

    @Test
    fun `every imported OSRS track has its own music index and at least one square`() {
        val tool = OsrsMusicBatchImportTool
        assertEquals(tool.TRACKS.size, tool.TRACKS.map { it.upstream }.toSet().size)
        assertEquals(tool.TRACKS.size, tool.TRACKS.map { it.name }.toSet().size)
        val indexes = yml.values.map { (it as Map<*, *>)["index"] as Int }
        assertEquals(indexes.size, indexes.toSet().size, "a music index is listed twice")
        tool.TRACKS.forEachIndexed { i, track ->
            assertTrue(regions(tool.musicIndex(i)).isNotEmpty(), "${track.name} (index ${tool.musicIndex(i)}) has no square")
        }
        // Nothing in the list points past the imported tracks: such an index has no name and no song in the cache.
        assertEquals(tool.musicIndex(tool.TRACKS.size - 1), indexes.max())
    }

    @Test
    fun `the squares the owner reported silent have their OSRS track`() {
        val tool = OsrsMusicBatchImportTool
        fun index(name: String) = tool.musicIndex(tool.TRACKS.indexOfFirst { it.name == name }.also { assertTrue(it >= 0, name) })
        assertTrue(8751 in regions(index("Thrall of the Serpent"))) // Zulrah's pier, ::tele 2213 3056
        assertTrue(9007 in regions(index("Coil"))) // Zulrah's shrine (the fight is an instance of this square)
        assertTrue(5178 in regions(index("Getting Down to Business"))) // Mount Karuulm, ::tele 1302 3761
        assertTrue(5536 in regions(index("Alchemical Attack!"))) // the Alchemical Hydra's room
        assertTrue(12859 in regions(142)) // Wilderness (667 track), 3244 3820
    }
}
