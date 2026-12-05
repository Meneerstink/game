package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.tools.importer.N108InterfaceImportTool.C
import gg.rsmod.plugins.api.cfg.Items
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
    fun `the barrows page uses the OSRS row order and 6 columns`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/CollectionLogPages.kt").readText()
        assertTrue("Barrows.Brother.KARIL, Barrows.Brother.AHRIM, Barrows.Brother.DHAROK, Barrows.Brother.GUTHAN, Barrows.Brother.TORAG, Barrows.Brother.VERAC" in src)
        assertTrue("\"Barrows Chests opened\", columns = 6)" in src)
        assertTrue(Items.BOLT_RACK > 0)
    }
}
