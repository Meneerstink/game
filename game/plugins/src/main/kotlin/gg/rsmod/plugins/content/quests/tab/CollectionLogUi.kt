package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.CollectionLogInterfaceTool as T
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.runClientScript
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import java.time.LocalDate

/**
 * The Collection Log window, equal to OSRS (owner 23-12): the log with its tabs, page list and items, the search through the whole log and
 * the overview with a card per tab, the ranks and the last new items. Layout and scripts: [T]; data: [CollectionLog], [CollectionLogPages],
 * [CollectionLogRanks]. Ours next to OSRS: the Deadman tab, and the book button opens the Drop Viewer (OSRS: the Combat Achievements).
 */
object CollectionLogUi {
    const val INTERFACE = T.INTERFACE_ID

    enum class View { LOG, SEARCH, OVERVIEW }

    private val VIEW = AttributeKey<View>()
    private val CATEGORY = AttributeKey<Int>()
    private val PAGE = AttributeKey<String>()
    /** The page keys in the list, in order. */
    private val SHOWN = AttributeKey<List<String>>()
    private val QUERY = AttributeKey<String>()
    /** What a child of the results layer is: a page key or an item id. */
    private val FOUND = AttributeKey<List<Any>>()
    /** Counts the drawings of the item and result layers: a later portion of an older drawing is dropped. */
    private val DRAWN = AttributeKey<Int>()

    private const val EVENTS_OP1 = 0x2
    private const val ORANGE = 0xff981f
    private const val SELECTED_TAB = 0xffa82f
    private const val GREEN = 0x0dc10d
    private const val YELLOW = 0xffff00
    private const val GREY = 0x9e9e9e

    /** Clientscripts a tick: a long page or search comes in portions. */
    private const val SCRIPTS_PER_TICK = 60

    private fun id(name: String): Int = T.id(name)

    fun isOpen(player: Player): Boolean = player.interfaces.isVisible(INTERFACE)

    fun view(player: Player): View = player.attr[VIEW] ?: View.LOG

    fun open(player: Player, pageKey: String? = null) {
        val pages = CollectionLogPages.all(player)
        val page = pageKey?.let { k -> pages.firstOrNull { it.key == k } } ?: CollectionLogPages.byKey(player, player.attr[PAGE]) ?: pages.firstOrNull()
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INTERFACE)
        val buttons = listOf("CLOSE", "BURGER", "SEARCH", "BACK", "BOOK", "FIELD", "OVERLAY", "MENU0", "MENU1") + T.TABS.indices.flatMap { listOf("TAB$it", "CARD$it") }
        buttons.forEach { player.setInterfaceEvents(INTERFACE, id(it), -1..-1, EVENTS_OP1) }
        N108Ui.searchKey(player, INTERFACE, id("LOG"))
        player.attr.remove(SHOWN)
        player.attr[CATEGORY] = page?.category?.ordinal ?: 0
        player.attr[PAGE] = page?.key ?: ""
        toggleMenu(player, false)
        show(player, View.LOG)
    }

    // ------------------------------------------------------------------ pages of the window

    private fun show(player: Player, view: View) {
        val before = player.attr[VIEW]
        player.attr[VIEW] = view
        N108Ui.hidden(player, INTERFACE, id("LOG"), view != View.LOG)
        N108Ui.hidden(player, INTERFACE, id("FIND"), view != View.SEARCH)
        N108Ui.hidden(player, INTERFACE, id("OVERVIEW"), view != View.OVERVIEW)
        N108Ui.hidden(player, INTERFACE, id("SEARCH"), view != View.LOG)
        N108Ui.hidden(player, INTERFACE, id("BACK"), view != View.SEARCH)
        N108Ui.hidden(player, INTERFACE, id("MENU0_ON"), view == View.OVERVIEW)
        N108Ui.hidden(player, INTERFACE, id("MENU1_ON"), view != View.OVERVIEW)
        size(player, "WINDOW", 500, if (view == View.OVERVIEW) T.OVERVIEW_HEIGHT else T.HEIGHT)
        N108Ui.text(player, INTERFACE, id("TITLE"), title(player, view))
        if (view == View.SEARCH) {
            player.attr[QUERY] = ""
            drawFound(player, "")
        }
        // Typing goes to the field for as long as the search page is there, like OSRS.
        if (view == View.SEARCH || before == View.SEARCH) {
            N108Ui.field(player, INTERFACE, id("FIELD_TEXT"), id("FIELD"), id("FIELD_ON"), id("FIELD_CLEAR"), "", "", typing = view == View.SEARCH)
        }
        when (view) {
            View.LOG -> draw(player)
            View.SEARCH -> Unit
            View.OVERVIEW -> drawOverview(player)
        }
    }

    private fun title(player: Player, view: View): String =
        if (view == View.OVERVIEW) "Collection Log - Overview for ${player.username}"
        else "Collection Log - ${CollectionLog.totalObtained(player)}/${CollectionLogPages.allItems(player).size}"

    fun toggleMenu(player: Player, open: Boolean) {
        N108Ui.hidden(player, INTERFACE, id("OVERLAY"), !open)
        N108Ui.hidden(player, INTERFACE, id("MENU"), !open)
    }

    fun menu(player: Player, index: Int) {
        toggleMenu(player, false)
        show(player, if (index == 1) View.OVERVIEW else View.LOG)
    }

    /** The Search / Back button and the Tab key. */
    fun toggleSearch(player: Player) {
        if (!isOpen(player) || view(player) == View.OVERVIEW) return
        show(player, if (view(player) == View.SEARCH) View.LOG else View.SEARCH)
    }

    /** A tab, or its card on the overview. */
    fun category(player: Player, index: Int) {
        if (index !in T.TABS.indices) return
        if (view(player) == View.LOG && player.attr[CATEGORY] == index) return
        val pages = CollectionLogPages.all(player).filter { it.category.ordinal == index }
        player.attr[CATEGORY] = index
        player.attr[PAGE] = pages.firstOrNull()?.key ?: ""
        if (view(player) == View.LOG) draw(player) else show(player, View.LOG)
    }

    // ------------------------------------------------------------------ the log

    private fun colourOf(have: Int, of: Int) = when {
        of > 0 && have >= of -> "0dc10d"
        have > 0 -> "ffff00"
        else -> "ff0000"
    }

    private fun size(player: Player, component: String, w: Int, h: Int, wMode: Int = 0, hMode: Int = 0) =
        player.runClientScript(T.SET_SIZE, N108Ui.hash(INTERFACE, id(component)), w, h, wMode, hMode)

    private fun start(player: Player, layer: String, height: Int, top: Boolean) =
        player.runClientScript(T.LAYER_START, N108Ui.hash(INTERFACE, id(layer)), N108Ui.hash(INTERFACE, id("${layer}_SCROLLBAR")), height, if (top) 1 else 0)

    /** The list stripes: transparent on every second row, the open page lightest. */
    fun stripe(index: Int, selected: Boolean): Int = if (selected) 200 else if (index % 2 == 0) 235 else 255

    private fun sendRow(player: Player, index: Int, page: CollectionLogPages.Page, selected: Boolean) {
        val done = page.items.isNotEmpty() && CollectionLog.obtained(player, page) >= page.items.size
        player.runClientScript(T.LIST_ROW, index * T.LIST_STRIDE, index * T.LIST_ROW_H, stripe(index, selected), if (done) GREEN else ORANGE, page.name)
    }

    /** The count lines under 'Obtained' (OSRS '<boss> kills: n'). */
    fun countLines(player: Player, page: CollectionLogPages.Page): List<String> =
        if (page.sources.isEmpty()) emptyList()
        else listOf("${page.countLabel ?: "${page.name} kills"}: <col=ffffff>${N108Ui.number(KillCounts.ofPage(player, page))}</col>")

    fun draw(player: Player) {
        if (!isOpen(player) || view(player) != View.LOG) return
        val i = INTERFACE
        val cat = player.attr[CATEGORY] ?: 0
        for (t in T.TABS.indices) {
            N108Ui.hidden(player, i, id("TAB${t}_ON"), t != cat)
            N108Ui.colour(player, i, id("TAB${t}_TEXT"), if (t == cat) SELECTED_TAB else ORANGE)
        }
        val pages = CollectionLogPages.all(player).filter { it.category.ordinal == cat }
        val selected = pages.firstOrNull { it.key == player.attr[PAGE] } ?: pages.firstOrNull()
        player.attr[SHOWN] = pages.map { it.key }
        val at = pages.indexOf(selected)
        start(player, "LIST", pages.size * T.LIST_ROW_H, top = (at + 1) * T.LIST_ROW_H <= T.LIST_H)
        player.setInterfaceEvents(i, id("LIST"), 0..maxOf(pages.size * T.LIST_STRIDE, 1), EVENTS_OP1)
        pages.forEachIndexed { n, page -> sendRow(player, n, page, n == at) }
        drawPage(player, selected)
    }

    /** A click in the page list: [child] is the clicked child of the list layer. */
    fun entry(player: Player, child: Int) {
        val keys = player.attr[SHOWN] ?: return
        val index = child / T.LIST_STRIDE
        val page = CollectionLogPages.byKey(player, keys.getOrNull(index)) ?: return
        val old = keys.indexOf(player.attr[PAGE])
        if (old == index) return
        // Only the two rows change: the list keeps its place.
        CollectionLogPages.byKey(player, keys.getOrNull(old))?.let { sendRow(player, old, it, false) }
        sendRow(player, index, page, true)
        player.attr[PAGE] = page.key
        drawPage(player, page)
    }

    private fun drawPage(player: Player, page: CollectionLogPages.Page?) {
        val i = INTERFACE
        val lines = page?.let { countLines(player, it) }.orEmpty().take(T.COUNT_LINES)
        size(player, "HEADER", 0, T.headerHeight(lines.size), 1, 0)
        size(player, "ITEMSBOX", 0, T.headerHeight(lines.size) - 1, 1, 1)
        N108Ui.text(player, i, id("NAME"), page?.name.orEmpty())
        val have = page?.let { CollectionLog.obtained(player, it) } ?: 0
        val obtained = page?.let { "Obtained: <col=${colourOf(have, it.items.size)}>$have/${it.items.size}</col>" } ?: "Nothing to collect here yet."
        N108Ui.text(player, i, id("OBTAINED"), if (lines.isEmpty()) "" else obtained)
        N108Ui.text(player, i, id("OBTAINED_LOW"), if (lines.isEmpty()) obtained else "")
        // COUNT0 is the lowest line.
        for (c in 0 until T.COUNT_LINES) N108Ui.text(player, i, id("COUNT$c"), lines.getOrNull(lines.size - 1 - c).orEmpty())
        N108Ui.hidden(player, i, id("BOOK"), page == null || viewerSource(player, page) == null)
        val items = page?.items.orEmpty()
        start(player, "ITEMS", (items.size + T.COLUMNS - 1) / T.COLUMNS * T.PITCH_Y, top = true)
        if (items.isEmpty()) return
        player.setInterfaceEvents(i, id("ITEMS"), 0..items.size, EVENTS_OP1)
        val entries = CollectionLog.entries(player)
        portions(player, items.chunked(T.COLUMNS).mapIndexed { row, part ->
            { itemRow(player, "ITEMS", row * T.COLUMNS, 0, row * T.PITCH_Y, T.PITCH_X, part.map { it to (entries[it]?.count ?: 0) }, "Check") }
        })
    }

    private fun itemRow(player: Player, layer: String, first: Int, x: Int, y: Int, pitch: Int, items: List<Pair<Int, Int>>, option: String) {
        val ints = ArrayList<Any>(listOf(N108Ui.hash(INTERFACE, id(layer)), first, x, y, pitch))
        val names = ArrayList<Any>(listOf(option))
        for (k in 0 until T.ITEMS_ROW_MAX) {
            val (item, count) = items.getOrNull(k) ?: (-1 to 0)
            ints += item
            ints += count
            names += if (item >= 0) DropSources.itemName(player.world, item) else ""
        }
        player.runClientScript(T.ITEM_ROW, *ints.toTypedArray(), *names.toTypedArray())
    }

    /** Runs [parts] in order, [SCRIPTS_PER_TICK] a tick, until something else is drawn or the window closes. */
    private fun portions(player: Player, parts: List<() -> Unit>) {
        val drawn = (player.attr[DRAWN] ?: 0) + 1
        player.attr[DRAWN] = drawn
        parts.take(SCRIPTS_PER_TICK).forEach { it() }
        if (parts.size <= SCRIPTS_PER_TICK) return
        player.world.queue {
            for (portion in parts.drop(SCRIPTS_PER_TICK).chunked(SCRIPTS_PER_TICK)) {
                wait(1)
                if (player.attr[DRAWN] != drawn || !isOpen(player)) return@queue
                portion.forEach { it() }
            }
        }
    }

    /** 'Check' on an item (OSRS: 'You have received 1 x Abyssal orphan.'), with the kill count of the first one. */
    fun inspect(player: Player, slot: Int) {
        val page = CollectionLogPages.byKey(player, player.attr[PAGE]) ?: return
        page.items.getOrNull(slot)?.let { check(player, it) }
    }

    private fun check(player: Player, item: Int) {
        val entry = CollectionLog.entries(player)[item]
        player.message("You have received ${N108Ui.number(entry?.count ?: 0)} x ${DropSources.itemName(player.world, item)}." +
            if (entry != null && entry.kc > 0) " The first at kill count ${N108Ui.number(entry.kc)}." else "")
    }

    /** The Drop Viewer entry behind the page's book button, null when no source of the page has one. */
    fun viewerSource(player: Player, page: CollectionLogPages.Page): String? = page.sources.firstOrNull { DropSources.byKey(player, it) != null }

    fun book(player: Player) {
        val page = CollectionLogPages.byKey(player, player.attr[PAGE]) ?: return
        DropViewer.open(player, viewerSource(player, page) ?: return)
    }

    // ------------------------------------------------------------------ search

    class Hit(val page: CollectionLogPages.Page, val items: List<Int>)

    /** Every page with the items whose name or whose page's name holds [query] (collection_populate_search_results). */
    fun find(player: Player, query: String): List<Hit> {
        val q = query.lowercase()
        if (q.isEmpty()) return emptyList()
        return CollectionLogPages.all(player).sortedBy { it.category.ordinal }.mapNotNull { page ->
            val items = if (q in page.name.lowercase()) page.items else page.items.filter { q in DropSources.itemName(player.world, it).lowercase() }
            if (items.isEmpty()) null else Hit(page, items)
        }
    }

    const val MAX_FOUND = 400

    /** `::uisearch <text>` from the field (client RspsUi). */
    fun search(player: Player, text: String) {
        if (!isOpen(player) || view(player) != View.SEARCH) return
        val q = text.take(30)
        if (q == player.attr[QUERY]) return
        player.attr[QUERY] = q
        drawFound(player, q)
    }

    private fun drawFound(player: Player, query: String) {
        val hits = find(player, query)
        val note = when {
            query.isEmpty() -> ""
            hits.isEmpty() -> "No items matching search criteria found."
            hits.sumOf { it.items.size } >= MAX_FOUND -> "Too many search results, please be more specific."
            else -> ""
        }
        N108Ui.hidden(player, INTERFACE, id("HELP"), query.isNotEmpty())
        N108Ui.hidden(player, INTERFACE, id("NOTE"), note.isEmpty())
        N108Ui.text(player, INTERFACE, id("NOTE"), note)
        val found = ArrayList<Any>()
        val parts = ArrayList<() -> Unit>()
        var y = 0
        if (note.isEmpty()) hits.forEachIndexed { n, hit ->
            val rows = hit.items.chunked(T.SEARCH_COLUMNS)
            val itemsY = y + (if (n == 0) 15 else 6) + 28
            val height = itemsY + (rows.size - 1) * T.PITCH_Y + 40 - y
            val first = found.size
            val top = y
            parts += { player.runClientScript(T.SEARCH_BLOCK, first, top, height, if (n % 2 == 0) 235 else 255, hit.page.name) }
            found += hit.page.key
            found += hit.page.key
            rows.forEachIndexed { r, items ->
                val child = found.size
                parts += { itemRow(player, "RESULTS", child, T.SEARCH_X, itemsY + r * T.PITCH_Y, T.PITCH_X, items.map { it to 0 }, "Check") }
                found.addAll(items)
            }
            y += height
        }
        player.attr[FOUND] = found
        start(player, "RESULTS", y, top = true)
        if (found.isNotEmpty()) player.setInterfaceEvents(INTERFACE, id("RESULTS"), 0..found.size, EVENTS_OP1)
        portions(player, parts)
    }

    /** A click in the results: an item tells its count, the page around it opens that page. */
    fun foundClick(player: Player, child: Int) {
        when (val hit = player.attr[FOUND]?.getOrNull(child)) {
            is Int -> check(player, hit)
            is String -> {
                val page = CollectionLogPages.byKey(player, hit) ?: return
                player.attr[CATEGORY] = page.category.ordinal
                player.attr[PAGE] = page.key
                show(player, View.LOG)
            }
        }
    }

    // ------------------------------------------------------------------ the overview

    private fun drawOverview(player: Player) {
        val i = INTERFACE
        val have = CollectionLog.entries(player).keys
        for (c in CollectionLogPages.Category.values()) {
            val items = CollectionLogPages.all(player).filter { it.category == c }.flatMap { it.items }.toSet()
            val got = items.count { it in have }
            val done = items.isNotEmpty() && got >= items.size
            N108Ui.text(player, i, id("CARD${c.ordinal}_TEXT"), "$got/${items.size}")
            N108Ui.colour(player, i, id("CARD${c.ordinal}_TEXT"), if (done) GREEN else if (got > 0) YELLOW else GREY)
            N108Ui.colour(player, i, id("CARD${c.ordinal}_FILL"), if (done) GREEN else YELLOW)
            size(player, "CARD${c.ordinal}_FILL", if (got == 0) 0 else 1 + got * (T.CARD_BAR_W - 1) / items.size, 5)
        }
        val total = CollectionLogPages.allItems(player).size
        val count = CollectionLog.totalObtained(player)
        val ranks = CollectionLogRanks.of(total)
        val rank = ranks.lastOrNull { count >= it.from }
        val next = ranks.firstOrNull { count < it.from }
        rankBox(player, "RANK", rank)
        rankBox(player, "NEXT", next)
        N108Ui.text(player, i, id("PROGRESS_TEXT"), "Collections Logged: $count" + if (next != null) "/${next.from}" else "")
        val low = rank?.from ?: 0
        size(player, "PROGRESS_FILL", if (next == null) T.PROGRESS_W else (count - low) * T.PROGRESS_W / (next.from - low), 27)
        val latest = CollectionLog.recent(player).take(T.LATEST)
        N108Ui.hidden(player, i, id("LATEST_NONE"), latest.isNotEmpty())
        // No scrollbar here: the row is drawn over what stood there; it never gets shorter.
        latest.chunked(T.ITEMS_ROW_MAX).forEachIndexed { n, part ->
            itemRow(player, "LATEST", n * T.ITEMS_ROW_MAX, n * T.ITEMS_ROW_MAX * T.LATEST_PITCH, 0, T.LATEST_PITCH, part.map { it.item to 1 }, "Check-obtained")
        }
        if (latest.isNotEmpty()) player.setInterfaceEvents(i, id("LATEST"), 0..latest.size, EVENTS_OP1)
    }

    private fun rankBox(player: Player, name: String, rank: CollectionLogRanks.Rank?) {
        N108Ui.hidden(player, INTERFACE, id(name), rank == null)
        N108Ui.text(player, INTERFACE, id("${name}_TEXT"), rank?.let { "${it.numeral}: <col=ffffff>${it.title}" }.orEmpty())
        if (rank == null) return
        N108Ui.colour(player, INTERFACE, id("${name}_BORDER"), rank.colour)
        player.setComponentSprite(INTERFACE, id("${name}_STAFF"), T.staff(rank.index))
    }

    /** 'Check-obtained' on one of the latest collections. */
    fun latest(player: Player, index: Int) {
        val entry = CollectionLog.recent(player).getOrNull(index) ?: return
        player.message("${player.username} obtained ${DropSources.itemName(player.world, entry.item)} ${ago(entry.day, LocalDate.now().toEpochDay())}.")
    }

    /** When an item came: items from before the date was kept have none. */
    fun ago(day: Long, today: Long): String = when {
        day <= 0L -> "recently"
        day >= today -> "today"
        day == today - 1 -> "yesterday"
        else -> "${today - day} days ago"
    }
}
