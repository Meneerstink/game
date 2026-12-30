package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool.Cs2
import gg.rsmod.game.tools.importer.OsrsInterfacePortTool.C
import java.io.File
import javax.imageio.ImageIO

/**
 * Drop Viewer v7 (owner 23-12, screens/DROPVIEWER-VOORSTEL-2312/voorstel-2.png GOEDGEKEURD): the OSRS Combat Achievements window as our Drop
 * Viewer. One window with two pages:
 *
 *  - The entry page = OSRS interface 713 (480 x 314; scripts ca_boss_*): progress bar 'Collection Log: x/y', name, three 50 x 25 buttons
 *    (Collection Log, Show on map, Wiki), tabs Drops / Overview over the 290 x 187 box, the turning model, Combat Level, Kill Count, Boss list.
 *  - The list page = OSRS interface 716: search field and cards of 145 x 88, three a row; its height follows the screen ([CARDS_START]).
 *  - The burger button's menu (Bosses, Monsters, Deadman, Clues) and the frame (steelborder 228) are shared.
 *
 * The drops and the cards are drawn by our own clientscripts ([scripts]) from what the server sends; every id comes from [layout], so the
 * server (gg.rsmod.plugins.content.quests.tab.DropViewer) reads them here by name. The older window 1176 stays as it was.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.DropViewerInterfaceTool [--apply]` (servers stopped; both caches, one transaction;
 * a re-run with everything in place writes nothing).
 */
object DropViewerInterfaceTool {
    const val INTERFACE_ID = 1292

    /** OSRS sprites no earlier import brought. */
    val OSRS_SPRITES = listOf(2421, 1439, 3390, 3391, 3392, 1123, 1124, 1125, 2289, 2290, 2564, 2565, 2566, 2567, 2568, 2569)
        .withIndex().associate { (i, osrs) -> osrs to 18228 + i }
    private const val FIRST_ART = 18244

    /** data/art/drop-viewer: the cards (OSRS pieces 929-936 on 1040, under the mouse 921-928 on 897), the bar's lines, the bosses' photos. */
    private const val ART_DIR = "art/drop-viewer"
    private val PLAIN_ART = listOf("card.png", "card_over.png", "card_plain.png", "card_over_plain.png", "bar.png")

    /** Read by the running server too, so it lives in data/cfg: a release carries cfg to the VPS, not data/art (owner 23-12: the window did not open live). */
    const val PHOTO_LIST = "cfg/drop-viewer/photos.tsv"

    private fun photoRows(): List<Pair<String, String>> =
        File(RspsPaths.data(PHOTO_LIST)).readLines().filter { it.isNotBlank() }.map { it.split('\t') }.map { it[0] to it[1].trim() }

    /** File name -> sprite id, in a fixed order: the window's own pictures, then the photos in the order of photos.tsv. */
    val ART: Map<String, Int> by lazy { (PLAIN_ART + photoRows().map { it.second }).withIndex().associate { (i, n) -> n to FIRST_ART + i } }

    /** Boss name (lower case) -> its photo's sprite. */
    val PHOTOS: Map<String, Int> by lazy { photoRows().associate { (name, file) -> name.lowercase() to ART.getValue(file) } }

    // clientscripts
    const val CARDS_START = 5471
    const val CARD = 5472
    private const val SET_GRAPHIC = 5473
    const val ROWS_START = 5474
    const val ROW = 5475
    const val HEADING = 5476
    private const val TIP_SCRIPT = 5477
    const val ROWS_END = 5478
    const val MAP_ZOOM = 5479
    const val PAGE_START = 5480
    const val CARDS_HEIGHT = 5481

    const val PAGE_HEIGHT = 314
    /** Children of one card / one drop row (the server turns a clicked child into its card with this). */
    const val CARD_STRIDE = 7
    const val ROW_STRIDE = 5
    const val HEADING_STRIDE = 2
    const val ROW_H = 26
    const val HEADING_H = 18
    const val CARD_W = 145
    const val CARD_H = 88
    const val CARD_GAP = 5
    /** The bar's inside (four parts). */
    const val CARD_BAR_W = 129
    const val AMOUNT_RIGHT = 197
    const val MENU = 4

    private const val ORANGE = 0xff981f
    private const val WHITE = 0xffffff
    private const val BUTTON = 0xdfdfdf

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
                    name: String? = null, hidden: Boolean = false, flipH: Boolean = false, opacity: Int = 0): Int {
            val id = out.size
            out += C(id, 5, x, y, w, h, parent, wm, hm, xm, ym, hidden, sprite = local, tiling = tiling, flipH = flipH, opacity = opacity)
            return named(name, id)
        }
        fun rect(x: Int, y: Int, w: Int, h: Int, parent: Int, colour: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0, ym: Int = 0, filled: Boolean = false,
                 opacity: Int = 0, name: String? = null, hidden: Boolean = false): Int {
            val id = out.size
            out += C(id, 3, x, y, w, h, parent, wm, hm, xm, ym, hidden, colour = colour, filled = filled, opacity = opacity)
            return named(name, id)
        }
        fun text(name: String?, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, text: String, colour: Int, wm: Int = 0, hm: Int = 0, xm: Int = 0,
                 ym: Int = 0, alignX: Int = 1, alignY: Int = 1, lineHeight: Int = 0, hidden: Boolean = false, over: List<Int> = emptyList(), leave: List<Int> = emptyList()): Int {
            val id = out.size
            out += C(id, 4, x, y, w, h, parent, wm, hm, xm, ym, hidden, font = font, text = text, lineHeight = lineHeight, alignX = alignX, alignY = alignY,
                shadow = true, colour = colour, mouseOver = over, mouseLeave = leave)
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
        fun button(name: String, x: Int, y: Int, w: Int, h: Int, parent: Int, op: String, xm: Int = 0): Int {
            val id = out.size
            layer(name, x, y, w, h, parent, xm = xm, op = op, over = swap(id + 1, id + 11), leave = swap(id + 11, id + 1))
            layer(null, 0, 0, 0, 0, id, 1, 1)
            stone(id + 1, 1040, 929)
            layer(null, 0, 0, 0, 0, id, 1, 1, hidden = true)
            stone(id + 11, 897, 921)
            return id
        }
        val root = layer("ROOT", 0, 0, 0, 0, -1, 1, 1)
        val window = layer("WINDOW", 0, 0, 480, PAGE_HEIGHT, root, xm = 1, ym = 1, noClickThrough = true)
        // OSRS [proc,steelborder] 228
        graphic(1, 1, 2, 2, window, sprite(297), 1, 1, tiling = true)
        text("TITLE", 0, 6, 12, 24, window, fonts.b12, "Drop Viewer", ORANGE, wm = 1, xm = 1)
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

        // ---- the entry page (OSRS 713)
        val page = layer("PAGE", 0, 0, 0, 0, window, 1, 1)
        val bar = layer("BAR", 0, 39, 18, 33, page, wm = 1, xm = 1)
        rect(1, 1, 2, 29, bar, 0x474745, wm = 1)
        graphic(2, 2, 4, 27, bar, sprite(3392), wm = 1, tiling = true)
        graphic(2, 2, 0, 27, bar, sprite(3391), tiling = true, name = "BAR_FILL")
        text("BAR_TEXT", 0, 0, 0, 31, bar, fonts.p12, "Collection Log", WHITE, wm = 1)
        rect(0, 0, 0, 31, bar, 0x0e0e0c, wm = 1)
        text("NAME", 10, 75, 280, 20, page, fonts.b12, "", ORANGE, alignX = 0)
        val log = button("LOG", 310, 75, 50, 25, page, "Collection Log")
        graphic(0, 0, 18, 18, log, sprite(3390), xm = 1, ym = 1)
        val map = button("MAP", 365, 75, 50, 25, page, "Show on map")
        graphic(0, 0, 22, 22, map, sprite(1439), xm = 1, ym = 1)
        val wiki = button("WIKI", 420, 75, 50, 25, page, "Wiki")
        graphic(0, 0, 40, 14, wiki, sprite(2421), xm = 1, ym = 1)
        for ((i, tab) in listOf("Drops", "Overview").withIndex()) {
            val t = out.size
            layer("TAB$i", 11 + 98 * i, 99, 98, 21, page, op = tab, over = swap(t + 1, t + 5), leave = swap(t + 5, t + 1))
            // normal, mouse-over, selected (drawn last, so it covers the other two)
            for ((look, s) in listOf(2566, 2568, 2564).withIndex()) {
                val l = layer(if (look == 2) "TAB${i}_ON" else null, 0, 0, 0, 0, t, 1, 1, hidden = look != 0)
                graphic(0, 0, 20, 21, l, sprite(s))
                graphic(0, 0, 40, 21, l, sprite(s + 1), wm = 1, xm = 1, tiling = true)
                graphic(0, 0, 20, 21, l, sprite(s), xm = 2, flipH = true)
            }
            text(null, 0, 1, 0, 19, t, fonts.p12, tab, ORANGE, wm = 1)
        }
        val body = layer("BODY", 10, 118, 290, 187, page)
        rect(0, 0, 0, 0, body, 0x303030, 1, 1)
        rect(1, 1, 2, 2, body, 0x5d5848, 1, 1)
        val rows = layer("ROWS", 2, 2, 270, 183, body)
        layer("ROWS_SCROLLBAR", 2, 2, 16, 183, body, xm = 2, scrollbarFor = rows)
        text("EMPTY", 2, 2, 270, 60, body, fonts.p12, "", ORANGE, hidden = true)
        text("OVERVIEW", 10, 8, 20, 171, body, fonts.p12, "", ORANGE, wm = 1, alignX = 0, alignY = 0, lineHeight = 15, hidden = true)
        val image = layer("IMAGE", 10, 105, 160, 110, page, xm = 2)
        graphic(0, 0, 4, 4, image, sprite(1040), 1, 1, 1, 1, tiling = true, opacity = 40)
        rect(0, 0, 0, 0, image, 0x303030, 1, 1)
        rect(1, 1, 2, 2, image, 0x5d5848, 1, 1)
        val model = out.size
        out += C(model, 6, 4, 4, 152, 102, image, 0, 0, 0, 0, false, zoom = 2000)
        named("MODEL", model)
        val stats = layer("STATS", 10, 9, 160, 91, page, xm = 2, ym = 2)
        text("STAT1", 0, 12, 0, 20, stats, fonts.p12, "", ORANGE, wm = 1)
        text("STAT2", 0, 32, 0, 20, stats, fonts.p12, "", ORANGE, wm = 1)
        val back = button("BACK", 0, 64, 74, 25, stats, "View list", xm = 1)
        text("BACK_TEXT", 0, 0, 0, 0, back, fonts.p11, "Boss list", BUTTON, 1, 1)
        val tip = layer("TIP", 0, 0, 10, 18, page, hidden = true)
        rect(0, 0, 0, 0, tip, 0x382f26, 1, 1, filled = true)
        rect(0, 0, 0, 0, tip, 0x14100c, 1, 1)
        text("TIP_TEXT", 0, 0, 0, 0, tip, fonts.p12, "", WHITE, 1, 1, lineHeight = 14)

        // ---- the list page (OSRS 716)
        val list = layer("LIST", 0, 0, 0, 0, window, 1, 1, hidden = true)
        val search = layer("SEARCH", 0, 35, 10, 30, list, wm = 1, xm = 1)
        text(null, 0, 0, 85, 0, search, fonts.p12, "Search:", ORANGE, hm = 1)
        val box = layer("SEARCH_HIT", 80, 1, 88, 28, search, wm = 1, op = "Search")
        // Stretched, not tiled: the pieces are 20 high, this field is 28, and tiled a second field began under the first (SPELER-20261229-5).
        graphic(0, 0, 8, 0, box, sprite(1124), 1, 1, 1, 1)
        graphic(0, 0, 4, 0, box, sprite(1123), hm = 1)
        graphic(0, 0, 4, 0, box, sprite(1125), hm = 1, xm = 2)
        rect(0, 0, 0, 0, box, 0x000000, 1, 1, opacity = 255, name = "SEARCH_ON", hidden = true)
        text("SEARCH_TEXT", 6, 0, 30, 0, box, fonts.p12, "*", ORANGE, 1, 1, alignX = 0)
        val clear = layer("SEARCH_CLEAR", 12, 1, 20, 28, search, xm = 2, op = "Clear")
        text(null, 0, 0, 0, 0, clear, fonts.p12, "x", ORANGE, 1, 1)
        graphic(0, 61, 10, 36, list, sprite(2546), wm = 1, xm = 1, tiling = true)
        val cards = layer("CARDS", 5, 82, 26, 88, list, 1, 1)
        layer("CARDS_SCROLLBAR", 6, 82, 16, 88, list, hm = 1, xm = 2, scrollbarFor = cards)
        text("NONE", 0, 100, 40, 40, list, fonts.p12, "", ORANGE, wm = 1, xm = 1, lineHeight = 15, hidden = true)

        // ---- the menu (OSRS 713:burger; frame 81 x 104, four rows)
        layer("OVERLAY", 0, 0, 0, 0, window, 1, 1, hidden = true, op = "Close menu", noClickThrough = true)
        val menu = layer("MENU", 7, 29, 81, 104, window, hidden = true, noClickThrough = true)
        graphic(0, 0, 0, 0, menu, sprite(1040), 1, 1, tiling = true)
        rect(0, 0, 0, 0, menu, 0x0e0e0c, 1, 1)
        rect(1, 1, 2, 2, menu, 0x5d5848, 1, 1)
        for ((i, name) in listOf("Bosses", "Monsters", "Deadman", "Clues").withIndex()) {
            val row = out.size
            layer("MENU$i", 0, 6 + 23 * i, 12, 23, menu, wm = 1, xm = 1, op = "View", over = listOf(COLOUR, hash(row + 2), WHITE), leave = listOf(COLOUR, hash(row + 2), ORANGE))
            rect(0, 0, 0, 0, row, WHITE, 1, 1, filled = true, opacity = 235, name = "MENU${i}_ON", hidden = true)
            text(null, 0, 0, 0, 0, row, fonts.p12, name, ORANGE, 1, 1)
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
    private const val TYPE_MODEL = 6

    private fun Cs2.pushAll(vararg v: Int) = apply { v.forEach { push(it) } }

    /** CC_CREATE(layer, type, first child + [offset]). */
    private fun Cs2.create(layer: Int, type: Int, offset: Int) = push(hash(layer)).push(type).load(0).push(offset).op(4000).op(150)

    private fun Cs2.size(w: Int, h: Int, wm: Int = 0, hm: Int = 0) = pushAll(w, h, wm, hm).op(1001)

    /** CC_SETPOSITION(local [xLocal] (or 0) + [x], local [yLocal] + [y]). */
    private fun Cs2.at(xLocal: Int, x: Int, yLocal: Int, y: Int, xm: Int = 0) = apply {
        if (xLocal >= 0) load(xLocal).push(x).op(4000) else push(x)
        load(yLocal).push(y).op(4000).push(xm).push(0).op(1000)
    }

    private fun Cs2.setHidden(comp: Int, hidden: Boolean) = push(if (hidden) 1 else 0).push(hash(comp)).op(2003)

    fun scripts(l: Layout, fonts: LootKeyInterfaceImportTool.Fonts): Map<Int, ByteArray> {
        val scroll = DeathsOfficeInterfaceImportTool.SCROLL_SCRIPT
        val window = l.id("WINDOW")
        val cards = l.id("CARDS")
        val rows = l.id("ROWS")
        val tip = l.id("TIP")
        val out = LinkedHashMap<Int, ByteArray>()
        // (content height): OSRS 4843's window height for the list: min(700, screen - 8, max(314, content + 92)).
        out[CARDS_HEIGHT] = Cs2()
            .push(480)
            .push(700).push(hash(l.id("ROOT"))).op(2503).push(8).op(4001).op(4016)
            .push(PAGE_HEIGHT).load(0).push(92).op(4000).op(4017).op(4016)
            .push(0).push(0).push(hash(window)).op(2001)
            .ret().encode(1, 1)
        // (content height): the list empty and at the top.
        out[CARDS_START] = Cs2()
            .push(hash(cards)).op(152)
            .push(0).push(0).push(hash(cards)).op(2100)
            .push(hash(cards)).push(hash(l.id("CARDS_SCROLLBAR"))).load(0).gosub(scroll)
            .ret().encode(1, 1)
        // 0 first, 1 x, 2 y, 3 look, 4 look under the mouse, 5 picture kind (0 sprite, 1 npc, 2 item, 3 model), 6 its id, 7 zoom, 8 x angle, 9 y angle,
        // 10 animation, 11 count colour, 12 green width (0: no bar at all), 13 name font; strings 0 name, 1 level, 2 count, 3 the whole name.
        out[CARD] = Cs2()
            .create(cards, TYPE_GRAPHIC, 0).size(CARD_W, CARD_H).at(1, 0, 2, 0).load(3).op(1105)
            .push(1).str("View").op(1300).str("<col=ff9040>").op(PUSH_STRING, 3).op(37, 2).op(1305)
            .push(SET_GRAPHIC).push(EVENT_COM).push(EVENT_COMSUBID).load(4).str("iii").op(1403)
            .push(SET_GRAPHIC).push(EVENT_COM).push(EVENT_COMSUBID).load(3).str("iii").op(1404)
            .load(5).push(0).jump(8, "sprite")
            .load(5).push(2).jump(8, "item")
            .create(cards, TYPE_MODEL, 1).size(56, 42).at(1, 8, 2, 29)
            .load(5).push(3).jump(8, "model")
            .load(6).op(1203).goto("angle")
            .label("model").load(6).op(1108)
            .label("angle").push(0).push(0).load(8).load(9).push(0).load(7).op(1109)
            .load(10).op(1110).goto("texts")
            .label("item").create(cards, TYPE_GRAPHIC, 1).size(36, 32).at(1, 18, 2, 34).load(6).push(1).op(1205).goto("texts")
            .label("sprite").create(cards, TYPE_GRAPHIC, 1).size(56, 42).at(1, 8, 2, 29).load(6).op(1105)
            .label("texts")
            .create(cards, TYPE_TEXT, 2).size(CARD_W - 6, 24).at(1, 3, 2, 6).op(PUSH_STRING, 0).op(1112).load(13).op(1113).push(ORANGE).op(1101)
            .pushAll(1, 1, 0).op(1114).push(1).op(1115)
            .create(cards, TYPE_TEXT, 3).size(76, 16).at(1, 63, 2, 34).op(PUSH_STRING, 1).op(1112).push(fonts.p12).op(1113).push(ORANGE).op(1101)
            .pushAll(1, 1, 0).op(1114).push(1).op(1115)
            // An item card (search): room for its name on two lines.
            .load(5).push(2).jump(7, "level").size(76, 32).at(1, 63, 2, 25).label("level")
            .create(cards, TYPE_TEXT, 4).size(76, 16).at(1, 63, 2, 50).op(PUSH_STRING, 2).op(1112).push(fonts.p12).op(1113).load(11).op(1101)
            .pushAll(1, 1, 0).op(1114).push(1).op(1115)
            .load(5).push(2).jump(7, "count").at(1, 63, 2, 57).label("count")
            .create(cards, TYPE_RECT, 5).load(12).pushAll(5, 0, 0).op(1001).at(1, 8, 2, 71).push(0x10be10).op(1101).push(1).op(1102)
            .create(cards, TYPE_GRAPHIC, 6).size(CARD_BAR_W, 6).at(1, 8, 2, 71).push(ART.getValue("bar.png")).op(1105)
            .load(3).push(ART.getValue("card.png")).jump(8, "bar").push(1).op(1003)
            .label("bar").ret().encode(14, 14, 4)
        // (component, child, sprite)
        out[SET_GRAPHIC] = Cs2().load(0).load(1).op(200).push(1).jump(7, "end").load(2).op(1105).label("end").ret().encode(3, 3)
        // (): an empty table, the mouse-over text away.
        out[ROWS_START] = Cs2().push(hash(rows)).op(152).setHidden(tip, true).ret().encode(0, 0)
        // 0 first, 1 y, 2 lighter stripe (transparency), 3 item, 4 indent, 5 name font, 6 name line height, 7 chance colour, 8 / 9 size of the
        // mouse-over text (0: none), 10 amount; strings 0 name, 1 amount, 2 chance, 3 mouse-over text.
        out[ROW] = Cs2()
            .create(rows, TYPE_RECT, 0).size(270, ROW_H).at(-1, 0, 1, 0).push(WHITE).op(1101).push(1).op(1102).load(2).op(1103)
            .load(8).push(0).jump(8, "item")
            .push(TIP_SCRIPT).load(1).load(8).load(9).op(PUSH_STRING, 3).str("iiis").op(1412)
            .push(TIP_SCRIPT).load(1).push(0).push(0).op(PUSH_STRING, 3).str("iiis").op(1404)
            .label("item")
            .create(rows, TYPE_GRAPHIC, 1).size(27, 24).at(4, 2, 1, 1).load(3).load(10).op(1205)
            .create(rows, TYPE_TEXT, 2).size(260, ROW_H).at(4, 33, 1, 0).op(PUSH_STRING, 0).op(1112).load(5).op(1113).push(ORANGE).op(1101)
            .push(0).push(1).load(6).op(1114).push(1).op(1115)
            .create(rows, TYPE_TEXT, 3).size(100, ROW_H).at(-1, AMOUNT_RIGHT - 100, 1, 0).op(PUSH_STRING, 1).op(1112).push(fonts.p12).op(1113).push(WHITE).op(1101)
            .pushAll(2, 1, 0).op(1114).push(1).op(1115)
            .create(rows, TYPE_TEXT, 4).size(64, ROW_H).at(-1, 197, 1, 0).op(PUSH_STRING, 2).op(1112).push(fonts.p12).op(1113).load(7).op(1101)
            .pushAll(2, 1, 0).op(1114).push(1).op(1115)
            .ret().encode(11, 11, 4)
        // (first, y | title)
        out[HEADING] = Cs2()
            .create(rows, TYPE_RECT, 0).size(270, HEADING_H - 1).at(-1, 0, 1, 0).push(0x14100c).op(1101).push(1).op(1102).push(140).op(1103)
            .create(rows, TYPE_TEXT, 1).size(260, HEADING_H - 1).at(-1, 5, 1, 0).op(PUSH_STRING, 0).op(1112).push(fonts.b12).op(1113).push(ORANGE).op(1101)
            .pushAll(0, 1, 0).op(1114).push(1).op(1115)
            .ret().encode(2, 2, 1)
        // (row y, width, height | text): right under the row, over it when there is no room below. 3 = the y in the page.
        out[TIP_SCRIPT] = Cs2()
            .load(1).push(0).jump(7, "show").setHidden(tip, true).ret()
            .label("show")
            .load(0).push(hash(rows)).op(2601).op(4001).push(120 + ROW_H).op(4000).store(3)
            .load(3).load(2).op(4000).push(PAGE_HEIGHT - 10).jump(31, "place")
            .load(3).push(ROW_H).op(4001).load(2).op(4001).store(3)
            .label("place")
            .push(280).load(1).op(4001).push(10).op(4017).load(3).push(0).push(0).push(hash(tip)).op(2000)
            .load(1).load(2).push(0).push(0).push(hash(tip)).op(2001)
            .op(PUSH_STRING, 0).push(hash(l.id("TIP_TEXT"))).op(2112)
            .setHidden(tip, false)
            .ret().encode(3, 4, 1)
        // (content height)
        out[ROWS_END] = Cs2()
            .push(0).push(0).push(hash(rows)).op(2100)
            .push(hash(rows)).push(hash(l.id("ROWS_SCROLLBAR"))).load(0).gosub(scroll)
            .ret().encode(1, 1)
        // (percentage)
        out[MAP_ZOOM] = Cs2().load(0).op(5200).ret().encode(1, 1)
        // (): the entry page's own height.
        out[PAGE_START] = Cs2().push(480).push(PAGE_HEIGHT).push(0).push(0).push(hash(window)).op(2001).ret().encode(0, 0)
        return out
    }

    private fun spriteMap(): (Int) -> Int {
        val earlier = File(RspsPaths.data("cfg/osrsui/interfaces.tsv")).readLines().map { it.split('\t') }
            .filter { it[0] == "sprite" }.associate { it[1].toInt() to it[2].trim().toInt() }
        return { osrs -> OSRS_SPRITES[osrs] ?: earlier[osrs] ?: error("OSRS sprite $osrs has no local id") }
    }

    fun mutations(library: CacheLibrary, source: ModernCacheReader): List<CacheMutation> {
        val interfaces = BottomTabRowTool.INDEX_INTERFACES
        val sprites = BottomTabRowTool.INDEX_SPRITES
        val scripts = BottomTabRowTool.INDEX_SCRIPTS
        val out = ArrayList<CacheMutation>()
        fun sha(b: ByteArray?) = b?.let { CacheItemProbeTool.sha1(it) }
        /** [ours]: the id is already this window's own (a second version of a card or script), else it must be free. */
        val have = library.index(interfaces).archive(INTERFACE_ID)?.fileIds()?.toList().orEmpty()
        val ours = have.isNotEmpty()
        fun put(index: Int, id: Int, bytes: ByteArray, label: String) {
            val now = library.data(index, id, 0)
            if (now != null && now.contentEquals(bytes)) return
            check(now == null || ours) { "$label: $index:$id is already something else" }
            out += CacheMutation(index, id, 0, bytes, label, expectedCurrentSha1 = sha(now))
        }
        OSRS_SPRITES.forEach { (osrs, id) -> put(sprites, id, source.file(sprites, osrs, 0) ?: error("OSRS sprite $osrs missing"), "sprite osrs:$osrs") }
        ART.forEach { (name, id) -> put(sprites, id, StoreArtTool.encode(ImageIO.read(File(RspsPaths.data("$ART_DIR/$name")))), "sprite $name") }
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
            println("NOTHING TO DO: Drop Viewer v7 is already in place")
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
