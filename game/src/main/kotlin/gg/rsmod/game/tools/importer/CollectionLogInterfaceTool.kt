package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool.Cs2
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.File
import javax.imageio.ImageIO

/**
 * The OSRS Collection Log (owner 23-12 'die moeten we ook gelijk trekken'; OpenRS2 2686 interfaces 621 and 908, scripts collection_*) as one
 * window with three pages:
 *
 *  - The log (621): six tabs (OSRS' five plus our Deadman, each 77 wide by OSRS' own rule width / tabs - 3), the page list of 200 x 248 with
 *    15 px rows, the header box (41 high, 46 / 58 / 70 / 82 with one to four count lines) and the items 42 x 36 apart, six a row.
 *  - Search (621:content_search, the 'Search' button or Tab): what is typed finds items and pages in the whole log.
 *  - The overview (908, 'Overview' in the burger menu; 300 high): a card per tab, the ranks with their staff, the last 12 new items.
 *
 * Lists and items are drawn by our own clientscripts ([scripts]) from what the server sends; every id comes from [layout], so the server
 * (gg.rsmod.plugins.content.quests.tab.CollectionLogUi) reads them here by name. It shares the sprites of [DropViewerInterfaceTool], which
 * must be in the cache first. The older window 1183 stays as it was.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.CollectionLogInterfaceTool [--apply]` (servers stopped; both caches, one
 * transaction; a re-run with everything in place writes nothing).
 */
object CollectionLogInterfaceTool {
    const val INTERFACE_ID = 1294

    /** Tab pieces (tabs_tall 0-3: selected end / middle, normal end / middle) and the Combat Achievements book. */
    private val OSRS_SPRITES = listOf(2283, 2284, 2285, 2286, 3389).withIndex().associate { (i, osrs) -> osrs to 18289 + i }
    private const val FIRST_ART = 18294

    private const val ART_DIR = "art/collection-log"

    /** The tabs in window order with the OSRS item on their overview card (rendered 36 x 32); Deadman is ours. */
    val TABS = listOf("Bosses" to "12819", "Raids" to "20997", "Clues" to "30615", "Minigames" to "4509", "Other" to "21439", "Deadman" to "deadman")

    /** The rank staffs, Bronze to Gilded (OSRS items 30597, 30599, ... 30613). */
    private val STAFFS = (30597..30613 step 2).map { "$it" }

    val ART: Map<String, Int> = (TABS.map { it.second } + STAFFS).withIndex().associate { (i, n) -> n to FIRST_ART + i }

    fun staff(rank: Int): Int = ART.getValue(STAFFS[rank])

    // clientscripts
    /** (layer, scrollbar, content height, 1 = back to the top): an empty layer with its scrollbar. */
    const val LAYER_START = 5482
    /** (first child, y, transparency, colour | name): one page in the list. */
    const val LIST_ROW = 5483
    private const val SET_TRANS = 5484
    /** (layer, first child, x, y, pitch, then ten times item and count | option, ten names): items beside each other, -1 ends the row. */
    const val ITEM_ROW = 5485
    /** (first child, y, height, transparency | name): a page found by the search. */
    const val SEARCH_BLOCK = 5486
    /** (component, width, height, width mode, height mode) */
    const val SET_SIZE = 5487

    const val HEIGHT = 314
    const val OVERVIEW_HEIGHT = 300
    const val LIST_ROW_H = 15
    const val LIST_STRIDE = 2
    const val LIST_H = 244
    const val COLUMNS = 6
    const val PITCH_X = 42
    const val PITCH_Y = 36
    const val ITEMS_ROW_MAX = 10
    const val SEARCH_X = 15
    const val SEARCH_COLUMNS = 10
    const val COUNT_LINES = 4
    const val LATEST = 12
    const val LATEST_PITCH = 40
    /** The inside of a card's bar and of the big progress bar. */
    const val CARD_BAR_W = 56
    const val PROGRESS_W = 480 - 130 - 4
    const val TITLE_COLOUR = 0xff981f
    const val HOVER_STEP = 40
    /** The menu's greyed row (OSRS: c8c8c8 at transparency 200 on the lighter stripe). */
    const val MENU_OFF = 0x6c645a

    private const val ORANGE = TITLE_COLOUR
    private const val WHITE = 0xffffff
    private const val BUTTON = 0xd6d6d6

    /** The header's height with [lines] count lines. */
    fun headerHeight(lines: Int): Int = if (lines == 0) 41 else 34 + 12 * lines

    private fun hash(comp: Int) = INTERFACE_ID shl 16 or comp

    private fun swap(hide: Int, show: Int) = listOf(DmmStartLocationInterfaceImportTool.HOVER_SCRIPT, hash(hide), hash(show))

    class Layout(val components: List<C>, private val names: Map<String, Int>) {
        fun id(name: String): Int = names[name] ?: error("no component $name")
    }

    fun layout(fonts: LootKeyInterfaceImportTool.Fonts, sprite: (Int) -> Int): Layout {
        val out = ArrayList<C>()
        val names = HashMap<String, Int>()
        fun named(name: String?, id: Int): Int {
            if (name != null) check(names.put(name, id) == null) { "$name twice" }
            return id
        }
        fun layer(name: String?, x: Int, y: Int, w: Int, h: Int, parent: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, hidden: Boolean = false,
                  op: String? = null, over: List<Int> = emptyList(), leave: List<Int> = emptyList(), noClickThrough: Boolean = false, scrollbarFor: Int = -1): Int {
            val id = out.size
            out += C(id, 0, x, y, w, h, parent, wm, hm, xm, ym, hidden, ops = listOfNotNull(op), mouseOver = over, mouseLeave = leave,
                noClickThrough = noClickThrough, scrollbarFor = scrollbarFor)
            return named(name, id)
        }
        fun graphic(x: Int, y: Int, w: Int, h: Int, parent: Int, local: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, tiling: Boolean = false,
                    name: String? = null, hidden: Boolean = false, flipH: Boolean = false): Int {
            val id = out.size
            out += C(id, 5, x, y, w, h, parent, wm, hm, xm, ym, hidden, sprite = local, tiling = tiling, flipH = flipH)
            return named(name, id)
        }
        fun rect(x: Int, y: Int, w: Int, h: Int, parent: Int, colour: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, filled: Boolean = false,
                 opacity: Int = 0, name: String? = null, hidden: Boolean = false): Int {
            val id = out.size
            out += C(id, 3, x, y, w, h, parent, wm, hm, xm, ym, hidden, colour = colour, filled = filled, opacity = opacity)
            return named(name, id)
        }
        fun text(name: String?, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, text: String, colour: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0,
                 ym: Int = 0, alignX: Int = 1, alignY: Int = 1, hidden: Boolean = false): Int {
            val id = out.size
            out += C(id, 4, x, y, w, h, parent, wm, hm, xm, ym, hidden, font = font, text = text, alignX = alignX, alignY = alignY, shadow = true, colour = colour)
            return named(name, id)
        }
        fun stone(parent: Int, backing: Int, piece: Int) {
            graphic(0, 0, 2, 2, parent, sprite(backing), 1, 1, 1, 1, tiling = true)
            graphic(0, 0, 9, 9, parent, sprite(piece), tiling = true)
            graphic(0, 0, 9, 9, parent, sprite(piece + 1), xm = 2, tiling = true)
            graphic(0, 0, 9, 9, parent, sprite(piece + 2), ym = 2, tiling = true)
            graphic(0, 0, 9, 9, parent, sprite(piece + 3), xm = 2, ym = 2, tiling = true)
            graphic(0, 9, 9, 18, parent, sprite(piece + 4), hm = 1, tiling = true)
            graphic(9, 0, 18, 9, parent, sprite(piece + 5), wm = 1, tiling = true)
            graphic(0, 9, 9, 18, parent, sprite(piece + 6), hm = 1, xm = 2, tiling = true)
            graphic(9, 0, 18, 9, parent, sprite(piece + 7), wm = 1, ym = 2, tiling = true)
        }
        /** A stone button: click layer, the normal and the mouse-over look; what stands on it follows. */
        fun button(name: String, x: Int, y: Int, w: Int, h: Int, parent: Int, op: String, xm: Int = 0, hidden: Boolean = false): Int {
            val id = out.size
            layer(name, x, y, w, h, parent, xm = xm, op = op, hidden = hidden, over = swap(id + 1, id + 11), leave = swap(id + 11, id + 1))
            layer(null, 0, 0, 0, 0, id, 1, 1)
            stone(id + 1, 1040, 929)
            layer(null, 0, 0, 0, 0, id, 1, 1, hidden = true)
            stone(id + 11, 897, 921)
            return id
        }
        val root = layer("ROOT", 0, 0, 0, 0, -1, 1, 1)
        val window = layer("WINDOW", 0, 0, 500, HEIGHT, root, xm = 1, ym = 1, noClickThrough = true)
        // OSRS [proc,steelborder] 228
        graphic(1, 1, 2, 2, window, sprite(297), 1, 1, tiling = true)
        text("TITLE", 0, 6, 12, 24, window, fonts.b12, "Collection Log", ORANGE, wm = 1, xm = 1)
        graphic(0, 0, 25, 30, window, sprite(310), tiling = true)
        graphic(0, 0, 25, 30, window, sprite(311), xm = 2, tiling = true)
        graphic(0, 0, 25, 30, window, sprite(312), ym = 2, tiling = true)
        graphic(0, 0, 25, 30, window, sprite(313), xm = 2, ym = 2, tiling = true)
        graphic(-15, 30, 36, 60, window, sprite(172), hm = 1, tiling = true)
        graphic(-15, 30, 36, 60, window, sprite(315), hm = 1, xm = 2, tiling = true)
        graphic(25, -15, 50, 36, window, sprite(314), wm = 1, tiling = true)
        graphic(25, -15, 50, 36, window, sprite(173), wm = 1, ym = 2, tiling = true)
        graphic(0, 14, 10, 26, window, sprite(2546), wm = 1, xm = 1, tiling = true)
        val close = out.size
        layer("CLOSE", 3, 6, 26, 23, window, xm = 2, op = "Close", over = swap(close + 1, close + 2), leave = swap(close + 2, close + 1))
        graphic(0, 0, 26, 23, close, sprite(535))
        graphic(0, 0, 26, 23, close, sprite(536), hidden = true)
        val burger = out.size
        layer("BURGER", 7, 7, 21, 21, window, op = "Menu", over = swap(burger + 1, burger + 2), leave = swap(burger + 2, burger + 1))
        graphic(0, 0, 21, 21, burger, sprite(2289))
        graphic(0, 0, 21, 21, burger, sprite(2290), hidden = true)
        val find = button("SEARCH", 33, 7, 71, 22, window, "Search")
        graphic(8, 0, 16, 15, find, sprite(1043), ym = 1)
        text(null, 25, 1, 30, 0, find, fonts.p11, "Search", BUTTON, 1, 1, alignX = 0)
        val back = button("BACK", 33, 7, 71, 22, window, "Back", hidden = true)
        text(null, 0, 1, 30, 0, back, fonts.p11, "Back", BUTTON, 1, 1, xm = 1)

        // ---- the log (621:content)
        val log = layer("LOG", 0, 36, 20, 46, window, 1, 1, xm = 1)
        for ((i, tab) in TABS.withIndex()) {
            val t = out.size
            layer("TAB$i", 80 * i, 0, 77, 20, log, op = "View <col=ff9040>${tab.first}", over = swap(t + 1, t + 5), leave = swap(t + 5, t + 1))
            // normal, mouse-over, selected (drawn last, so it covers the other two)
            for (look in 0 until 3) {
                val l = layer(if (look == 2) "TAB${i}_ON" else null, 0, 0, 0, 0, t, 1, 1, hidden = look != 0)
                val s = if (look == 0) 2285 else 2283
                graphic(0, 0, 20, 20, l, sprite(s))
                graphic(0, 0, 36, 20, l, sprite(s + 1), wm = 1, xm = 1, tiling = true)
                graphic(0, 0, 20, 20, l, sprite(s), xm = 2, flipH = true)
            }
            text("TAB${i}_TEXT", 0, 0, 4, 0, t, fonts.p12, tab.first, ORANGE, 1, 1, xm = 1)
        }
        val listBox = layer("LISTBOX", 0, 20, 200, 20, log, hm = 1)
        rect(0, 0, 0, 0, listBox, 0x585040, 1, 1)
        val list = layer("LIST", 2, 2, 20, 4, listBox, 1, 1)
        layer("LIST_SCROLLBAR", 1, 1, 16, 2, listBox, hm = 1, xm = 2, scrollbarFor = list)
        val right = layer("RIGHT", 0, 20, 200, 20, log, 1, 1, xm = 2)
        val header = layer("HEADER", 0, 0, 0, headerHeight(1), right, wm = 1)
        val head = layer(null, 7, 0, 14, 0, header, 1, 1)
        text("NAME", 0, 0, 52, 20, head, fonts.b12, "", ORANGE, wm = 1, alignX = 0)
        text("OBTAINED", 0, 14, 52, 20, head, fonts.p11, "", ORANGE, wm = 1, alignX = 0)
        text("OBTAINED_LOW", 0, 0, 52, 20, head, fonts.p11, "", ORANGE, wm = 1, ym = 2, alignX = 0)
        for (i in 0 until COUNT_LINES) text("COUNT$i", 0, 5 + 12 * i, 0, 10, head, fonts.p11, "", ORANGE, wm = 1, ym = 2, alignX = 0)
        val book = button("BOOK", 0, 4, 50, 25, head, "Drop Viewer", xm = 2)
        graphic(0, 0, 18, 18, book, sprite(3389), xm = 1, ym = 1)
        rect(0, 0, 0, 0, header, 0x585040, 1, 1)
        val itemsBox = layer("ITEMSBOX", 0, 0, 0, headerHeight(1) - 1, right, 1, 1, ym = 2)
        val items = layer("ITEMS", 7, 4, 30, 10, itemsBox, 1, 1)
        layer("ITEMS_SCROLLBAR", 1, 1, 16, 2, itemsBox, hm = 1, xm = 2, scrollbarFor = items)
        rect(0, 0, 0, 0, itemsBox, 0x585040, 1, 1)

        // ---- search (621:content_search)
        val search = layer("FIND", 0, 36, 20, 46, window, 1, 1, xm = 1, hidden = true)
        val row = layer(null, 0, 0, 0, 35, search, wm = 1)
        text(null, 0, 0, 85, 0, row, fonts.p12, "Search:", ORANGE, hm = 1)
        val box = layer("FIELD", 85, 0, 101, 10, row, 1, 1, ym = 1, op = "Search")
        // Stretched, not tiled: the pieces are 20 high, this field is 28, and tiled a second field began under the first (SPELER-20261229-5).
        graphic(0, 0, 8, 0, box, sprite(1124), 1, 1, 1, 1)
        graphic(0, 0, 4, 0, box, sprite(1123), hm = 1)
        graphic(0, 0, 4, 0, box, sprite(1125), hm = 1, xm = 2)
        rect(0, 0, 0, 0, box, 0x000000, 1, 1, opacity = 255, name = "FIELD_ON", hidden = true)
        text("FIELD_TEXT", 8, 0, 16, 0, box, fonts.p12, "*", ORANGE, 1, 1, alignX = 0)
        layer("FIELD_CLEAR", 0, 0, 0, 0, box, hidden = true)
        val found = layer(null, 0, 35, 18, 35, search, 1, 1)
        val results = layer("RESULTS", 1, 1, 2, 2, found, 1, 1)
        layer("RESULTS_SCROLLBAR", 0, 36, 16, 37, search, hm = 1, xm = 2, scrollbarFor = results)
        rect(0, 0, 0, 0, found, 0x0e0e0c, 1, 1)
        rect(1, 1, 2, 2, found, 0x474745, 1, 1)
        val help = layer("HELP", 0, 0, 0, 0, found, 1, 1)
        text(null, 0, 15, 0, 14, help, fonts.p12, "To search for an item, type the item or category of items you are looking for.", ORANGE, wm = 1)
        text(null, 0, 50, 0, 14, help, fonts.p12, "Press TAB to toggle on/off search.", ORANGE, wm = 1)
        text(null, 0, 74, 0, 14, help, fonts.p12, "Press DEL to clear the search field.", ORANGE, wm = 1)
        text("NOTE", 0, 15, 0, 14, found, fonts.p12, "", ORANGE, wm = 1, hidden = true)

        // ---- the overview (908)
        val over = layer("OVERVIEW", 0, 40, 0, 40, window, 1, 1, hidden = true)
        val cards = layer(null, 0, 10, 20, 85, over, wm = 1, xm = 1)
        for ((i, tab) in TABS.withIndex()) {
            val card = button("CARD$i", 2 + 80 * i, 0, 76, 81, cards, "${tab.first} Collections")
            text(null, 0, 5, 0, 12, card, fonts.p12, tab.first, 0xff9933, wm = 1)
            if (tab.second == "deadman") graphic(0, 19, 32, 32, card, ART.getValue(tab.second), xm = 1)
            else graphic(0, 19, 36, 32, card, ART.getValue(tab.second), xm = 1)
            text("CARD${i}_TEXT", 0, 52, 0, 14, card, fonts.p12, "", 0xffff00, wm = 1)
            val bar = layer(null, 9, 67, 58, 7, card)
            rect(0, 0, 0, 0, bar, 0x000000, 1, 1, filled = true, opacity = 150)
            rect(1, 1, 0, 5, bar, 0xffff00, filled = true, name = "CARD${i}_FILL")
            for (part in 0 until 4) rect(57 * part / 4, 0, 57 * (part + 1) / 4 - 57 * part / 4 + 1, 7, bar, 0x000000)
        }
        val progress = layer(null, 0, 108, 20, 80, over, wm = 1, xm = 1)
        val bar = layer(null, 0, 13, 130, 33, progress, wm = 1, xm = 1)
        rect(1, 1, 2, 29, bar, 0x474745, wm = 1)
        graphic(2, 2, 4, 27, bar, sprite(3392), wm = 1, tiling = true)
        graphic(2, 2, 0, 27, bar, sprite(3391), tiling = true, name = "PROGRESS_FILL")
        text("PROGRESS_TEXT", 0, 0, 0, 31, bar, fonts.p12, "", WHITE, wm = 1)
        rect(0, 0, 0, 31, bar, 0x0e0e0c, wm = 1)
        for ((name, xm, align) in listOf(Triple("RANK", 0, 0), Triple("NEXT", 2, 2))) {
            val rank = layer(name, 0, 5, 50, 50, progress, xm = xm, hidden = true)
            rect(0, 0, 0, 0, rank, 0x000000, 1, 1, filled = true, opacity = 200)
            rect(0, 0, 0, 0, rank, 0x000000, 1, 1)
            rect(1, 1, 2, 2, rank, 0x000000, 1, 1, name = "${name}_BORDER")
            graphic(0, 0, 36, 32, rank, staff(0), xm = 1, ym = 1, name = "${name}_STAFF")
            text("${name}_TEXT", 0, 60, 90, 20, progress, fonts.p11, "", ORANGE, xm = xm, alignX = align)
        }
        val latest = layer(null, 0, 180, 20, 70, over, wm = 1, xm = 1)
        text(null, 0, 5, 120, 20, latest, fonts.p12, "Latest Collections", ORANGE, xm = 1)
        val last = layer(null, 0, 25, 4, 40, latest, wm = 1, xm = 1)
        rect(0, 0, 0, 0, last, 0x000000, 1, 1, filled = true, opacity = 200)
        rect(0, 0, 0, 0, last, 0x0e0e0c, 1, 1)
        rect(1, 1, 2, 2, last, 0x474745, 1, 1)
        text("LATEST_NONE", 0, 0, 0, 0, last, fonts.p12, "No latest collections found.", WHITE, 1, 1, hidden = true)
        layer("LATEST", 0, 4, 0, 32, last, wm = 1)

        // ---- the burger menu (621:41, two rows of 30)
        layer("OVERLAY", 0, 0, 0, 0, window, 1, 1, hidden = true, op = "Close menu", noClickThrough = true)
        val menu = layer("MENU", 0, 29, 85, 72, window, hidden = true, noClickThrough = true)
        graphic(0, 0, 0, 0, menu, sprite(1040), 1, 1, tiling = true)
        rect(0, 0, 0, 0, menu, 0x0e0e0c, 1, 1)
        rect(1, 1, 2, 2, menu, 0x5d5848, 1, 1)
        rect(2, 2, 4, 4, menu, 0x0e0e0c, 1, 1)
        for ((i, entry) in listOf("View Log" to "View Collection Log", "Overview" to "View Collection Overview").withIndex()) {
            val r = out.size
            layer("MENU$i", 0, 6 + 30 * i, 12, 30, menu, wm = 1, xm = 1, op = entry.second, over = listOf(COLOUR, hash(r + 1), WHITE), leave = listOf(COLOUR, hash(r + 1), ORANGE))
            text(null, 0, 0, 0, 0, r, fonts.p12, entry.first, ORANGE, 1, 1)
            // The page that is open: greyed, over the row, without an option.
            val on = layer("MENU${i}_ON", 0, 6 + 30 * i, 12, 30, menu, wm = 1, xm = 1, hidden = true, noClickThrough = true)
            graphic(0, 0, 0, 0, on, sprite(1040), 1, 1, tiling = true)
            rect(0, 0, 0, 0, on, WHITE, 1, 1, filled = true, opacity = 235)
            text(null, 0, 0, 0, 0, on, fonts.p12, entry.first, MENU_OFF, 1, 1)
        }
        out.forEachIndexed { i, c -> check(c.id == i && c.parent < i) { "component $i" } }
        return Layout(out, names)
    }

    private const val COLOUR = PohTeleportInterfaceImportTool.COLOUR_SCRIPT

    /** The ids alone (the server's use): fonts and sprites do not change them. */
    private val ids: Layout by lazy { layout(LootKeyInterfaceImportTool.Fonts(0, 0, 0, 0)) { 0 } }

    fun id(name: String): Int = ids.id(name)

    // ---- clientscripts

    private const val EVENT_COM = -2147483645
    private const val EVENT_COMSUBID = -2147483643
    private const val PUSH_STRING = 35
    private const val TYPE_RECT = 3
    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5

    private fun Cs2.pushAll(vararg v: Int) = apply { v.forEach { push(it) } }

    /** CC_CREATE(layer, type, first child (local 0) + [offset]). */
    private fun Cs2.create(layer: Int, type: Int, offset: Int) = push(hash(layer)).push(type).load(0).push(offset).op(4000).op(150)

    private fun Cs2.size(w: Int, h: Int, wm: Int = 0, hm: Int = 0) = pushAll(w, h, wm, hm).op(1001)

    /** The option 'Check <name>' (string local [name]); [option] = the string local of another option word. */
    private fun Cs2.check(name: Int, option: Int = -1) = apply {
        push(1)
        if (option < 0) str("Check") else op(PUSH_STRING, option)
        op(1300).str("<col=ff9040>").op(PUSH_STRING, name).op(37, 2).op(1305)
    }

    /** A white stripe (transparency in [local]) that lights up under the mouse. */
    private fun Cs2.stripe(local: Int) = push(WHITE).op(1101).push(1).op(1102).load(local).op(1103)
        .push(SET_TRANS).push(EVENT_COM).push(EVENT_COMSUBID).load(local).push(HOVER_STEP).op(4001).str("iii").op(1403)
        .push(SET_TRANS).push(EVENT_COM).push(EVENT_COMSUBID).load(local).str("iii").op(1404)

    fun scripts(l: Layout, fonts: LootKeyInterfaceImportTool.Fonts): Map<Int, ByteArray> {
        val list = l.id("LIST")
        val results = l.id("RESULTS")
        val out = LinkedHashMap<Int, ByteArray>()
        out[LAYER_START] = Cs2()
            .load(0).op(152)
            .load(3).push(1).jump(7, "bar")
            .push(0).push(0).load(0).op(2100)
            .label("bar").load(0).load(1).load(2).gosub(DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT)
            .ret().encode(4, 4)
        out[LIST_ROW] = Cs2()
            .create(list, TYPE_RECT, 0).size(0, LIST_ROW_H, 1).push(0).load(1).push(0).push(0).op(1000).stripe(2).check(0)
            .create(list, TYPE_TEXT, 1).size(0, LIST_ROW_H, 1).push(0).load(1).push(0).push(0).op(1000)
            .op(PUSH_STRING, 0).op(1112).push(fonts.p12).op(1113).load(3).op(1101).pushAll(0, 1, 0).op(1114).push(1).op(1115)
            .ret().encode(4, 4, 1)
        // (component, child, transparency)
        out[SET_TRANS] = Cs2().load(0).load(1).op(200).push(1).jump(7, "end").load(2).op(1103).label("end").ret().encode(3, 3)
        val row = Cs2()
        for (k in 0 until ITEMS_ROW_MAX) {
            val item = 5 + 2 * k
            row.load(item).push(-1).jump(8, "end")
                .load(0).push(TYPE_GRAPHIC).load(1).push(k).op(4000).op(150)
                .size(36, 32).load(2).load(4).push(k).op(4002).op(4000).load(3).push(0).push(0).op(1000).push(1).op(1116).check(1 + k, 0)
                .load(item + 1).push(1).jump(10, "many$k")
                .load(item).push(1).op(1205).goto("dim$k")
                .label("many$k").load(item).load(item + 1).op(1200)
                .label("dim$k").load(item + 1).push(0).jump(7, "next$k").push(175).op(1103)
                .label("next$k")
        }
        out[ITEM_ROW] = row.label("end").ret().encode(5 + 2 * ITEMS_ROW_MAX, 5 + 2 * ITEMS_ROW_MAX, 1 + ITEMS_ROW_MAX)
        // The name stands 15 under the first block's top, 6 under the others' (collection_populate_search_results).
        out[SEARCH_BLOCK] = Cs2()
            .create(results, TYPE_RECT, 0).push(0).load(2).push(1).push(0).op(1001).push(0).load(1).push(0).push(0).op(1000).stripe(3).check(0)
            .create(results, TYPE_TEXT, 1).size(0, 36, 1).push(SEARCH_X).load(1).push(6).op(4000).load(1).push(0).jump(7, "at").push(9).op(4000)
            .label("at").push(0).push(0).op(1000)
            .op(PUSH_STRING, 0).op(1112).push(fonts.p12).op(1113).push(0x868686).op(1101).pushAll(0, 0, 0).op(1114).push(1).op(1115)
            .ret().encode(4, 4, 1)
        out[SET_SIZE] = Cs2().load(1).load(2).load(3).load(4).load(0).op(2001).ret().encode(5, 5)
        return out
    }

    private fun spriteMap(): (Int) -> Int {
        val earlier = File(RspsPaths.data("cfg/osrsui/interfaces.tsv")).readLines().map { it.split('\t') }
            .filter { it[0] == "sprite" }.associate { it[1].toInt() to it[2].trim().toInt() }
        return { osrs -> OSRS_SPRITES[osrs] ?: DropViewerInterfaceTool.OSRS_SPRITES[osrs] ?: earlier[osrs] ?: error("OSRS sprite $osrs has no local id") }
    }

    fun mutations(library: CacheLibrary, source: ModernCacheReader): List<CacheMutation> {
        val interfaces = BottomTabRowTool.INDEX_INTERFACES
        val sprites = BottomTabRowTool.INDEX_SPRITES
        val scripts = BottomTabRowTool.INDEX_SCRIPTS
        val out = ArrayList<CacheMutation>()
        fun sha(b: ByteArray?) = b?.let { CacheItemProbeTool.sha1(it) }
        DropViewerInterfaceTool.OSRS_SPRITES.forEach { (osrs, id) ->
            check(library.data(sprites, id, 0)?.contentEquals(source.file(sprites, osrs, 0) ?: error("OSRS sprite $osrs missing")) == true) { "sprite $id: apply DropViewerInterfaceTool first" }
        }
        /** The id is already this window's own (a second version of a script), else it must be free. */
        val have = library.index(interfaces).archive(INTERFACE_ID)?.fileIds()?.toList().orEmpty()
        val ours = have.isNotEmpty()
        fun put(index: Int, id: Int, bytes: ByteArray, label: String) {
            val now = library.data(index, id, 0)
            if (now != null && now.contentEquals(bytes)) return
            check(now == null || ours) { "$label: $index:$id is already something else" }
            out += CacheMutation(index, id, 0, bytes, label, expectedCurrentSha1 = sha(now))
        }
        OSRS_SPRITES.forEach { (osrs, id) -> put(sprites, id, source.file(sprites, osrs, 0) ?: error("OSRS sprite $osrs missing"), "sprite osrs:$osrs") }
        ART.forEach { (name, id) -> put(sprites, id, StoreArtTool.encode(ImageIO.read(File(RspsPaths.data("$ART_DIR/$name.png")))), "sprite $name") }
        val fonts = LootKeyInterfaceImportTool.fonts(library)
        val layout = layout(fonts, spriteMap())
        check(have.size <= layout.components.size) { "interface $INTERFACE_ID holds ${have.size} components, the window has ${layout.components.size}" }
        scripts(layout, fonts).forEach { (id, bytes) -> put(scripts, id, bytes, "clientscript $id") }
        layout.components.forEach { c ->
            val bytes = OsrsInterfacePortTool.encode(c, INTERFACE_ID)
            val now = library.data(interfaces, INTERFACE_ID, c.id)
            if (now == null || !now.contentEquals(bytes)) {
                out += CacheMutation(interfaces, INTERFACE_ID, c.id, bytes, "interface $INTERFACE_ID:${c.id} type=${c.type}", expectedCurrentSha1 = sha(now))
            }
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val mutations =
            try {
                ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { mutations(library, it) }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) {
            println("NOTHING TO DO: the OSRS Collection Log is already in place")
            return
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write ${mutations.size} changes")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
