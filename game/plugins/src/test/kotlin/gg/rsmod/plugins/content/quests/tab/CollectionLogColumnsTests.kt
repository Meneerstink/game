package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.tools.importer.N108InterfaceImportTool.C
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.scrolls.ClueLogCatalogue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** N297/04 (owner 10-31 'Barrows: Ahrim's onder elkaar'): OSRS draws the Barrows log in 6 columns, one set per column. */
class CollectionLogColumnsTests {
    private val items = (1..25).toList()

    @Test
    fun `a 6 column page leaves the last grid column of every row empty`() {
        val page = CollectionLogPages.Page("t", CollectionLogPages.Category.BOSSES, "T", emptyList(), items, columns = 6)
        assertEquals(1, page.itemAtSlot(0))
        assertEquals(6, page.itemAtSlot(5))
        assertNull(page.itemAtSlot(6), "column 7 stays empty")
        assertEquals(7, page.itemAtSlot(C.COLUMNS), "row 2 starts with item 7")
        assertEquals(25, page.itemAtSlot(4 * C.COLUMNS), "bolt rack alone on row 5")
        assertEquals(5, page.rows)
    }

    @Test
    fun `a default page is the plain grid`() {
        val page = CollectionLogPages.Page("t", CollectionLogPages.Category.BOSSES, "T", emptyList(), items)
        for (s in items.indices) assertEquals(items[s], page.itemAtSlot(s))
    }

    @Test
    fun `all imported clue rewards fit in the Collection Log item components`() {
        val catalogue = ClueLogCatalogue.load(File("../../data/cfg/clue/collection-log.json"))
        for ((tier, page) in catalogue.pages) {
            assertTrue(page.osrsItems.size <= C.SLOTS, "$tier contains ${page.osrsItems.size} items but only ${C.SLOTS} are drawn")
        }
    }

    @Test
    fun `N297 06 KBD, Corp and DK lists match OSRS with our local item names`() {
        assertEquals(listOf("Prince black dragon", "Kbd heads", "Dragon pickaxe", "Draconic visage"), CollectionLogPages.OSRS["king black dragon"])
        val corp = CollectionLogPages.OSRS.getValue("corporeal beast")
        assertEquals(corp.indexOf("Holy elixir") + 1, corp.indexOf("Spirit shield"), "spirit shield between elixir and jar")
        val dk = CollectionLogPages.OSRS.getValue("dagannoth kings")
        assertTrue(listOf("Archers' ring", "Seers' ring", "Dragon hatchet").all { it in dk }, "local names of 6733/6731/6739")
    }

    @Test
    fun `the barrows page uses the OSRS row order and 6 columns`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/CollectionLogPages.kt").readText()
        assertTrue("Barrows.Brother.KARIL, Barrows.Brother.AHRIM, Barrows.Brother.DHAROK, Barrows.Brother.GUTHAN, Barrows.Brother.TORAG, Barrows.Brother.VERAC" in src)
        assertTrue("\"Barrows Chests opened\", columns = 6)" in src)
        assertTrue(Items.BOLT_RACK > 0)
    }

    @Test
    fun `the Collection Log window is the OSRS height 314 and its lists end above the frame (INTERFACES-OSRS-GROOTTE 34)`() {
        assertEquals(314, C.WINDOW_H, "OpenRS2 2686 interface 621:0 is 500 x 314")
        assertTrue(C.LIST_Y + C.LIST_H <= C.WINDOW_H - 8 && C.ITEMS_Y + C.ITEMS_H <= C.WINDOW_H - 8)
        val bg = javax.imageio.ImageIO.read(File("../../data/art/n108/cl_bg.png"))
        assertEquals(500 to 314, bg.width to bg.height, "cl_bg.png fits the window")
    }
}
