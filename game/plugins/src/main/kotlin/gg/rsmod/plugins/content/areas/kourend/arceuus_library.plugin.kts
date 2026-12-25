package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.content.items.lamps.ExperienceLamps

/*
 * The customers, the shelves and the reward of the Arceuus Library; rules, lines and sources in ArceuusLibrary.kt. The shelves are bound in
 * kourend_skilling_objects.plugin.kts, where every imported bookshelf is.
 */
val MOVE_BOOKS = TimerKey()

on_world_init {
    ArceuusLibrary.shuffle()
    world.timers[MOVE_BOOKS] = 100
}

on_timer(MOVE_BOOKS) {
    world.timers[MOVE_BOOKS] = 100
    if (!ArceuusLibrary.due()) return@on_timer
    ArceuusLibrary.shuffle()
    world.players.forEach { if (ArceuusLibrary.inside(it.tile)) it.message(ArceuusLibrary.SHIFT) }
}

fun title(book: ArceuusLibrary.Book) = "'<col=0000ff>${book.shortName}</col>'"

suspend fun QueueTask.request(npc: Int) {
    val lines = ArceuusLibrary.LINES.getValue(npc)
    chatPlayer("Sure, what book do you want?")
    val book = ArceuusLibrary.ask(player, npc)
    chatNpc("${lines.wants} ${title(book)}", npc = npc)
    chatPlayer("I'll see what I can do.")
}

/** Hands the book over when he carries it; true when it is done. */
suspend fun QueueTask.handIn(npc: Int): Boolean {
    val request = ArceuusLibrary.request(player) ?: return false
    val item = KourendItems.libraryBook(request.book.itemId)
    if (request.customer != npc || !player.inventory.contains(item)) return false
    if (!player.inventory.remove(item, 1, assureFullRemoval = true).hasSucceeded()) return false
    player.inventory.add(KourendItems.BOOK_OF_ARCANE_KNOWLEDGE, 1)
    player.attr.remove(ArceuusLibrary.REQUEST)
    chatNpc(ArceuusLibrary.LINES.getValue(npc).thanks, npc = npc)
    return true
}

suspend fun QueueTask.talk(npc: Int, help: Boolean) {
    val lines = ArceuusLibrary.LINES.getValue(npc)
    if (handIn(npc)) return
    val request = ArceuusLibrary.request(player)
    if (request != null) {
        if (request.customer != npc) {
            chatNpc(lines.busy, npc = npc)
            return
        }
        chatNpc("${lines.found} ${title(request.book)}", npc = npc)
        chatPlayer("Not yet, sorry.")
        chatNpc(lines.waiting, npc = npc)
        return
    }
    if (help) return request(npc)
    chatNpc(lines.hello, npc = npc)
    var pick = options("Sure, what book do you want?", "Who are you?", "No, sorry.")
    if (pick == 2) {
        chatPlayer("Who are you?")
        lines.who.forEach { chatNpc(it, npc = npc) }
        pick = if (options("Sure, what book do you want?", "No, sorry.") == 1) 1 else 3
    }
    if (pick == 1) request(npc) else if (pick == 3) chatPlayer("No, sorry.")
}

ArceuusLibrary.CUSTOMERS.forEach { npc ->
    on_npc_option(npc = npc, option = "talk-to") { player.queue { talk(npc, help = false) } }
    on_npc_option(npc = npc, option = "help") { player.queue { talk(npc, help = true) } }
    KourendItems.LIBRARY_BOOKS.forEach { (_, item) ->
        on_item_on_npc(item = item, npc = npc) {
            player.queue { if (!handIn(npc)) chatNpc(ArceuusLibrary.LINES.getValue(npc).wrong, npc = npc) }
        }
    }
}

on_npc_option(npc = ArceuusLibrary.BIBLIA, option = "talk-to") {
    player.queue {
        val npc = ArceuusLibrary.BIBLIA
        chatNpc("I have much tidying to do, so please be brief.", npc = npc)
        val book = ArceuusLibrary.request(player)?.book
        val choices = listOfNotNull("I'm looking for a book...".takeIf { book != null }, "What do you do here?", "I'll be off.")
        when (optionText(choices)) {
            "I'm looking for a book..." -> {
                chatPlayer("I'm looking for a book: <col=0000ff>${book!!.shortName}</col>")
                val shelf = ArceuusLibrary.shelfOf(book.itemId) ?: return@queue
                chatNpc("Try the ${ArceuusLibrary.place(shelf)}.", npc = npc)
                chatPlayer("Thank you.")
            }
            "What do you do here?" -> {
                chatPlayer("What do you do here?")
                chatNpc("I assist the Chief Librarian, Logosia, in the running of the Library. There is always much tidying to be done.", npc = npc)
                chatNpc("Logosia is a truly great scholar, but her temperament may not be entirely suited to the duties of a librarian.", npc = npc)
                chatPlayer("Okay, thanks.")
            }
            "I'll be off." -> chatPlayer("I'll be off.")
        }
    }
}

// The thanks of a customer: 15 times the Magic level or 5 times the Runecraft level (OSRS Wiki "Book of Arcane Knowledge"), a fixed reward as a lamp.
on_item_option(KourendItems.BOOK_OF_ARCANE_KNOWLEDGE, "read") {
    player.queue {
        val pick = options("Magic", "Runecraft", title = "Choose the experience you would like to gain:")
        val skill = when (pick) { 1 -> Skills.MAGIC; 2 -> Skills.RUNECRAFTING; else -> return@queue }
        if (!player.inventory.remove(KourendItems.BOOK_OF_ARCANE_KNOWLEDGE, 1, assureFullRemoval = true).hasSucceeded()) return@queue
        val perLevel = if (pick == 1) ArceuusLibrary.MAGIC_XP_PER_LEVEL else ArceuusLibrary.RUNECRAFT_XP_PER_LEVEL
        val gained = ExperienceLamps.grant(player, skill, (perLevel * player.skills.getMaxLevel(skill)).toDouble())
        player.message("You have been awarded $gained ${if (pick == 1) "Magic" else "Runecraft"} experience!")
    }
}
