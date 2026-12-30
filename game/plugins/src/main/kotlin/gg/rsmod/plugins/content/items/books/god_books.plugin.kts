package gg.rsmod.plugins.content.items.books

// Rules and sources: [GodBooks].

GodBooks.values().forEach { book ->
    book.pages.forEach { page ->
        on_item_on_item(item1 = page, item2 = book.damaged) {
            when (book.insert(player, page)) {
                GodBooks.Insert.ALREADY_IN -> player.message("The book already has that page.")
                GodBooks.Insert.ADDED -> player.message("You add the page to the book...")
                GodBooks.Insert.COMPLETE -> {
                    player.message("You add the page to the book...")
                    player.message("The book is now complete!")
                }
                GodBooks.Insert.NOT_THIS_BOOK -> {}
            }
        }
    }
    on_item_option(item = book.damaged, option = "Check") {
        val lines = listOf("first", "second", "third", "fourth").mapIndexed { i, name ->
            if (book.has(player, i)) "The $name page is in the book." else "The $name page is missing."
        }
        player.queue { messageBox(*lines.toTypedArray()) }
    }
}

on_npc_option(Npcs.JOSSIK, option = "Holy-book") {
    player.queue { jossikBooks(this) }
}

suspend fun jossikBooks(it: QueueTask) {
    val player = it.player
    it.chatPlayer("Have you found any prayerbooks?")
    val lost = GodBooks.values().mapNotNull { book -> book.lost(player) }
    if (lost.isNotEmpty()) {
        if (player.inventory.freeSlotCount < lost.size) {
            it.chatNpc("I have, but you don't have room for them. Come back when you do.", npc = Npcs.JOSSIK)
            return
        }
        lost.forEach { id -> player.inventory.add(id, 1) }
        it.chatNpc("As a matter of fact, I did! This book washed up on the beach, and I recognised it as yours!", npc = Npcs.JOSSIK)
        return
    }
    val forSale = GodBooks.values().filter { book -> !book.bought(player) }
    if (forSale.isEmpty()) {
        it.chatNpc("No, sorry adventurer, I haven't.", npc = Npcs.JOSSIK)
        return
    }
    it.chatNpc("Funnily enough I have! I found some books in caskets just the other day! I'll sell one to you for 5000 coins; what do you say?", npc = Npcs.JOSSIK)
    val book = forSale.getOrNull(it.options(*forSale.map { b -> b.title }.toTypedArray(), "Don't buy anything.") - 1) ?: return
    when {
        book.bought(player) -> {}
        player.inventory.getItemCount(Items.COINS_995) < GodBooks.PRICE -> it.chatPlayer("I don't have enough coins.")
        player.inventory.freeSlotCount < 1 -> it.chatPlayer("I don't have any space for it.")
        book.buy(player) -> it.chatNpc("Here you go!", npc = Npcs.JOSSIK)
    }
}
