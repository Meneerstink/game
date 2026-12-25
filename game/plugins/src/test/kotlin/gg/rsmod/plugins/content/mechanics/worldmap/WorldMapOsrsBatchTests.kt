package gg.rsmod.plugins.content.mechanics.worldmap

import gg.rsmod.game.tools.importer.KebosWorldMapTool
import gg.rsmod.game.tools.importer.WildernessDungeonsMapTool.Chunk
import gg.rsmod.game.tools.importer.WorldMapOsrsBatches
import gg.rsmod.game.tools.importer.WorldMapSquareTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * KOUREND-WERELDKAART-ONTBREEKT-2412 (owner 24-12: Kourend on its real OSRS place, the OSRS names on the map). The pieces and labels
 * are data read from the OSRS cache; these tests hold what the client needs of them: a label is only shown when a piece of its own level
 * holds its tile, and two pieces of one map may not be drawn over each other.
 */
class WorldMapOsrsBatchTests {
    private val batches = listOf("kourend", "kebos-underground", "kourend-underground", "kourend-dungeons", "sire", "osrs-names").associateWith { WorldMapSquareTool.BATCHES.getValue(it) }

    private fun overlap(
        a: Chunk,
        b: Chunk,
    ) = a.dx1 <= b.dx2 && b.dx1 <= a.dx2 && a.dz1 <= b.dz2 && b.dz1 <= a.dz2

    @Test
    fun `no two pieces of a map are drawn over each other and a piece keeps its size`() {
        batches.forEach { (name, batch) ->
            batch.chunks.forEach { c ->
                assertEquals(c.sx2 - c.sx1, c.dx2 - c.dx1, "$name $c width")
                assertEquals(c.sz2 - c.sz1, c.dz2 - c.dz1, "$name $c height")
                assertTrue(batch.chunks.none { it !== c && overlap(it, c) }, "$name: $c overlaps another piece")
            }
        }
    }

    @Test
    fun `every label and link stands on a piece of its own level`() {
        batches.filter { it.value.chunks.isNotEmpty() }.forEach { (name, batch) ->
            batch.labels.forEach { l ->
                assertTrue(batch.chunks.any { it.level == l.level && l.x in it.sx1..it.sx2 && l.z in it.sz1..it.sz2 }, "$name: label '${l.text}' at ${l.x}, ${l.z} level ${l.level}")
            }
            batch.links.forEach { l ->
                assertTrue(batch.chunks.any { it.level == 0 && l.x in it.sx1..it.sx2 && l.z in it.sz1..it.sz2 }, "$name: link at ${l.x}, ${l.z}")
            }
        }
    }

    @Test
    fun `Kourend lies where OSRS has it and takes Kebos out of the south-west corner`() {
        val kourend = batches.getValue("kourend")
        kourend.chunks.forEach { c ->
            assertEquals(c.sx1 to c.sz1, c.dx1 to c.dz1, "Kourend piece $c is drawn on its own tiles")
            assertTrue(c.sx2 < 2048, "Kourend piece $c lies west of the 667 map")
        }
        // The four Kebos squares and Watson's house: their old pieces go, the new ones hold the same land.
        assertEquals(listOf(KebosWorldMapTool.chunk().toString(), KebosWorldMapTool.watsonChunk().toString()), kourend.drop.map { it.toString() })
        kourend.drop.forEach { old ->
            assertTrue(kourend.chunks.any { it.sx1 <= old.sx1 && it.sx2 >= old.sx2 && it.sz1 <= old.sz1 && it.sz2 >= old.sz2 }, "land of $old stays on the map")
        }
        val names = kourend.labels.map { it.text.replace("<br>", " ") }
        listOf("Kingdom of Great Kourend", "Hosidius", "Arceuus", "Lovakengj", "Shayzien", "Port Piscarilius", "Kebos Lowlands", "Mount Karuulm", "Farming Guild").forEach {
            assertTrue(it in names, "label $it")
        }
        // Sea fills the new outline: every square west of 2048 on the map's rows is land or sea.
        val land = WorldMapSquareTool.displaySquares(kourend.chunks).toSet()
        assertTrue(land.all { it in kourend.sea }, "the sea list spans all Kourend squares")
        assertEquals(98, land.size)
    }

    @Test
    fun `the underground maps carry the OSRS names`() {
        fun names(batch: String) = batches.getValue(batch).labels.map { it.text.replace("<br>", " ") }
        assertTrue(listOf("Alchemical Hydra", "Hydras", "Wyrms", "Drakes", "Lizardman Caves").all { it in names("kebos-underground") })
        assertTrue(listOf("Sarachnis", "Abyssal demons", "Dust devils", "Nechryael").all { it in names("kourend-underground") })
        assertEquals(4, names("sire").count { it == "Sire" })
        assertTrue(listOf("Zulrah's shrine", "Larran's Chest", "Jaltevas Pyramid", "Elid Delta", "Bay of Elidinis").all { it in names("osrs-names") })
        assertEquals(WorldMapSquareTool.BATCHES.keys, WorldMapSquareTool.BATCHES.keys + WorldMapSquareTool.GROUPS.values.flatten())
    }
}
