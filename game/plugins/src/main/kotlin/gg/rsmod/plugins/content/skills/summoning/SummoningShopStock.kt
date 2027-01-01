package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.exchange.OsrsGuidePrices
import gg.rsmod.plugins.content.mechanics.shops.ShopPageGroups

/**
 * Pikkupstix's familiar pouch and scroll shops (owner 2026-10-03, bug 210035: "please let pikkupstix sell all summoning familiar
 * pouches and his scrolls").
 *
 * The stock is every pouch of [SummoningPouchData] and every scroll of [SummoningScrollData] - the familiars this server can
 * actually summon and the special moves it knows - in level order, so a new familiar row is stocked without touching the shop.
 * 78 pouches and 67 scrolls did not fit one shop window (interface 620 drew at most 40 rows until N222), so each list is split
 * into the fewest equal shops of at most [PAGE_ROWS] rows ([pages]). Owner 2026-10-06 (bug 204956, OWNER_QUESTIONS Q2 = A): Trade opens
 * [PAGE_GROUP] directly on page 1 (the supplies shop) and the shop window's Prev page / Next page buttons walk through the supplies,
 * pouch and scroll pages ([gg.rsmod.plugins.content.mechanics.shops.ShopPageGroups]).
 *
 * Not stocked: the Meerkats pouch and its scroll (clue caskets only), the Ghast pouch 21444 (no familiar here), the Wolf Whistle
 * quest's own Spirit wolf pouch 12526 and the Daemonheim-only Dungeoneering pouches 17935..17994.
 *
 * Price: [OsrsGuidePrices.seed] (pouches and scrolls are not OSRS items, so the 667 cache value), raised to the high-alchemy
 * value by the coin currency - buying and alching never prints coins.
 */
object SummoningShopStock {
    const val POUCH_STOCK = 1_000
    const val SCROLL_STOCK = 10_000

    /** Pikkupstix's supplies shop (spirit shards, pouches, charms, headdresses): page 1 of [PAGE_GROUP]. */
    const val SUPPLIES_SHOP = "Pikkupstix's Summoning Shop"

    /** Rows per pouch/scroll page: the 40 of the old shop window, kept when N222 enlarged the window (owner asked one page only for the Quartermaster). */
    const val PAGE_ROWS = 40

    /** One shop page: its title, the dialogue line that opens it and its rows (item id to base stock). */
    data class Page(val title: String, val option: String, val stock: List<Pair<Int, Int>>)

    /** Every summonable pouch, lowest level first. */
    val pouches: List<Pair<Int, Int>> by lazy {
        SummoningPouchData.values.filter { it.craftable }.sortedWith(compareBy({ it.level }, { it.pouch })).map { it.pouch }.distinct().map { it to levelOfPouch(it) }
    }

    /** Every special-move scroll, lowest level first. */
    val scrolls: List<Pair<Int, Int>> by lazy {
        SummoningScrollData.values.filter { it.craftable }.sortedWith(compareBy({ it.level }, { it.scroll })).map { it.scroll }.distinct().map { it to levelOfScroll(it) }
    }

    private fun levelOfPouch(pouch: Int) = SummoningPouchData.values.filter { it.pouch == pouch }.minOf { it.level }

    private fun levelOfScroll(scroll: Int) = SummoningScrollData.values.filter { it.scroll == scroll }.minOf { it.level }

    /** The shop pages, pouches first. */
    val pages: List<Page> by lazy { split("Familiar pouches", "Pikkupstix's Pouches", pouches, POUCH_STOCK) + split("Summoning scrolls", "Pikkupstix's Scrolls", scrolls, SCROLL_STOCK) }

    /** What Pikkupstix's Trade opens: the supplies shop, then the pouch pages, then the scroll pages. */
    val PAGE_GROUP: ShopPageGroups.Group by lazy {
        ShopPageGroups.Group(
            name = "Pikkupstix",
            pages = listOf(SUPPLIES_SHOP) + pages.map { it.title },
            labels = listOf("Summoning supplies.") + pages.map { it.option },
        )
    }

    /**
     * [items] (id to summoning level) in the fewest pages of at most [PAGE_ROWS] rows, as equal as possible, each named after its
     * level range.
     */
    private fun split(
        label: String,
        titleBase: String,
        items: List<Pair<Int, Int>>,
        stock: Int,
    ): List<Page> {
        if (items.isEmpty()) return emptyList()
        val count = (items.size + PAGE_ROWS - 1) / PAGE_ROWS
        val size = (items.size + count - 1) / count
        return items.chunked(size).map { chunk ->
            val range = "levels ${chunk.first().second}-${chunk.last().second}"
            Page("$titleBase ($range)", "$label ($range).", chunk.map { it.first to stock })
        }
    }

    /** Price of one [item]: its OSRS guide price or cache value (0 for an unknown id). */
    fun price(
        definitions: DefinitionSet,
        item: Int,
    ): Int = definitions.getNullable(ItemDef::class.java, item)?.let { OsrsGuidePrices.seed(it) } ?: 0
}
