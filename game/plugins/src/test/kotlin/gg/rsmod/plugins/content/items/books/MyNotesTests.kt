package gg.rsmod.plugins.content.items.books

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MyNotesTests {
    @Test
    fun `every one of the 26 pages has its own text`() {
        assertEquals(26, MyNotes.PAGE_ITEMS.size)
        assertEquals(26, MyNotes.PAGES.toSet().size)
        assertTrue(MyNotes.PAGES.first().startsWith("I have researched these accursed creatures of mithril"))
        assertTrue(MyNotes.PAGES.last().startsWith("...perhaps the dragonkin"))
    }

    @Test
    fun `the dropped page is any of the 26, other drops stay as they are`() {
        val found = (0..25).map { roll -> MyNotes.dropped(Item(Items.ANCIENT_PAGE)) { max -> assertEquals(25, max); roll }.id }
        assertEquals(MyNotes.PAGE_ITEMS, found)
        assertEquals(Items.BONES, MyNotes.dropped(Item(Items.BONES)) { 3 }.id)
    }

    @Test
    fun `a full logbook fits the book interface`() {
        val book = Book.fromText(MyNotes.TITLE, MyNotes.PAGES.joinToString("\n\n"))
        assertTrue(book.pages.isNotEmpty())
        assertTrue(book.pages.all { it.leftLines.size <= 15 && it.rightLines.size <= 15 })
    }
}
