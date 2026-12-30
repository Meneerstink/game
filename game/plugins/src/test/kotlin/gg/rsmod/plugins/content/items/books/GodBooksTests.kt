package gg.rsmod.plugins.content.items.books

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OSRS Wiki "God book" and "Jossik"; see [GodBooks]. */
class GodBooksTests {
    @Test
    fun `every book has its own four pages and a damaged form with Check`() {
        val defs = BacklogBundleWorld.world.definitions
        fun def(id: Int) = defs.get(ItemDef::class.java, id)
        for (book in GodBooks.values()) {
            assertEquals("Damaged book", def(book.damaged).name)
            assertTrue(def(book.damaged).inventoryMenu.any { it.equals("Check", true) }, "$book")
            assertEquals(book.title.lowercase(), def(book.book).name.lowercase())
            book.pages.forEachIndexed { i, page -> assertTrue(def(page).name.lowercase().endsWith("page ${i + 1}"), "$book ${def(page).name}") }
        }
        assertEquals(24, GodBooks.values().flatMap { it.pages }.toSet().size)
    }

    @Test
    fun `four pages in any order make the book, a page twice is refused and kept`() {
        val player = BacklogBundleWorld.player()
        player.inventory.add(Items.COINS_995, 12_000)
        val book = GodBooks.LAW
        assertTrue(book.buy(player))
        assertFalse(book.buy(player), "one time only")
        assertEquals(7_000, player.inventory.getItemCount(Items.COINS_995))
        for (i in listOf(2, 0, 3)) {
            player.inventory.add(book.firstPage + i, 1)
            assertEquals(GodBooks.Insert.ADDED, book.insert(player, book.firstPage + i))
        }
        player.inventory.add(book.firstPage, 1)
        assertEquals(GodBooks.Insert.ALREADY_IN, book.insert(player, book.firstPage))
        assertEquals(1, player.inventory.getItemCount(book.firstPage))
        assertEquals(GodBooks.Insert.NOT_THIS_BOOK, book.insert(player, Items.SARADOMIN_PAGE_1))
        player.inventory.add(book.firstPage + 1, 1)
        assertEquals(GodBooks.Insert.COMPLETE, book.insert(player, book.firstPage + 1))
        assertEquals(1, player.inventory.getItemCount(Items.BOOK_OF_LAW))
        assertEquals(0, player.inventory.getItemCount(book.damaged))
        assertTrue(GodBooks.values().none { it != book && (it.bought(player) || it.complete(player)) }, "the other books are untouched")
    }

    @Test
    fun `Jossik gives a lost book back once, with its pages`() {
        val player = BacklogBundleWorld.player()
        val book = GodBooks.HOLY
        assertNull(book.lost(player))
        player.inventory.add(Items.COINS_995, 5_000)
        assertTrue(book.buy(player))
        player.inventory.add(book.firstPage, 1)
        book.insert(player, book.firstPage)
        assertNull(book.lost(player), "he still has it")
        player.inventory.remove(book.damaged, 1)
        assertEquals(book.damaged, book.lost(player))
        assertTrue(book.has(player, 0))
        player.bank.add(book.damaged, 1)
        assertNull(book.lost(player), "in the bank is not lost")
    }
}
