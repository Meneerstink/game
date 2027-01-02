package gg.rsmod.plugins.content.items.books

import gg.rsmod.plugins.api.ext.takeCoins
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.osrs.OsrsOrnaments2012
import gg.rsmod.plugins.content.mechanics.ownership.Possessions

/**
 * The six god books (test plan 30-12: Jossik's option and the torn pages did nothing, so nobody could get one).
 * OSRS Wiki "God book" / "Holy book" / "Jossik": Jossik sells the damaged books for 5,000 coins each, one time; the four torn pages of
 * the god go in one by one and cannot come out again; the fourth makes the finished book. A lost book comes back from Jossik for
 * nothing with every page it had; one at a time (a finished book has a coin
 * value on a player kill, so he does not hand out spare copies; the Wiki lets him).
 * Messages: 2009scape GodBook / GodBookPlugin / JossikDialogue.
 */
enum class GodBooks(
    val title: String,
    val damaged: Int,
    val book: Int,
    val firstPage: Int,
) {
    HOLY("Holy book", Items.DAMAGED_BOOK, Items.HOLY_BOOK, Items.SARADOMIN_PAGE_1),
    UNHOLY("Unholy book", Items.DAMAGED_BOOK_3841, Items.UNHOLY_BOOK, Items.ZAMORAK_PAGE_1),
    BALANCE("Book of balance", Items.DAMAGED_BOOK_3843, Items.BOOK_OF_BALANCE, Items.GUTHIX_PAGE_1),
    WAR("Book of war", Items.DAMAGED_BOOK_19612, Items.BOOK_OF_WAR, Items.BANDOS_PAGE_1),
    LAW("Book of law", Items.DAMAGED_BOOK_19614, Items.BOOK_OF_LAW, Items.ARMADYL_PAGE_1),
    DARKNESS("Book of darkness", Items.DAMAGED_BOOK_19616, Items.BOOK_OF_DARKNESS, Items.ANCIENT_PAGE_1),
    ;

    val pages get() = firstPage until firstPage + PAGES

    enum class Insert { NOT_THIS_BOOK, ALREADY_IN, ADDED, COMPLETE }

    fun has(player: Player, page: Int): Boolean = state(player) and (1 shl page) != 0

    fun bought(player: Player): Boolean = state(player) and BOUGHT != 0

    fun complete(player: Player): Boolean = state(player) and ALL_PAGES == ALL_PAGES

    /** Puts [page] in the damaged book the player carries: the page is spent, the fourth one turns the book into the finished one. */
    fun insert(player: Player, page: Int): Insert {
        if (page !in pages || !player.inventory.contains(damaged)) return Insert.NOT_THIS_BOOK
        val bit = 1 shl (page - firstPage)
        if (state(player) and bit != 0) return Insert.ALREADY_IN
        if (!player.inventory.remove(page, 1).hasSucceeded()) return Insert.NOT_THIS_BOOK
        set(player, state(player) or bit or BOUGHT)
        if (!complete(player)) return Insert.ADDED
        val slot = player.inventory.getItemIndex(damaged, skipAttrItems = false)
        player.inventory[slot] = Item(book)
        return Insert.COMPLETE
    }

    /** Jossik's sale: the coins go and the damaged book comes, together or not at all. */
    fun buy(player: Player): Boolean {
        if (bought(player) || player.inventory.getItemCount(Items.COINS_995) < PRICE || player.inventory.freeSlotCount < 1) return false
        if (!player.takeCoins(PRICE, assureFullRemoval = true).hasSucceeded()) return false
        player.inventory.add(damaged, 1)
        set(player, state(player) or BOUGHT)
        return true
    }

    /** The form of a bought book the player has nowhere any more, or null. */
    fun lost(player: Player): Int? {
        if (!bought(player)) return null
        val form = if (complete(player)) book else damaged
        val variants = if (complete(player)) setOf(book) + OsrsOrnaments2012.ornamentsOf(book).toList() else setOf(damaged)
        return form.takeIf { Possessions.whereOwned(player, variants) == null }
    }

    private fun state(player: Player): Int = (player.attr[STATE] ?: 0) shr (ordinal * BITS) and 0x1F

    private fun set(player: Player, value: Int) {
        val shift = ordinal * BITS
        player.attr[STATE] = ((player.attr[STATE] ?: 0) and (0x1F shl shift).inv()) or (value shl shift)
    }

    companion object {
        const val PRICE = 5_000
        const val PAGES = 4
        private const val BITS = 5
        private const val ALL_PAGES = 0xF
        private const val BOUGHT = 0x10

        /** Per book five bits: the four pages and "bought". */
        val STATE = AttributeKey<Int>(persistenceKey = "god_books")
    }
}
