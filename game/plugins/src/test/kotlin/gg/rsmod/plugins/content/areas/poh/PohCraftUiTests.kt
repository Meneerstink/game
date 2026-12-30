package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool.Bench
import gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool.Lectern
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** WERKBANK-GUI + LESSENAAR-GUI (owner 28-11, design v3): the two screens, their buttons and the callers. */
class PohCraftUiTests {
    private val fonts = LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4)
    private val poh = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh")

    @Test
    fun `both screens build with ids 0 to count and every button is clickable`() {
        val bench = PohCraftInterfaceImportTool.workbench(fonts)
        val lectern = PohCraftInterfaceImportTool.lectern(fonts)
        assertEquals(Bench.COUNT, bench.size)
        assertEquals(Lectern.COUNT, lectern.size)
        (0 until Bench.CATS).forEach { assertEquals(listOf("Select"), bench[Bench.cat(it)].ops) }
        (0 until Bench.PIECES).forEach { assertEquals(listOf("Make"), bench[Bench.piece(it)].ops) }
        (0 until Lectern.TABS).forEach { assertEquals(listOf("Select"), lectern[Lectern.tab(it)].ops) }
        Lectern.AMOUNTS.forEachIndexed { i, a -> assertEquals(listOf(a), lectern[Lectern.amount(i)].ops) }
        assertEquals(listOf("Create"), lectern[Lectern.CREATE].ops)
        // a pressed-in layer per selectable button, hidden until picked
        assertTrue(bench[Bench.cat(0) + PohCraftInterfaceImportTool.BUTTON_IN].hidden)
        assertTrue(lectern[Lectern.tab(0) + PohCraftInterfaceImportTool.BUTTON_IN].hidden)
    }

    @Test
    fun `the plugin binds every button and the callers use the screens instead of the chat menus`() {
        val build = File(poh, "poh_build.plugin.kts").readText()
        assertTrue("PohCraftUi.click(player, PohCraftUi.WORKBENCH, c)" in build)
        assertTrue("PohCraftUi.click(player, PohCraftUi.LECTERN, c)" in build)
        assertTrue("PohCraftUi.WORKBENCH, PohCraftUi.LECTERN).forEach { screen ->" in build, "Close works on both")
        val workshop = File(poh, "PohWorkshop.kt").readText()
        assertTrue("PohCraftUi.workbench(task, benchLevel, categories)" in workshop)
        assertTrue("\"Make which flatpack?\"" !in workshop)
        val use = File(poh, "PohFurnitureUse.kt").readText()
        assertTrue("PohCraftUi.lectern(task, views)" in use)
        assertTrue("\"Make which tablet?\"" !in use)
        // every clickable component gets its interface events (a real click needs them - LESSEN 28-11 HOUSE-VIEWER)
        val ui = File(poh, "PohCraftUi.kt").readText()
        listOf("WORKBENCH, base, -1..-1, OP1", "LECTERN, base, -1..-1, OP1", "LECTERN, Lectern.amount(j), -1..-1, OP1", "LECTERN, Lectern.CREATE, -1..-1, OP1")
            .forEach { assertTrue(it in ui, it) }
    }

    /** 30-12: the menu showed four materials at most, so an undead dummy (5) or an ornate pool (11) never said what was missing. */
    @Test
    fun `every hotspot's menu has room for all the materials of all its pieces`() {
        val menus = PohFurniture.HOTSPOTS.map { h -> h.key to h.decos.filterNotNull() }.filter { it.second.isNotEmpty() }
        assertTrue(menus.any { (_, pieces) -> pieces.any { it.materials.size > 4 } }, "the pools and dummies are in the check")
        menus.forEach { (key, pieces) ->
            val places = PohBuildUi.places(pieces.map { it.materials.size })
            pieces.zip(places).forEach { (piece, place) ->
                assertTrue(12 + piece.materials.size * 12 <= place.height || piece.materials.size <= 4, "$key ${piece.name}")
            }
            places.groupBy { it.column }.values.forEach { column ->
                column.zipWithNext().forEach { (a, b) -> assertTrue(a.y + a.height <= b.y, "$key: entries overlap") }
            }
            val entries = pieces.sumOf { maxOf(1, (it.materials.size + 3) / 4) }
            assertTrue(entries <= gg.rsmod.game.tools.importer.PohBuildInterfaceImportTool.Furniture.ENTRIES, "$key needs $entries entries")
        }
        // Up to four materials the OSRS layout stays as it was.
        assertEquals(listOf(36, 114, 192), PohBuildUi.places(listOf(4, 3, 1)).map { it.y })
        assertEquals(listOf(0, 64, 128, 192, 0), PohBuildUi.places(listOf(1, 2, 3, 4, 4)).map { it.y })
    }
}
