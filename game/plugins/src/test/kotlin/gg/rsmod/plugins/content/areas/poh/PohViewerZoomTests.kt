package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** HOUSE-VIEWER wens eigenaar 28-11 ('kamers groter'): the map zooms to the house through clientscript LAYOUT_SCRIPT. */
class PohViewerZoomTests {
    private val source = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh/PohViewer.kt").readText()

    @Test
    fun `the viewer runs the layout clientscript the import tool writes`() {
        assertTrue(
            "LAYOUT_SCRIPT = ${HouseViewerInterfaceImportTool.LAYOUT_SCRIPT}" in source,
            "PohViewer's copy of the layout script id must match HouseViewerInterfaceImportTool.LAYOUT_SCRIPT",
        )
        assertTrue(HouseViewerInterfaceImportTool.layoutScript().isNotEmpty())
    }

    @Test
    fun `the zoom shows 5 to 8 cells a side and every map refresh re-lays it out`() {
        assertTrue(".coerceIn(5, PlayerHouse.HOUSE_CHUNKS)" in source)
        assertTrue(PlayerHouse.HOUSE_CHUNKS <= HouseViewerInterfaceImportTool.CELLS, "the 9x9 cell components cover the whole house grid")
        val refresh = source.substringAfter("private fun refresh(player: Player) {").substringBefore("for (row in 0 until T.CELLS)")
        assertTrue("layout(player, s)" in refresh)
        val click = source.substringAfter("fun clickCell(").substringBefore("val view = viewAt")
        assertTrue("col >= s.n || row >= s.n" in click, "a hidden cell can't be clicked")
    }

    @Test
    fun `House Options counts the built rooms too, also after adding or removing one`() {
        val poh = File("src/main/kotlin/gg/rsmod/plugins/content/areas/poh")
        val rooms = File(poh, "PohRooms.kt").readText()
        assertTrue("setVarc(944, PlayerHouse.fixedCells(player).size + roomCount(player))" in rooms)
        listOf("fun addRoom(", "fun removeRoom(").forEach { f ->
            assertTrue("sendRoomCount(player)" in rooms.substringAfter(f).substringBefore("\n    }\n"), "$f sends the room count")
        }
        // CONTROLS-SETTINGS (29-11) moved the panel opening into HouseOptions.open (old Settings tab and Controls Settings both call it).
        assertTrue("PohRooms.sendRoomCount(player)" in File(poh, "HouseOptions.kt").readText().substringAfter("fun open("))
        assertTrue("HouseOptions.open(player)" in File(poh, "house_options.plugin.kts").readText())
    }
}
