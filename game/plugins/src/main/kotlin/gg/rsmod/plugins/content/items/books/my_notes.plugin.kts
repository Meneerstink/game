package gg.rsmod.plugins.content.items.books

MyNotes.PAGE_ITEMS.forEach { page ->
    on_item_option(page, option = "Copy to log") { MyNotes.copy(player, player.getInteractingItemSlot(), page) }
}

on_item_option(Items.MY_NOTES, option = "Read") {
    val book = MyNotes.book(player)
    if (book == null) player.message(MyNotes.EMPTY) else player.openBook(book)
}
