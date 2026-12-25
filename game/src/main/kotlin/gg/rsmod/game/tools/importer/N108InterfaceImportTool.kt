package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File
import javax.imageio.ImageIO

/**
 * The night job of 2026-10-24 (owner approved designs `screens\team\N110\GOEDGEKEURD\01-06`, spec
 * `team\dossiers\NACHTOPDRACHT-DROPVIEWER-QUESTTAB-2026-10-24.txt`): the Drop Viewer (N108 + A37), the Collection Log (N104), the
 * quest tab with four tabs (N103 Quests, N109 Deadman, N104 Deadman Tasks, Drops & Collection Log) and the Deadman Tasks window.
 *
 * Every background piece is the design's own CSS drawn by Chrome at 1x (`work\n108-art\gen.py` -> `data\art\n108\*.png`), imported as
 * 667 sprites from [SPRITE_BASE] in the order of `manifest.json` (sorted by name); the server reads the same order from that
 * manifest ([spriteId]). Text is drawn by the game (p11 / p12 / b12, the fonts the designs' RuneLite TTFs copy). The geometry below
 * is the designs' pixel positions: windows 500 x 322 (fixed-mode main screen), the quest tab pane 190 x 261 with its panel box
 * 184 x 238 at (3, 22) - the HTML pane minus its 1 px border (owner 18-12: 5 px less empty space above the tabs).
 *
 * Interfaces (the server fills and moves everything):
 *  - [CONTAINER] 1171 the tab row and the panel box; [QUESTS] 1173, [DEADMAN] 1172, [TASKS] 1174, [DROPS_LOG] 1182 the four panels;
 *  - [VIEWER] 1176 the Drop Viewer, [LOG] 1183 the Collection Log, [TASK_WINDOW] 1184 the Deadman Tasks window.
 *  - [INFO] 1175 the Deadman Info window (N274, owner design 2026-10-24 GOEDGEKEURD screens\team\INFO\info-v1.png): subjects
 *    with icons in three groups on the left, per subject a page with its big icon, name, tag line, fact rows (or a table), a few
 *    lines of text and what is live now at the bottom (with "Show on map"). It replaces the text-only window
 *    [QuestTabInterfaceImportTool] built.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.N108InterfaceImportTool [--apply]` - both caches, one transaction.
 */
object N108InterfaceImportTool {
    const val CONTAINER = 1171
    const val DEADMAN = 1172
    const val QUESTS = 1173
    const val TASKS = 1174
    const val INFO = 1175
    const val VIEWER = 1176
    const val DROPS_LOG = 1182
    const val LOG = 1183
    const val TASK_WINDOW = 1184

    /** DMM-TAB: the Combat Brackets window (Bracket Info button). */
    const val DIARIES = 1242 // DIARIES-OSRS D2: the Achievement Diaries panel (free-id probe 27-11: 1242..1249 free)
    const val BRACKETS = 1240 // 1186-1239 already in the cache (ToA/CoX/DMM2/clue ports); 1240 = first free (census 20-11)

    /** First sprite id of this import (probe 2026-10-24: highest sprite group 8518 in both caches). */
    const val SPRITE_BASE = 8600

    val ART_DIR = RspsPaths.data("art/n108")

    /** Sprite names in id order (manifest.json, sorted). */
    val SPRITES: List<String> by lazy { manifest().keys.sorted() }

    fun manifest(dir: String = ART_DIR): Map<String, IntArray> {
        val text = File("$dir/manifest.json").readText()
        val out = LinkedHashMap<String, IntArray>()
        Regex("\"([a-z0-9_]+)\":\\s*\\[(\\d+),\\s*(\\d+)\\]").findAll(text).forEach { m ->
            out[m.groupValues[1]] = intArrayOf(m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        return out
    }

    /**
     * DIARIES-OSRS D2: art outside the full 8600..8764 range (N645: 8765.. is Ruinous Powers) - fixed ids from the free-id probe of
     * 27-11 (9216..9227 free in both caches), the png in data/art/n108-extra. The green gem of the Achievement Diaries tab.
     * zz_ad_bg (SPELER-20261224-39): the Quest List frame, 54 px longer, behind the Achievement Diaries list; 18411 = the first id
     * after CharacterSummaryTabCacheTool's own sprites (free in the cache on 25-12).
     */
    val EXTRA_SPRITES = mapOf("qt_ic_diary" to 9220, "zz_ad_bg" to 18411)
    val EXTRA_DIR = RspsPaths.data("art/n108-extra")

    fun spriteId(name: String): Int {
        EXTRA_SPRITES[name]?.let { return it }
        val i = SPRITES.indexOf(name)
        require(i >= 0) { "sprite '$name' is not in the N108 art" }
        return SPRITE_BASE + i
    }

    fun size(name: String): IntArray =
        if (name in EXTRA_SPRITES) ImageIO.read(File("$EXTRA_DIR/$name.png")).let { intArrayOf(it.width, it.height) }
        else manifest()[name] ?: error("sprite '$name' is not in the N108 art")

    private const val TYPE_LAYER = 0
    private const val TYPE_RECTANGLE = 3
    private const val TYPE_GRAPHIC = 5
    private const val TYPE_MODEL = 6

    const val ORANGE = 0xFF981F
    const val GOLD = 0xFFCF4A
    const val TXT = 0xECE2CF
    const val GREY = 0x9A9083
    const val WHITE = 0xFFFFFF

    private fun Builder.g(id: Int, x: Int, y: Int, parent: Int, sprite: String, hidden: Boolean = false, ops: List<String> = emptyList(), w: Int = -1, h: Int = -1) {
        val s = size(sprite)
        add(Comp(id, TYPE_GRAPHIC, x, y, if (w > 0) w else s[0], if (h > 0) h else s[1], parent, hidden = hidden, graphic = spriteId(sprite), ops = ops))
    }

    private fun Builder.t(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, colour: Int, text: String = "", alignX: Int = 0, alignY: Int = 1, hidden: Boolean = false, lineHeight: Int = 0) =
        text(id, x, y, w, h, parent, font, text, colour = colour, alignX = alignX, alignY = alignY, hidden = hidden, lineHeight = lineHeight)

    /** Text on parchment (the Wiki table, N279): no drop shadow. */
    private fun Builder.tp(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, colour: Int, text: String = "", alignX: Int = 0, alignY: Int = 1, hidden: Boolean = false, lineHeight: Int = 0) =
        add(Comp(id, 4, x, y, w, h, parent, hidden = hidden, font = font, text = text, colour = colour, alignX = alignX, alignY = alignY, textShadow = false, lineHeight = lineHeight))

    private fun Builder.hit(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, op: String, hidden: Boolean = false) = layer(id, x, y, w, h, parent, hidden = hidden, ops = listOf(op))

    /** A scaled item picture (the 667 client draws an object graphic at the component's size). */
    private fun Builder.obj(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, transparency: Int = 0, ops: List<String> = emptyList()) =
        add(Comp(id, TYPE_GRAPHIC, x, y, w, h, parent, hidden = true, graphic = -1, outline = 0, shadow = 0, transparency = transparency, ops = ops))

    private fun Builder.model(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, zoom: Int) =
        add(Comp(id, TYPE_MODEL, x, y, w, h, parent, hidden = true, model = -1, originX = 0, originY = 0, xan = 0, yan = 0, zan = 0, zoom = zoom))

    /**
     * N314 (owner 2026-10-24): every N108 window's close button is the real OSRS one - OSRS sprite 535 (the stone button with the
     * dark X every OSRS interface uses, 21 x 21), imported as `zk_close` - instead of the grey box with an X the art had.
     */
    private fun closeButton(b: Builder, id: Int) = b.g(id, 472, 4, 1, "zk_close", ops = listOf("Close"))

    private fun Builder.root() = add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))

    private fun Builder.window(height: Int = 322) = add(Comp(1, TYPE_LAYER, 0, 0, 500, height, 0, reposX = 1, reposY = 1))

    // ================================================================== Drop Viewer (dropviewer.html)

    object V {
        const val BG = 2
        const val TITLE = 3
        const val CLOSE = 4
        const val SEARCH_ON = 5
        const val SEARCH_TEXT = 6
        const val SEARCH_CLEAR = 7
        const val SEARCH_HIT = 8
        const val LIST = 9
        const val LIST_SCROLLBAR = 10
        const val MODEL = 11
        const val NAME = 12
        const val STAR_ON = 13
        const val STAR_OFF = 14
        const val SUB = 15
        const val TAG_FIRST = 16 // per tag: box graphic, text
        const val TAGS = 4
        const val MAP = TAG_FIRST + TAGS * 2 // 24
        const val MAP_TEXT = MAP + 1
        const val BRK_A = MAP + 2
        const val BRK_B = MAP + 3
        const val BRK_C = MAP + 4
        /** N279 / N284: the bracket line's skull (the "Combat 138" text that stood here is gone). */
        const val BRK_ICON = MAP + 5
        const val ALWAYS_LABEL = MAP + 6
        const val ALWAYS_FIRST = MAP + 7 // per item: picture, name, note
        const val ALWAYS = 3
        const val HEAD_ITEM = ALWAYS_FIRST + ALWAYS * 3 // 40
        const val HEAD_QTY = HEAD_ITEM + 1
        const val HEAD_YOUR = HEAD_ITEM + 2
        const val HEAD_NORMAL = HEAD_ITEM + 3
        const val ROWS = HEAD_ITEM + 4 // 44: scroll layer
        const val ROWS_SCROLLBAR = ROWS + 1
        const val EMPTY = ROWS + 2
        const val ROW_FIRST = ROWS + 3 // 47
        const val ROW_STRIDE = 8 // bg, your-chance cell, normal cell, name, sub line, qty, your, normal
        const val R_BG = 0
        const val R_CELL = 1
        /** N308: the Normal column's lighter Wiki cell. */
        const val R_NCELL = 2
        const val R_NAME = 3
        /** N312: a second, smaller line under the name ("1 item from the Deadman's Chest"); N317 the tick that stood here is gone. */
        const val R_SUB = 4
        const val R_QTY = 5
        const val R_YOUR = 6
        const val R_NORMAL = 7
        /** Group headings and every drop table's lines (always open, N279) included; DropViewerAudit checks every entry fits. */
        // CLUE has 235 hard-casket source rows. Append capacity without moving any approved component id or geometry.
        private const val ORIGINAL_ROWS = 200
        const val ROW_SLOTS = 300
        const val LIST_FIRST = ROW_FIRST + ORIGINAL_ROWS * ROW_STRIDE
        const val LIST_STRIDE = 9 // bg, arrow, icon, thumb, model, text, sub, view, toggle
        const val L_BG = 0
        const val L_ARROW = 1
        const val L_ICON = 2
        const val L_THUMB = 3
        const val L_MODEL = 4
        const val L_TEXT = 5
        const val L_SUB = 6
        const val L_VIEW = 7
        const val L_TOGGLE = 8
        const val LIST_SLOTS = 140
        /**
         * N310 / N319: the item pictures of the rows, one per row, AFTER every other component so the client draws them over all
         * the rows: the item's own 36 x 32 sprite in its 32 px row, unscaled (owner 17:5x, A).
         */
        const val ITEM_FIRST = LIST_FIRST + LIST_SLOTS * LIST_STRIDE
        private const val EXTRA_ROW_FIRST = ITEM_FIRST + ORIGINAL_ROWS
        private const val EXTRA_ITEM_FIRST = EXTRA_ROW_FIRST + (ROW_SLOTS - ORIGINAL_ROWS) * ROW_STRIDE
        const val COUNT = EXTRA_ITEM_FIRST + ROW_SLOTS - ORIGINAL_ROWS

        // geometry (window pixels)
        const val LIST_X = 8
        const val LIST_Y = 57
        const val LIST_W = 132
        const val LIST_H = 257
        const val ROWS_X = 163
        const val ROWS_Y = 155
        const val ROWS_W = 314
        const val ROWS_H = 159
        /**
         * N310 / N319 (owner 2026-10-24 17:5x, A: "inventory-grootte"): rows 32 px, so every item picture is the item's own 36 x 32
         * sprite, unscaled - as sharp as the inventory (a smaller picture lost detail, more so in Stretched mode).
         */
        const val ROW_H = 32
        /** A group heading's height. */
        const val HEAD_H = 20
        /** An item sprite's own size (the client's object sprites). */
        const val ITEM_W = 36
        const val ITEM_H = 32
        /**
         * Columns inside a row (N309: Qty 46 px between its lines): icon 0-36 | item 36-158 | qty 158-206 | your chance 206-269 |
         * normal 269-314. N319: Your chance (b12) is 62 wide - "1/2,600" and "1/99.9K" did not fit 55; Normal (p11) needs 44.
         */
        const val COL_NAME = 40
        const val COL_QTY = 159
        const val QTY_W = 47
        const val COL_YOUR = 207
        const val YOUR_W = 62
        const val COL_NORMAL = 270
        const val NORMAL_W = 44
        /** The Always bar (32 high for the pictures in their own size) and the column heads under it. */
        const val ALWAYS_Y = 107
        const val ALWAYS_H = 32
        const val THEAD_Y = 139
        const val NAME_X = 261
        const val TAGS_Y = 66

        fun row(i: Int) = if (i < ORIGINAL_ROWS) ROW_FIRST + i * ROW_STRIDE else EXTRA_ROW_FIRST + (i - ORIGINAL_ROWS) * ROW_STRIDE

        fun slot(i: Int) = LIST_FIRST + i * LIST_STRIDE

        fun item(i: Int) = if (i < ORIGINAL_ROWS) ITEM_FIRST + i else EXTRA_ITEM_FIRST + i - ORIGINAL_ROWS
    }

    fun viewer(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.root()
        b.window()
        b.g(V.BG, 0, 0, 1, "dv_bg")
        b.t(V.TITLE, 0, 4, 500, 18, 1, fonts.b12, ORANGE, "Drop Viewer", alignX = 1)
        closeButton(b, V.CLOSE)
        b.g(V.SEARCH_ON, 7, 30, 1, "dv_search_on", hidden = true)
        b.t(V.SEARCH_TEXT, 28, 30, 116, 22, 1, fonts.p11, 0xC8BBA6, "Search monster or item")
        b.t(V.SEARCH_CLEAR, 144, 30, 12, 22, 1, fonts.p11, 0x8F8473, "x", alignX = 1, hidden = true)
        b.hit(V.SEARCH_HIT, 7, 30, 135, 22, 1, "Search")
        b.layer(V.LIST, V.LIST_X, V.LIST_Y, V.LIST_W, V.LIST_H, 1)
        b.scrollbarFor(V.LIST_SCROLLBAR, V.LIST_X + V.LIST_W, V.LIST_Y, V.LIST_H, 1, VIEWER, V.LIST)
        b.model(V.MODEL, 163, 31, 90, 70, 1, 1200)
        b.t(V.NAME, V.NAME_X, 29, 150, 16, 1, fonts.b12, ORANGE)
        b.g(V.STAR_ON, 381, 30, 1, "star_gold", hidden = true, ops = listOf("Remove from favourites"))
        b.g(V.STAR_OFF, 381, 30, 1, "star_dim", hidden = true, ops = listOf("Add to favourites"))
        b.t(V.SUB, V.NAME_X, 46, 232, 16, 1, fonts.p11, TXT)
        for (i in 0 until V.TAGS) {
            b.g(V.TAG_FIRST + i * 2, V.NAME_X, V.TAGS_Y, 1, "tag_multi", hidden = true)
            b.t(V.TAG_FIRST + i * 2 + 1, V.NAME_X, V.TAGS_Y, 60, 16, 1, fonts.p11, WHITE, hidden = true)
        }
        // N314: the button is its own sprite, hidden (not greyed) where the entry has no place.
        b.g(V.MAP, 408, 30, 1, "zk_mapbtn", hidden = true, ops = listOf("Show on map"))
        b.t(V.MAP_TEXT, 420, 30, 72, 18, 1, fonts.p11, ORANGE, "Show on map", alignX = 1, hidden = true)
        // N279 design B5: the bracket as gold text in the head under the labels (skull, "Your bracket", the bracket in bold, the
        // boost); no "Combat 138" (N284).
        b.g(V.BRK_ICON, V.NAME_X, 89, 1, "skull12")
        b.t(V.BRK_A, V.NAME_X + 16, 86, 90, 17, 1, fonts.p11, 0xFFD75E, "Your bracket")
        b.t(V.BRK_B, V.NAME_X + 90, 86, 40, 17, 1, fonts.b12, WHITE)
        b.t(V.BRK_C, V.NAME_X + 120, 86, 150, 17, 1, fonts.p11, 0xFFD75E)
        // The Wiki table (parchment, no text shadow): the Always bar, the column heads, the rows.
        b.tp(V.ALWAYS_LABEL, 169, V.ALWAYS_Y, 60, V.ALWAYS_H, 1, fonts.p11, 0x2A1D0E, "Always:")
        for (i in 0 until V.ALWAYS) {
            val base = V.ALWAYS_FIRST + i * 3
            b.obj(base, 211, V.ALWAYS_Y + (V.ALWAYS_H - V.ITEM_H) / 2, V.ITEM_W, V.ITEM_H, 1)
            b.tp(base + 1, 246, V.ALWAYS_Y, 120, V.ALWAYS_H, 1, fonts.p12, 0x4A2508, hidden = true)
            b.tp(base + 2, 246, V.ALWAYS_Y, 140, V.ALWAYS_H, 1, fonts.p11, 0x5E4E38, hidden = true)
        }
        b.tp(V.HEAD_ITEM, V.ROWS_X + V.COL_NAME, V.THEAD_Y, 100, 15, 1, fonts.p11, 0x000000, "Item")
        b.tp(V.HEAD_QTY, V.ROWS_X + V.COL_QTY, V.THEAD_Y, V.QTY_W, 15, 1, fonts.p11, 0x000000, "Qty", alignX = 1)
        b.tp(V.HEAD_YOUR, V.ROWS_X + V.COL_YOUR, V.THEAD_Y, V.YOUR_W, 15, 1, fonts.p11, 0x000000, "Your chance", alignX = 1)
        b.tp(V.HEAD_NORMAL, V.ROWS_X + V.COL_NORMAL, V.THEAD_Y, V.NORMAL_W, 15, 1, fonts.p11, 0x000000, "Normal", alignX = 1)
        b.layer(V.ROWS, V.ROWS_X, V.ROWS_Y, V.ROWS_W, V.ROWS_H, 1)
        b.scrollbarFor(V.ROWS_SCROLLBAR, V.ROWS_X + V.ROWS_W, V.ROWS_Y, V.ROWS_H, 1, VIEWER, V.ROWS)
        b.tp(V.EMPTY, 0, 0, V.ROWS_W, 60, V.ROWS, fonts.p12, 0x3A2C1C, alignX = 1, hidden = true)
        for (r in 0 until V.ROW_SLOTS) {
            val base = V.row(r)
            val y = r * V.ROW_H
            b.g(base + V.R_BG, 0, y, V.ROWS, "dv_row_even", hidden = true)
            b.g(base + V.R_CELL, V.COL_YOUR, y + 1, V.ROWS, "zj_c_common", hidden = true)
            b.g(base + V.R_NCELL, V.COL_NORMAL, y + 1, V.ROWS, "zk_n_common", hidden = true)
            b.tp(base + V.R_NAME, V.COL_NAME, y, 168, V.ROW_H, V.ROWS, fonts.p12, 0x4A2508, hidden = true)
            b.tp(base + V.R_SUB, V.COL_NAME, y + 17, 168, 12, V.ROWS, fonts.p11, 0x5E4E38, hidden = true)
            b.tp(base + V.R_QTY, V.COL_QTY, y, V.QTY_W, V.ROW_H, V.ROWS, fonts.p11, 0x000000, alignX = 1, hidden = true, lineHeight = 11)
            b.tp(base + V.R_YOUR, V.COL_YOUR, y, V.YOUR_W, V.ROW_H, V.ROWS, fonts.b12, 0x000000, alignX = 1, hidden = true)
            b.tp(base + V.R_NORMAL, V.COL_NORMAL, y, V.NORMAL_W, V.ROW_H, V.ROWS, fonts.p11, 0x3A2C1C, alignX = 1, hidden = true)
        }
        for (s in 0 until V.LIST_SLOTS) {
            val base = V.slot(s)
            b.g(base + V.L_BG, 0, 0, V.LIST, "dv_grp", hidden = true)
            b.g(base + V.L_ARROW, 5, 6, V.LIST, "ar_open", hidden = true)
            b.g(base + V.L_ICON, 17, 2, V.LIST, "star_gold", hidden = true)
            b.g(base + V.L_THUMB, 4, 1, V.LIST, "dv_thumb", hidden = true)
            b.model(base + V.L_MODEL, 5, 2, 20, 20, V.LIST, 2000)
            b.t(base + V.L_TEXT, 30, 0, 102, 24, V.LIST, fonts.p11, TXT, hidden = true)
            b.t(base + V.L_SUB, 30, 12, 102, 12, V.LIST, fonts.p11, GREY, hidden = true)
            b.hit(base + V.L_VIEW, 0, 0, V.LIST_W, 24, V.LIST, "View", hidden = true)
            b.hit(base + V.L_TOGGLE, 0, 0, V.LIST_W, 17, V.LIST, "Toggle", hidden = true)
        }
        for (r in 0 until V.ROW_SLOTS) b.obj(V.item(r), 0, r * V.ROW_H + (V.ROW_H - V.ITEM_H) / 2, V.ITEM_W, V.ITEM_H, V.ROWS)
        return b.done(V.COUNT)
    }

    // ================================================================== Collection Log (collection-log.html)

    object C {
        const val BG = 2
        const val TITLE = 3
        const val TOTAL = 4
        const val CLOSE = 5
        const val CAT_FIRST = 6 // per category: on bg, off bg, on text, off text, hit
        const val CAT_STRIDE = 5
        const val CATS = 5
        const val LIST = CAT_FIRST + CATS * CAT_STRIDE // 31
        const val LIST_SCROLLBAR = LIST + 1
        const val NAME = LIST + 2
        const val OBTAINED = LIST + 3
        const val KILLS = LIST + 4
        const val ITEMS = LIST + 5
        const val ITEMS_SCROLLBAR = LIST + 6
        const val EMPTY = LIST + 7
        const val ENTRY_FIRST = LIST + 8 // per entry: sel bg, text, hit
        const val ENTRY_STRIDE = 3
        const val ENTRIES = 50
        const val SLOT_FIRST = ENTRY_FIRST + ENTRIES * ENTRY_STRIDE
        const val SLOT_STRIDE = 3 // got, missing, count
        const val LEGACY_SLOTS = 91
        // The imported hard clue page has 134 rewards (data/cfg/clue/collection-log.json).
        const val SLOTS = 134
        const val COUNT = SLOT_FIRST + SLOTS * SLOT_STRIDE

        val CAT_X = intArrayOf(7, 105, 202, 300, 397)
        val CAT_W = intArrayOf(96, 95, 96, 95, 96)
        const val WINDOW_H = 314
        const val LIST_X = 8
        const val LIST_Y = 50
        const val LIST_W = 142
        const val LIST_H = 256 // INTERFACES-OSRS-GROOTTE 34: window 314 high (was 264 in 322)
        /** N297 design A: the list in p12, 18 px a row. */
        const val ENTRY_H = 18
        const val ITEMS_X = 172
        const val ITEMS_Y = 106
        const val ITEMS_W = 304
        const val ITEMS_H = 200 // INTERFACES-OSRS-GROOTTE 34 (was 208)
        const val COLUMNS = 7
        const val PITCH_X = 42
        const val PITCH_Y = 38

        fun cat(i: Int) = CAT_FIRST + i * CAT_STRIDE

        fun entry(i: Int) = ENTRY_FIRST + i * ENTRY_STRIDE

        fun slot(i: Int) = SLOT_FIRST + i * SLOT_STRIDE
    }

    /** 667 transparency (0 opaque .. 255 invisible) of a missing log item: the design's opacity .32. */
    const val MISSING_TRANSPARENCY = 174

    fun log(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.root()
        // INTERFACES-OSRS-GROOTTE 34 (owner 09-12 15:3x 'Nu op OSRS-hoogte'): OSRS Collection Log 621:0 is 500 x 314 (OpenRS2 2686).
        b.window(C.WINDOW_H)
        b.g(C.BG, 0, 0, 1, "cl_bg")
        b.t(C.TITLE, 0, 4, 500, 18, 1, fonts.b12, ORANGE, "Collection Log", alignX = 1)
        b.t(C.TOTAL, 300, 6, 164, 16, 1, fonts.p11, 0xD9CCB3, alignX = 2)
        closeButton(b, C.CLOSE)
        val names = listOf("Bosses", "Deadman", "Clues", "Minigames", "Other")
        for (i in 0 until C.CATS) {
            val base = C.cat(i)
            val w = C.CAT_W[i]
            b.g(base, C.CAT_X[i], 29, 1, "cl_cat_on_$w", hidden = i != 0)
            b.g(base + 1, C.CAT_X[i], 29, 1, "cl_cat_off_$w", hidden = i == 0)
            b.t(base + 2, C.CAT_X[i], 29, w, 20, 1, fonts.b12, ORANGE, names[i], alignX = 1, hidden = i != 0)
            b.t(base + 3, C.CAT_X[i], 29, w, 20, 1, fonts.p11, 0xA29680, names[i], alignX = 1, hidden = i == 0)
            // OSRS collection_hover_tab (2729) changes the inactive background while the tab is hovered.
            val inactive = (LOG shl 16) or (base + 1)
            b.add(
                Comp(
                    base + 4, TYPE_LAYER, C.CAT_X[i], 29, w, 20, 1,
                    ops = listOf("View"),
                    onMouseOver = listOf(TAB_HOVER_SCRIPT, inactive, spriteId("cl_cat_on_$w")),
                    onMouseLeave = listOf(TAB_HOVER_SCRIPT, inactive, spriteId("cl_cat_off_$w")),
                ),
            )
        }
        b.layer(C.LIST, C.LIST_X, C.LIST_Y, C.LIST_W, C.LIST_H, 1)
        b.scrollbarFor(C.LIST_SCROLLBAR, C.LIST_X + C.LIST_W, C.LIST_Y, C.LIST_H, 1, LOG, C.LIST)
        b.t(C.NAME, 180, 53, 300, 16, 1, fonts.b12, ORANGE)
        b.t(C.OBTAINED, 180, 70, 300, 15, 1, fonts.p11, ORANGE)
        b.t(C.KILLS, 180, 85, 300, 15, 1, fonts.p11, ORANGE)
        b.layer(C.ITEMS, C.ITEMS_X, C.ITEMS_Y, C.ITEMS_W, C.ITEMS_H, 1)
        b.scrollbarFor(C.ITEMS_SCROLLBAR, C.ITEMS_X + C.ITEMS_W, C.ITEMS_Y, C.ITEMS_H, 1, LOG, C.ITEMS)
        b.t(C.EMPTY, 0, 40, C.ITEMS_W, 60, C.ITEMS, fonts.p12, GREY, alignX = 1, hidden = true)
        for (i in 0 until C.ENTRIES) {
            val base = C.entry(i)
            val y = i * C.ENTRY_H
            b.g(base, 0, y, C.LIST, "zj_cl_sel", hidden = true)
            b.t(base + 1, 6, y, C.LIST_W - 6, C.ENTRY_H, C.LIST, fonts.p12, 0xFFB347, hidden = true)
            b.hit(base + 2, 0, y, C.LIST_W, C.ENTRY_H, C.LIST, "View", hidden = true)
        }
        for (i in 0 until C.SLOTS) {
            val base = C.slot(i)
            val x = 8 + (i % C.COLUMNS) * C.PITCH_X
            val y = 8 + (i / C.COLUMNS) * C.PITCH_Y
            b.obj(base, x, y, 36, 32, C.ITEMS, ops = listOf("Inspect"))
            // N297 design A: an item still missing is dimmed to about a third (opacity .32).
            b.obj(base + 1, x, y, 36, 32, C.ITEMS, transparency = MISSING_TRANSPARENCY, ops = listOf("Inspect"))
            b.t(base + 2, x, y - 3, 36, 12, C.ITEMS, fonts.p11, 0xFFFF00, hidden = true)
        }
        return b.done(C.COUNT)
    }

    // ================================================================== Quest tab container (questtab-4-tabs.html)

    /**
     * DMM-TAB-BENDE-1812 (owner 18-12 'correcte formaat correcte centering alles zoveel mogelijk uit de donors'): the four tabs are
     * the OSRS side_journal tabs (Joshua-F osrs-dumps interface/side_journal.if3 + [proc,script2595/2596] +
     * [proc,side_journal_tab_highlight(_reset)]): a 34 x 24 tab, 3 px apart, the 20 x 21 tabs_short pieces at its bottom and an
     * 18 x 18 icon centred 1 px above its bottom. The pieces of one state are one sprite ([DeadmanJournalTabsCacheTool]):
     * unselected = outline 6319/6320 over the black backing 6321 at trans 200, mouse-over = the white backing 6323 instead (script
     * 44 IF_SETGRAPHIC on the unselected graphic, as OSRS side_journal_mouseover_tab), selected = the open outline 6317/6318.
     * The server still shows base + 1 (unselected) or base + 2 (selected).
     */
    object Q {
        const val BG = 1
        const val TAB_FIRST = 2 // per tab: hit layer, off, on, icon
        const val TAB_STRIDE = 4
        const val BOX = TAB_FIRST + 4 * TAB_STRIDE // 18
        const val COUNT = BOX + 1
        /**
         * Owner 18-12 ~21:45 ('de 4 vakjes zijn kleiner gemaakt', OSRS DeadmanApocalypse-Tab.png, 'laten we 4 vakjes behouden'): the
         * four tabs fill the pane as before (46 / 45 / 46 / 45, 2 px apart like the OSRS tabs), 24 high with their bottoms on the box.
         */
        val TAB_X = intArrayOf(1, 49, 96, 144)
        val TAB_W = intArrayOf(46, 45, 46, 45)
        /**
         * Owner 18-12 23:3x (screenshot with a red line: 'daar zit iets teveel lege ruimte tussen'): no empty band above the tabs any
         * more - the tabs start 1 px below the pane top and are exactly the 21 px pieces; the box frame moved up 5 px (pane sprite
         * [DeadmanJournalTabsCacheTool.PANE], the box 5 px taller).
         */
        const val TAB_Y = 1
        const val TAB_H = 21
        /** The tabs_short pieces: 21 high at the tab's bottom. */
        const val PIECE_H = 21
        /** side_journal tab_icon_N: 18 x 18, x abs_centre, y 1 abs_bottom. */
        const val ICON = 18
        fun iconX(w: Int) = (w - ICON) / 2
        const val ICON_Y = TAB_H - ICON - 1
        /** The box (the frame of the pane sprite) right under the tabs, down to the old bottom (260). */
        const val BOX_Y = TAB_Y + TAB_H
        const val BOX_H = 260 - BOX_Y
        /**
         * DIARIES-OSRS D2 (owner 27-11, ontwerp v4): left to right Deadman, Drops & Collection Log, Quests, Achievement Diaries (the
         * green gem); Deadman Tasks moved to the gameframe Tasks tab (1056). N288 design A3: the Deadman tab carries the DMM skull.
         * SUMMARY-TAB-2412 (owner 24-12): the Drops & Collection Log tab is the OSRS Character Summary tab now.
         */
        val TOOLTIPS = listOf("Deadman", "Character Summary", "Quests", "Achievement Diaries")
        /** The 18 x 18 icons: the skull of the Deadman tab icon (OSRS 4815) and a book, both [DeadmanJournalTabsCacheTool]; OSRS 835 / 836. */
        val ICONS = listOf(
            DeadmanJournalTabsCacheTool.SKULL_ICON,
            CharacterSummaryTabCacheTool.TAB_ICON,
            SpellbookTabIconCacheTool.QUESTS_JOURNAL_SPRITE,
            SpellbookTabIconCacheTool.DIARY_SPRITE,
        )

        fun tab(i: Int) = TAB_FIRST + i * TAB_STRIDE

        /**
         * Owner 18-12 23:3x ('ik wil de dmm tab helemaal rechts: Drops en collection log > quest tab > Diary tab > dmm tab'): the place
         * (0 = left) of tab i (Deadman, Drops, Quests, Diaries). The components and their ids stay the same, only x / width move.
         */
        val PLACE = intArrayOf(3, 0, 1, 2)
        fun x(i: Int) = TAB_X[PLACE[i]]
        fun w(i: Int) = TAB_W[PLACE[i]]
    }

    fun container(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.add(Comp(Q.BG, TYPE_GRAPHIC, 0, 0, DeadmanJournalTabsCacheTool.PANE_W, DeadmanJournalTabsCacheTool.PANE_H, 0, graphic = DeadmanJournalTabsCacheTool.PANE))
        val pieceY = Q.TAB_H - Q.PIECE_H
        for (i in 0 until 4) {
            val base = Q.tab(i)
            val w = Q.w(i)
            val off = (CONTAINER shl 16) or (base + 1)
            b.add(
                Comp(
                    base, TYPE_LAYER, Q.x(i), Q.TAB_Y, w, Q.TAB_H, 0,
                    ops = listOf(Q.TOOLTIPS[i]),
                    onMouseOver = listOf(TAB_HOVER_SCRIPT, off, DeadmanJournalTabsCacheTool.tabHover(w)),
                    onMouseLeave = listOf(TAB_HOVER_SCRIPT, off, DeadmanJournalTabsCacheTool.tabOff(w)),
                ),
            )
            b.add(Comp(base + 1, TYPE_GRAPHIC, 0, pieceY, w, Q.PIECE_H, base, graphic = DeadmanJournalTabsCacheTool.tabOff(w)))
            b.add(Comp(base + 2, TYPE_GRAPHIC, 0, pieceY, w, Q.PIECE_H, base, hidden = true, graphic = DeadmanJournalTabsCacheTool.tabOn(w)))
            b.add(Comp(base + 3, TYPE_GRAPHIC, Q.iconX(w), Q.ICON_Y, Q.ICON, Q.ICON, base, graphic = Q.ICONS[i]))
        }
        b.layer(Q.BOX, 3, Q.BOX_Y, 184, Q.BOX_H, 0)
        return b.done(Q.COUNT)
    }

    // ================================================================== 4 Achievement Diaries (DIARIES-OSRS D2, ontwerp v4)

    /**
     * DIARIES-OSRS D2 (owner 27-11, ontwerp v4 'perfect'): the OSRS 'Achievement Diaries' panel behind the green gem - title, a scroll
     * list with one dark stone box per diary (name left, done/total right, the bar in four pieces under it: easy / medium / hard /
     * elite) and the OSRS scrollbar. Each piece is a dark track with a green fill (tier done) and an orange fill (started) that the
     * server shows and sizes. A click on a box opens that diary's journal.
     */
    /**
     * DIARY-LIJST-OSRS (owner 28-11 'akkoord', ontwerp screens/DIARIES-OSRS/mock/diary_lijst_v5.png): every row exactly as the OSRS
     * scripts [clientscript,build_achievement_list] + [proc,setup_diary_entry] (Joshua-F/osrs-dumps) draw it - a 27 px row every
     * 28 px from y 8 with an unfilled 0xff9933 border at transparency 150, a white mouse-over fill at 200, name + done/total in
     * p11 with shadow, the bar = a black 144 x 7 fill at 150 under four black 37 x 7 outlines (step 36) and per tier a 5 px fill
     * the server sizes (1 + done * 34 / total, max 35) and colours (0x37b514 tier done, else 0xD42E00 -> 0xD0B000 by width).
     */
    object DY {
        /** SUMMARY-TAB-2412: 1 = the shared page background (was the title), 2 = the shared title strip (was the line qt_hr). */
        const val BG = 1
        const val TITLE = 2
        const val LIST = 3
        const val SCROLLBAR = 4
        const val ROW_FIRST = 5 // per row: border, hover, name, count, bar, 4 x outline, 4 x fill, hit
        const val ROW_STRIDE = 14
        const val ROWS = 12
        const val COUNT = ROW_FIRST + ROWS * ROW_STRIDE
        // SPELER-20261224-39 (owner: the diaries miss "dezelfde vierkante omlijning" of the quest list): inside the Quest List frame.
        const val LIST_X = 6
        const val LIST_Y = 26
        const val LIST_W = 155
        const val LIST_H = 206
        const val TOP = 8
        const val ROW_H = 28
        const val SEG_W = 35
        const val SEG_H = 5
        const val HOVER = 1
        const val NAME = 2
        const val COUNT_TEXT = 3
        const val FILL = 9
        const val HIT = 13
        const val BORDER_COLOUR = 0xFF9933
        const val ROW_X = 2
        const val ROW_W = LIST_W - 4
        const val BAR_X = (LIST_W - 145) / 2

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE
    }

    fun diaries(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.g(DY.BG, 0, 0, 0, "zz_ad_bg")
        b.pageTitle(DY.TITLE, "Achievement Diaries")
        b.layer(DY.LIST, DY.LIST_X, DY.LIST_Y, DY.LIST_W, DY.LIST_H, 0)
        b.scrollbarFor(DY.SCROLLBAR, DY.LIST_X + DY.LIST_W + 1, DY.LIST_Y, DY.LIST_H, 0, DIARIES, DY.LIST)
        val hoverScript = QuestGuideInterfaceImportTool.HOVER_SCRIPT
        for (i in 0 until DY.ROWS) {
            val base = DY.row(i)
            val y = DY.TOP + i * DY.ROW_H
            val hover = (DIARIES shl 16) or (base + DY.HOVER)
            b.add(Comp(base, TYPE_RECTANGLE, DY.ROW_X, y, DY.ROW_W, 27, DY.LIST, colour = DY.BORDER_COLOUR, transparency = 150))
            b.add(Comp(base + DY.HOVER, TYPE_RECTANGLE, DY.ROW_X + 1, y + 1, DY.ROW_W - 2, 25, DY.LIST, hidden = true, colour = WHITE, filled = true, transparency = 200))
            b.t(base + DY.NAME, DY.ROW_X + 4, y + 1, 110, 15, DY.LIST, fonts.p11, 0xFF0000, alignY = 0)
            b.t(base + DY.COUNT_TEXT, DY.LIST_W - 6 - 50, y + 1, 50, 15, DY.LIST, fonts.p11, 0xFF0000, alignX = 2, alignY = 0)
            b.add(Comp(base + 4, TYPE_RECTANGLE, DY.BAR_X, y + 17, 144, 7, DY.LIST, colour = 0x000000, filled = true, transparency = 150))
            for (k in 0 until 4) b.rect(base + 5 + k, DY.BAR_X + 36 * k, y + 17, 37, 7, DY.LIST, 0x000000)
            for (k in 0 until 4) b.rect(base + DY.FILL + k, DY.BAR_X + 36 * k + 1, y + 18, DY.SEG_W, DY.SEG_H, DY.LIST, 0xD42E00, filled = true, hidden = true)
            b.add(
                Comp(
                    base + DY.HIT, TYPE_LAYER, DY.ROW_X, y, DY.ROW_W, 27, DY.LIST,
                    ops = listOf("Open <col=ff9040>${DIARY_NAMES[i]} Journal</col>"),
                    onMouseOver = listOf(hoverScript, hover, 0, hover, WHITE),
                    onMouseLeave = listOf(hoverScript, hover, 1, hover, WHITE),
                ),
            )
        }
        return b.done(DY.COUNT)
    }

    /** The twelve OSRS diaries in the OSRS list order (enum_595 sorted) - the same list as DiaryUi.ROWS (QuestTabTests). */
    val DIARY_NAMES = listOf(
        "Ardougne", "Desert", "Falador", "Fremennik", "Kandarin", "Karamja", "Kourend & Kebos", "Lumbridge & Draynor", "Morytania",
        "Varrock", "Western Provinces", "Wilderness",
    )

    /**
     * SUMMARY-TAB-2412 (owner 24-12 'bij de 3 osrs tabs volgen ze allemaal het zelfde design de achtergrond t zelfde ... de bovenkant
     * waar stukje ruimte is t zelfde', 'Ja, alle 4 gelijk'): every page of the quest tab (Summary, Quests, Diaries, Deadman) has the
     * same background over the whole box ([PAGE_BG], the colour of the pane and of zz_ql_bg) and the same OSRS title strip - OSRS
     * account_summary_sidepanel 712:1: 20 high, x 3, the page width - 6, b12 0xff981f centred both ways - with the content from y 20.
     */
    const val PAGE_BG = 0x3E3529
    const val PAGE_W = 184
    const val PAGE_H = 238
    const val TITLE_H = 20

    private fun Builder.pageBg(id: Int) = rect(id, 0, 0, PAGE_W, PAGE_H, 0, PAGE_BG, filled = true)

    private fun Builder.pageTitle(id: Int, title: String = "") = t(id, 3, 0, PAGE_W - 6, TITLE_H, 0, fonts.b12, ORANGE, title, alignX = 1, alignY = 1)

    // ---- shared panel header: title (orange bold) left, info right, the line under it

    const val P_TITLE = 1
    const val P_RIGHT = 2
    const val P_HR = 3
    const val P_FIRST = 4

    private fun Builder.panel(title: String) {
        add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        t(P_TITLE, 6, 2, 170, 18, 0, fonts.b12, ORANGE, title)
        t(P_RIGHT, 6, 2, 173, 18, 0, fonts.p11, WHITE, alignX = 2)
        g(P_HR, 5, 21, 0, "qt_hr")
    }

    // ================================================================== 1 Quests

    /**
     * DMM-TAB D3 (owner design 2026-11-20, dmm_tab_definitief.png panels 5-7): the OSRS Quest List - the wiki's list frame (background
     * zz_ql_bg), one text row per bracket header / quest / storyline, "Other Quests" at the bottom, and under the frame
     * "Your bracket / Unlocked / Storylines" beside the filter button.
     */
    object QP {
        const val BG = 1
        const val TITLE = 2
        const val LIST = 3 // scroll layer
        const val SCROLLBAR = 4
        const val ROW_FIRST = 5 // per row: text, hit
        const val ROW_STRIDE = 2
        const val ROWS = 230
        const val BOTTOM_FIRST = ROW_FIRST + ROWS * ROW_STRIDE // 3 lines
        const val FILTER = BOTTOM_FIRST + 3
        /**
         * DMM-TAB-BENDE-1812: the filter button's mouse-over, OSRS questlist_settings_button_init (v2_stone_button_change_in: the
         * _in stone pieces 921-928 on tradebacking_dark 897, cog 2410) as one 48 x 30 sprite over the button zz_ql_bg has at
         * (136, 188); hidden, shown by script 5380 while the mouse is on [FILTER].
         */
        const val COG_HOVER = FILTER + 1
        const val COUNT = COG_HOVER + 1
        /** SUMMARY-TAB-2412: the list frame of zz_ql_bg and everything under it sit 4 px lower (title strip 16 -> 20 px). */
        const val COG_X = 136
        const val COG_Y = 192
        const val LIST_X = 6
        const val LIST_Y = 26
        const val LIST_W = 155
        const val LIST_H = 152
        const val ROW_H = 16

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE
    }

    fun quests(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.g(QP.BG, 0, 0, 0, "zz_ql_bg")
        b.pageTitle(QP.TITLE, "Quest List")
        b.layer(QP.LIST, QP.LIST_X, QP.LIST_Y, QP.LIST_W, QP.LIST_H, 0)
        b.scrollbarFor(QP.SCROLLBAR, 162, QP.LIST_Y, QP.LIST_H, 0, QUESTS, QP.LIST)
        for (i in 0 until QP.ROWS) {
            val base = QP.row(i)
            b.t(base, 4, 4 + i * QP.ROW_H, 150, 16, QP.LIST, fonts.p12, WHITE, alignY = 0, hidden = true)
            b.hit(base + 1, 0, 2 + i * QP.ROW_H, QP.LIST_W, QP.ROW_H, QP.LIST, "View", hidden = true)
        }
        for (k in 0 until 3) b.t(QP.BOTTOM_FIRST + k, 4, 188 + k * 14, 132, 16, 0, fonts.p12, ORANGE, alignY = 0)
        b.add(filterButton())
        b.add(cogHover())
        return b.done(QP.COUNT)
    }

    /** The filter hit layer (136, 191, 48 x 34) with the OSRS mouse-over (script 5380 shows / hides [QP.COG_HOVER]). */
    fun filterButton(): Comp {
        val hover = (QUESTS shl 16) or QP.COG_HOVER
        val script = QuestGuideInterfaceImportTool.HOVER_SCRIPT
        return Comp(
            QP.FILTER, TYPE_LAYER, 136, QP.COG_Y - 1, 48, 34, 0, ops = listOf("Filter"),
            onMouseOver = listOf(script, hover, 0, hover, WHITE),
            onMouseLeave = listOf(script, hover, 1, hover, WHITE),
        )
    }

    fun cogHover(): Comp =
        Comp(QP.COG_HOVER, TYPE_GRAPHIC, QP.COG_X, QP.COG_Y, 48, 30, 0, hidden = true, graphic = DeadmanJournalTabsCacheTool.COG_HOVER)

    // ================================================================== 2 Deadman

    /**
     * DMM-TAB (owner design 2026-11-20 GOEDGEKEURD, screens/DMM-TAB/mock/dmm_tab_definitief.png): the OSRS Deadman tab of the owner's
     * photo with the title "78 Deadman" - Deadman Points box, Points Info button, Combat Bracket box with the next-bracket bar, Bracket
     * Info button; Points Info is a second state of the same panel (three balances with how you earn them, Back). The stone boxes and
     * buttons are one background sprite per state (zz_dm_main / zz_dm_points, drawn from the photo at 1x); the game draws the text.
     */
    object DP {
        const val BG = 1
        const val TITLE = 2
        const val DP_LABEL = 3
        const val DP_VALUE = 4
        const val POINTS_TEXT = 5
        const val POINTS_HIT = 6
        const val BRK_LABEL = 7
        const val BRK_VALUE = 8
        const val FILL_CLIP = 9
        const val FILL = 10
        const val BAR_TEXT = 11
        const val BRACKET_TEXT = 12
        const val BRACKET_HIT = 13
        const val INFO_FIRST = 14 // Points Info: 3 rows of label, value, how you earn them
        const val INFO_STRIDE = 3
        const val BACK_TEXT = INFO_FIRST + 3 * INFO_STRIDE
        const val BACK_HIT = BACK_TEXT + 1
        /** SIGIL-INFO-UI (owner design 21-11, sigil_venster_v3.png panel 4): the Sigils Info button under Bracket Info. */
        const val SIGILS_TEXT = BACK_HIT + 1
        const val SIGILS_HIT = SIGILS_TEXT + 1
        const val COUNT = SIGILS_HIT + 1

        /** The bar's inside (bar 129 x 15 at panel 27,139 since the Sigils Info button moved the block up 22: fill 125 x 11). */
        const val FILL_X = 29
        const val FILL_Y = 141
        const val FILL_W = 125
        const val FILL_H = 11
        const val BTN = 0xDFDFDF
        const val SUB = 0xC8BEAA
        const val BAR = 0x965500

        /** The "main" state's components (hidden in Points Info) and the Points Info ones. */
        val MAIN = listOf(DP_LABEL, DP_VALUE, POINTS_TEXT, POINTS_HIT, BRK_LABEL, BRK_VALUE, FILL_CLIP, BAR_TEXT, BRACKET_TEXT, BRACKET_HIT, SIGILS_TEXT, SIGILS_HIT)
        val INFO = (INFO_FIRST until BACK_HIT + 1).toList()

        fun info(i: Int) = INFO_FIRST + i * INFO_STRIDE
    }

    /** Labels a shade lighter than [GREY] (design A3, owner: readable on the dark cells; the Info window uses it). */
    const val LABEL = 0xB5A891

    fun deadman(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.g(DP.BG, 0, 0, 0, "zz_dm_main")
        // Mock positions (photo 232 x 337) minus the panel's place in it (23, 62); text tops as the mock draws them. Since the
        // Sigils Info button (21-11): the Deadman Points box is 12 rows lower and starts 10 rows higher, the rest moved up 22.
        b.pageTitle(DP.TITLE, "78 Deadman")
        b.t(DP.DP_LABEL, 17, 24, 149, 16, 0, fonts.p12, ORANGE, "Deadman Points", alignX = 1, alignY = 0)
        b.t(DP.DP_VALUE, 17, 45, 149, 16, 0, fonts.b12, WHITE, alignX = 1, alignY = 0)
        b.t(DP.POINTS_TEXT, 28, 77, 125, 14, 0, fonts.p11, DP.BTN, "Points Info", alignX = 1, alignY = 0)
        b.hit(DP.POINTS_HIT, 29, 69, 125, 29, 0, "Points Info")
        b.t(DP.BRK_LABEL, 17, 108, 149, 16, 0, fonts.p12, ORANGE, "Combat Bracket", alignX = 1, alignY = 0)
        b.t(DP.BRK_VALUE, 17, 122, 149, 16, 0, fonts.b12, WHITE, alignX = 1, alignY = 0)
        b.layer(DP.FILL_CLIP, DP.FILL_X, DP.FILL_Y, DP.FILL_W, DP.FILL_H, 0)
        b.rect(DP.FILL, -DP.FILL_W, 0, DP.FILL_W, DP.FILL_H, DP.FILL_CLIP, DP.BAR, filled = true)
        b.t(DP.BAR_TEXT, 27, 140, 129, 14, 0, fonts.p11, ORANGE, alignX = 1, alignY = 0)
        b.t(DP.BRACKET_TEXT, 28, 171, 125, 14, 0, fonts.p11, DP.BTN, "Bracket Info", alignX = 1, alignY = 0)
        b.hit(DP.BRACKET_HIT, 29, 163, 125, 29, 0, "Bracket Info")
        for (i in 0 until 3) {
            val base = DP.info(i)
            val top = 24 + i * 56
            b.t(base, 17, top + 5, 149, 16, 0, fonts.p12, ORANGE, alignX = 1, alignY = 0, hidden = true)
            b.t(base + 1, 17, top + 20, 149, 16, 0, fonts.b12, WHITE, alignX = 1, alignY = 0, hidden = true)
            b.t(base + 2, 17, top + 36, 149, 14, 0, fonts.p11, DP.SUB, alignX = 1, alignY = 0, hidden = true)
        }
        b.t(DP.BACK_TEXT, 28, 202, 125, 14, 0, fonts.p11, DP.BTN, "Back", alignX = 1, alignY = 0, hidden = true)
        b.hit(DP.BACK_HIT, 29, 194, 125, 29, 0, "Back", hidden = true)
        b.t(DP.SIGILS_TEXT, 28, 205, 125, 14, 0, fonts.p11, DP.BTN, "Sigils Info", alignX = 1, alignY = 0)
        b.hit(DP.SIGILS_HIT, 29, 197, 125, 29, 0, "Sigils Info")
        return b.done(DP.COUNT)
    }

    // ================================================================== 3 Deadman Tasks

    object TP {
        const val SKULL = P_FIRST
        const val TIER_FIRST = P_FIRST + 1 // 4 tiers: icon, name, bar bg, fill clip layer, fill rect, count, chevron, hit
        const val TIER_STRIDE = 8
        const val HR2 = TIER_FIRST + 4 * TIER_STRIDE
        const val CLOSEST = HR2 + 1
        const val CARD_FIRST = HR2 + 2 // 4 cards: bg, round, icon, text, dp, bar bg, fill clip, fill, count
        const val CARD_STRIDE = 9
        const val EMPTY = CARD_FIRST + 4 * CARD_STRIDE
        const val COUNT = EMPTY + 1

        fun tier(i: Int) = TIER_FIRST + i * TIER_STRIDE

        fun card(i: Int) = CARD_FIRST + i * CARD_STRIDE
    }

    /** Inner width of a tier's progress bar (tk_bar 54 px minus its border). */
    const val TIER_FILL = 52

    val TIER_ICONS = listOf("tk_easy", "tk_medium", "tk_hard", "tk_elite")
    val TIER_COLOURS = intArrayOf(0xC98A4B, 0x7F9FE0, 0x4FD0D6, 0xFF6262)
    val TIER_NAMES = listOf("Easy", "Medium", "Hard", "Elite")

    fun tasks(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.panel("Deadman Tasks")
        b.g(TP.SKULL, 120, 4, 0, "dm_redskull13")
        for (i in 0 until 4) {
            val base = TP.tier(i)
            val y = 25 + i * 17
            b.g(base, 8, y + 1, 0, TIER_ICONS[i])
            b.t(base + 1, 27, y, 50, 17, 0, fonts.b12, TIER_COLOURS[i], TIER_NAMES[i])
            // N278: the bar starts 7 px after the widest name ("Medium", b12 49 px from x 27) - it touched it before.
            b.g(base + 2, 83, y + 6, 0, "tk_bar")
            b.layer(base + 3, 84, y + 7, TIER_FILL, 4, 0)
            b.rect(base + 4, -TIER_FILL, 0, TIER_FILL, 4, base + 3, TIER_COLOURS[i], filled = true)
            b.t(base + 5, 120, y, 47, 17, 0, fonts.p11, WHITE, alignX = 2)
            b.g(base + 6, 172, y + 5, 0, "tk_chev")
            b.hit(base + 7, 5, y, 174, 17, 0, "View")
        }
        b.g(TP.HR2, 5, 95, 0, "qt_hr")
        b.t(TP.CLOSEST, 6, 97, 170, 18, 0, fonts.b12, GOLD, "Closest to done")
        for (i in 0 until 4) {
            val base = TP.card(i)
            val y = 115 + i * 28
            b.g(base, 5, y, 0, "tk_card_easy", hidden = true)
            b.g(base + 1, 10, y + 3, 0, "tk_rnd18", hidden = true)
            b.obj(base + 2, 11, y + 4, 16, 16, 0)
            b.t(base + 3, 31, y, 110, 15, 0, fonts.p11, TXT, hidden = true)
            b.t(base + 4, 120, y, 54, 15, 0, fonts.p11, 0x56E156, alignX = 2, hidden = true)
            b.g(base + 5, 31, y + 16, 0, "tk_pb110", hidden = true)
            b.layer(base + 6, 32, y + 17, 108, 3, 0, hidden = true)
            b.g(base + 7, -108, 0, base + 6, "grn_fill", w = 108, h = 3)
            b.t(base + 8, 130, y + 11, 44, 13, 0, fonts.p11, GREY, alignX = 2, hidden = true)
        }
        b.t(TP.EMPTY, 5, 120, 174, 60, 0, fonts.p11, GREY, hidden = true, alignX = 1, lineHeight = 13)
        return b.done(TP.COUNT)
    }

    // ================================================================== 4 Character Summary (was Drops & Collection Log)

    /**
     * SUMMARY-TAB-2412 (owner 24-12 'onze drops en collection logg tab wordt vervangen met die van osrs', 'dat hele tab overnemen op de
     * plek van achievments completed komt de dropviewer'; design screens/SUMMARY-TAB-ontwerp-2412-v4.png 'akkkoord'): the OSRS
     * Character Summary tab (interface 712 account_summary_sidepanel, drawn by [proc,summary_sidepanel_draw] with create_box /
     * create_thick / create_thick_novalue / create_thin - Joshua-F/osrs-dumps), measured against the owner's OSRS client to 1 px:
     *  - the player's name in the title strip, the content 20 lower;
     *  - a row of two half boxes (91 wide, the second at x 93) or one full box (184), every row 4 px under the last: Combat Level |
     *    Total Level (40), Total XP (26), Quests Completed | Drop Viewer (52), Deadman Tasks Completed | Collections Logged (52),
     *    Time Played (24). A box is one sprite (the OSRS pieces tabs_etched_corner 3382-3385 + settings_tabs 2835-2839 as the
     *    client scales them; it draws 2 px past its height like OSRS);
     *  - half box: the title p11 0xff9933 centred in (x + 5, y + 6, 82 wide), lines 10 apart; under it (off = 12 per title line) the
     *    18 x 18 icon and the value p11 0x0dc10d as one centred group: icon x = x + 45 - (value width + 22) / 2 at y + off + 8, the
     *    value 22 to its right at y + off + 11 (the server places both, it knows the width). Without a value (Drop Viewer) the title
     *    is 4 lower and the icon centred at (x + 36, y + off + 15);
     *  - full box: 'label: value' centred both ways; with an icon the group is centred: icon x = 92 - (text width + 22) / 2.
     * Quests / Drop Viewer / Deadman Tasks / Collections are buttons: the title turns white under the mouse (OSRS).
     */
    object SUM {
        const val BG = 1
        const val NAME = 2
        const val BOX_FIRST = 3 // per box: box sprite, title (or the full box's line), icon, value, hit
        const val BOX_STRIDE = 5
        const val K_BOX = 0
        const val K_TITLE = 1
        const val K_ICON = 2
        const val K_VALUE = 3
        const val K_HIT = 4
        const val COMBAT = 0
        const val TOTAL = 1
        const val XP = 2
        const val QUESTS = 3
        const val DROPS = 4
        const val TASKS = 5
        const val LOG = 6
        const val TIME = 7
        const val BOXES = 8
        const val COUNT = BOX_FIRST + BOXES * BOX_STRIDE

        const val TITLE_COLOUR = 0xFF9933
        const val VALUE_COLOUR = 0x0DC10D
        const val HALF_W = 91
        const val ICON = 18

        /** Per box: x, y (page pixels), height, title lines (0 = a full-width box). */
        val X = intArrayOf(0, 93, 0, 0, 93, 0, 93, 0)
        val Y = intArrayOf(0, 0, 44, 74, 74, 130, 130, 186).map { it + TITLE_H }.toIntArray()
        val H = intArrayOf(40, 40, 26, 52, 52, 52, 52, 24)
        val LINES = intArrayOf(1, 1, 0, 2, 1, 2, 2, 0)
        val TITLES = listOf("Combat Level:", "Total Level:", "", "Quests<br>Completed:", "Drop Viewer", "Deadman Tasks<br>Completed:", "Collections<br>Logged:", "")
        val ICONS = listOf("sum_ic_combat", "sum_ic_total", "sum_ic_xp", "", "sum_ic_drops", "sum_ic_tasks", "sum_ic_log", "")
        val OPS = listOf("", "", "", "Quest List", "Drop Viewer", "Deadman Tasks", "Collection Log", "")

        fun id(box: Int, k: Int) = BOX_FIRST + box * BOX_STRIDE + k

        /** A half box's icon x and y for a value [valueWidth] px wide (OSRS create_thick). */
        fun iconX(box: Int, valueWidth: Int) = X[box] + 45 - (valueWidth + 22) / 2
        fun iconY(box: Int) = Y[box] + LINES[box] * 12 + 8
        fun valueY(box: Int) = Y[box] + LINES[box] * 12 + 11

        /** The Total XP box: icon x for a line [textWidth] px wide (OSRS create_thin with an icon); the line starts 22 right of it. */
        fun thinIconX(textWidth: Int) = PAGE_W / 2 - (textWidth + 22) / 2
        fun thinIconY(box: Int) = Y[box] + (H[box] - ICON) / 2 + 1
    }

    fun summary(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.pageBg(SUM.BG)
        b.pageTitle(SUM.NAME)
        val hoverScript = QuestGuideInterfaceImportTool.HOVER_SCRIPT
        for (box in 0 until SUM.BOXES) {
            val x = SUM.X[box]
            val y = SUM.Y[box]
            val h = SUM.H[box]
            val lines = SUM.LINES[box]
            val full = lines == 0
            val sprite = CharacterSummaryTabCacheTool.box(full, h)
            b.add(Comp(SUM.id(box, SUM.K_BOX), TYPE_GRAPHIC, x, y, if (full) PAGE_W else SUM.HALF_W, h + 2, 0, graphic = sprite))
            val title = SUM.id(box, SUM.K_TITLE)
            val icon = SUM.ICONS[box].takeIf { it.isNotEmpty() }?.let { CharacterSummaryTabCacheTool.sprite(it) } ?: if (box == SUM.QUESTS) SpellbookTabIconCacheTool.QUESTS_JOURNAL_SPRITE else -1
            when {
                full && icon < 0 -> b.t(title, 0, y + 1, PAGE_W, h, 0, fonts.p11, SUM.TITLE_COLOUR, alignX = 1, alignY = 1)
                // The server moves the icon and the line (it knows the text's width); a left-aligned line right of the icon.
                full -> b.t(title, SUM.thinIconX(120) + 22, y + 2, PAGE_W, h, 0, fonts.p11, SUM.TITLE_COLOUR, alignX = 0, alignY = 1)
                else -> {
                    val novalue = box == SUM.DROPS
                    b.t(title, x + 5, y + if (novalue) 10 else 6, 82, lines * 12, 0, fonts.p11, SUM.TITLE_COLOUR, SUM.TITLES[box], alignX = 1, alignY = 0, lineHeight = 10)
                }
            }
            val iconId = SUM.id(box, SUM.K_ICON)
            when {
                icon < 0 -> b.layer(iconId, 0, 0, 0, 0, 0, hidden = true)
                full -> b.add(Comp(iconId, TYPE_GRAPHIC, SUM.thinIconX(120), SUM.thinIconY(box), SUM.ICON, SUM.ICON, 0, graphic = icon))
                box == SUM.DROPS -> b.add(Comp(iconId, TYPE_GRAPHIC, x + 45 - 9, y + lines * 12 + 15, SUM.ICON, SUM.ICON, 0, graphic = icon))
                else -> b.add(Comp(iconId, TYPE_GRAPHIC, SUM.iconX(box, 30), SUM.iconY(box), SUM.ICON, SUM.ICON, 0, graphic = icon))
            }
            val value = SUM.id(box, SUM.K_VALUE)
            if (full || box == SUM.DROPS) b.layer(value, 0, 0, 0, 0, 0, hidden = true)
            else b.t(value, SUM.iconX(box, 30) + 22, SUM.valueY(box), 70, 12, 0, fonts.p11, SUM.VALUE_COLOUR, alignX = 0, alignY = 0)
            val hit = SUM.id(box, SUM.K_HIT)
            val op = SUM.OPS[box]
            if (op.isEmpty()) {
                b.layer(hit, 0, 0, 0, 0, 0, hidden = true)
            } else {
                val name = (DROPS_LOG shl 16) or title
                b.add(
                    Comp(
                        hit, TYPE_LAYER, x, y, SUM.HALF_W, h + 2, 0, ops = listOf(op),
                        onMouseOver = listOf(hoverScript, name, 0, name, WHITE),
                        onMouseLeave = listOf(hoverScript, name, 0, name, SUM.TITLE_COLOUR),
                    ),
                )
            }
        }
        return b.done(SUM.COUNT)
    }

    // ================================================================== Deadman Tasks window (deadman-tasks.html)

    object W {
        const val BG = 2
        const val TITLE = 3
        const val CLOSE = 4
        const val TIER_FIRST = 5 // 5 rows (All + 4 tiers): sel bg, plain bg, icon, name, count, bar bg, fill clip, fill, hit
        const val TIER_STRIDE = 9
        const val REWARD_TITLE = TIER_FIRST + 5 * TIER_STRIDE
        const val REWARD_TEXT = REWARD_TITLE + 1
        const val TOTAL_SKULL = REWARD_TITLE + 2
        const val TOTAL = REWARD_TITLE + 3
        const val FILTER_FIRST = REWARD_TITLE + 4 // 3 filters: on, off, hit
        const val FILTER_STRIDE = 3
        const val TYPE_BG = FILTER_FIRST + 3 * FILTER_STRIDE
        const val TYPE_TEXT = TYPE_BG + 1
        const val TYPE_HIT = TYPE_BG + 2
        const val HEAD_TASK = TYPE_BG + 3
        const val HEAD_PROGRESS = TYPE_BG + 4
        const val HEAD_REWARD = TYPE_BG + 5
        const val ROWS = TYPE_BG + 6
        const val ROWS_SCROLLBAR = ROWS + 1
        const val EMPTY = ROWS + 2
        const val ROW_FIRST = ROWS + 3 // per row: bg, round, icon, name, tag, desc, count, bar bg, fill clip, fill, dp, ok
        const val ROW_STRIDE = 12
        const val ROW_SLOTS = 80

        /** DMM-OSRS-GELIJK/04: the 'Points info' button (box, text, hit) that opens the OSRS Deadman Points window; last, so the older ids stay. */
        const val INFO_BG = ROW_FIRST + ROW_SLOTS * ROW_STRIDE
        const val INFO_TEXT = INFO_BG + 1
        const val INFO_HIT = INFO_BG + 2
        const val COUNT = INFO_BG + 3
        const val INFO_X = 401
        const val INFO_W = 90
        val FILTER_X = intArrayOf(163, 214, 261)
        val FILTER_NAMES = listOf("todo", "done", "all")
        const val ROWS_X = 164
        const val ROWS_Y = 71
        const val ROWS_W = 313
        const val ROWS_H = 243
        const val ROW_H = 30

        fun tier(i: Int) = TIER_FIRST + i * TIER_STRIDE

        fun filter(i: Int) = FILTER_FIRST + i * FILTER_STRIDE

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE
    }

    fun taskWindow(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.root()
        b.window()
        b.g(W.BG, 0, 0, 1, "tw_bg")
        b.t(W.TITLE, 0, 4, 500, 18, 1, fonts.b12, ORANGE, "Deadman Tasks", alignX = 1)
        closeButton(b, W.CLOSE)
        val icons = listOf("tk_all19", "tk_easy19", "tk_medium19", "tk_hard19", "tk_elite19")
        val colours = intArrayOf(ORANGE) + TIER_COLOURS
        val names = listOf("All tasks") + TIER_NAMES
        for (i in 0 until 5) {
            val base = W.tier(i)
            val y = 31 + i * 36
            b.g(base, 8, y, 1, "tw_tier_sel", hidden = i != 0)
            b.g(base + 1, 8, y, 1, "tw_tier", hidden = i == 0)
            b.g(base + 2, 13, y + 9, 1, icons[i])
            b.t(base + 3, 38, y + 2, 80, 17, 1, fonts.b12, colours[i], names[i])
            b.t(base + 4, 90, y + 2, 60, 15, 1, fonts.p11, WHITE, alignX = 2)
            b.g(base + 5, 38, y + 22, 1, "tw_bar")
            b.layer(base + 6, 39, y + 23, 110, 5, 1)
            b.rect(base + 7, -110, 0, 110, 5, base + 6, colours[i], filled = true)
            b.hit(base + 8, 8, y, 148, 36, 1, "View")
        }
        b.t(W.REWARD_TITLE, 19, 218, 130, 15, 1, fonts.b12, ORANGE, "Next reward")
        b.t(W.REWARD_TEXT, 19, 233, 130, 30, 1, fonts.p11, GREY, alignY = 0, lineHeight = 14)
        b.g(W.TOTAL_SKULL, 13, 283, 1, "dm_redskull12")
        b.t(W.TOTAL, 30, 281, 120, 15, 1, fonts.p11, GREY)
        for (i in 0 until 3) {
            val base = W.filter(i)
            val n = W.FILTER_NAMES[i]
            b.g(base, W.FILTER_X[i], 30, 1, "tw_fb_${n}_on", hidden = i != 0)
            b.g(base + 1, W.FILTER_X[i], 30, 1, "tw_fb_${n}_off", hidden = i == 0)
            b.hit(base + 2, W.FILTER_X[i], 30, size("tw_fb_${n}_on")[0], 20, 1, "View")
        }
        b.g(W.TYPE_BG, 301, 30, 1, "tw_fb_type")
        b.t(W.TYPE_TEXT, 301, 30, 96, 20, 1, fonts.p11, 0xA29680, "Type: All", alignX = 1)
        b.hit(W.TYPE_HIT, 301, 30, 96, 20, 1, "Next type")
        b.t(W.HEAD_TASK, 191, 55, 100, 15, 1, fonts.p11, 0xC7B48E, "Task")
        b.t(W.HEAD_PROGRESS, 362, 55, 56, 15, 1, fonts.p11, 0xC7B48E, "Progress", alignX = 1)
        b.t(W.HEAD_REWARD, 420, 55, 51, 15, 1, fonts.p11, 0xC7B48E, "Reward", alignX = 2)
        b.layer(W.ROWS, W.ROWS_X, W.ROWS_Y, W.ROWS_W, W.ROWS_H, 1)
        b.scrollbarFor(W.ROWS_SCROLLBAR, W.ROWS_X + W.ROWS_W, W.ROWS_Y, W.ROWS_H, 1, TASK_WINDOW, W.ROWS)
        b.t(W.EMPTY, 0, 30, W.ROWS_W, 40, W.ROWS, fonts.p12, GREY, alignX = 1, hidden = true)
        for (r in 0 until W.ROW_SLOTS) {
            val base = W.row(r)
            val y = r * W.ROW_H
            b.g(base, 0, y, W.ROWS, "tw_row_easy", hidden = true)
            b.g(base + 1, 5, y + 5, W.ROWS, "tk_rnd20", hidden = true)
            b.obj(base + 2, 7, y + 7, 16, 16, W.ROWS)
            b.t(base + 3, 30, y, 165, 15, W.ROWS, fonts.p11, TXT, hidden = true)
            b.g(base + 4, 120, y + 2, W.ROWS, "tw_tag_pvp", hidden = true)
            b.t(base + 5, 30, y + 13, 165, 15, W.ROWS, fonts.p11, GREY, hidden = true)
            b.t(base + 6, 201, y, 56, 15, W.ROWS, fonts.p11, 0xD8CBB2, alignX = 1, hidden = true)
            b.g(base + 7, 201, y + 17, W.ROWS, "tw_pb56", hidden = true)
            b.layer(base + 8, 202, y + 18, 54, 4, W.ROWS, hidden = true)
            b.g(base + 9, -54, 0, base + 8, "grn_fill", w = 54, h = 4)
            b.t(base + 10, 240, y + 7, 68, 15, W.ROWS, fonts.p11, 0x56E156, alignX = 2, hidden = true)
            b.g(base + 11, 296, y + 9, W.ROWS, "ok", hidden = true)
        }
        // Right of the Type box (301..397) on the filter row, in the same box look.
        b.g(W.INFO_BG, W.INFO_X, 30, 1, "tw_fb_type", w = W.INFO_W, h = 20)
        b.t(W.INFO_TEXT, W.INFO_X, 30, W.INFO_W, 20, 1, fonts.p11, 0xA29680, "Points info", alignX = 1)
        b.hit(W.INFO_HIT, W.INFO_X, 30, W.INFO_W, 20, 1, "Points info")
        return b.done(W.COUNT)
    }

    // ================================================================== Deadman Info window (screens\team\INFO\info-v1.html)

    object I {
        const val BG = 2
        const val TITLE = 3
        const val CLOSE = 4
        const val GROUP_FIRST = 5 // 3 group headers
        const val GROUPS = 3
        const val SUBJECT_FIRST = GROUP_FIRST + GROUPS // per subject: selected bg, icon, name, hit
        const val SUBJECT_STRIDE = 4
        const val SUBJECTS = 10
        const val BIG = SUBJECT_FIRST + SUBJECTS * SUBJECT_STRIDE
        const val NAME = BIG + 1
        const val TAG = BIG + 2
        const val ROW_FIRST = BIG + 3 // per row: stripe, four table columns (left-aligned), the fact value (right-aligned)
        const val ROW_STRIDE = 6
        const val R_VALUE = 5
        const val ROWS = 8
        const val TEXT = ROW_FIRST + ROWS * ROW_STRIDE
        const val BAR = TEXT + 1
        const val BAR_TEXT = TEXT + 2
        const val MAP = TEXT + 3
        const val MAP_TEXT = TEXT + 4
        const val COUNT = TEXT + 5

        /** The list: a group header is 14 px, a subject 24 px (3 x 14 + 10 x 24 = 282 of the 284 inside the well). */
        const val LIST_X = 8
        const val LIST_Y = 31
        const val GROUP_H = 14
        const val SUBJECT_H = 24

        /** Subjects per group (QuestTabInfo.Subject order): Points 3, Deadman 3, Rules 4. */
        val GROUP_SIZES = intArrayOf(3, 3, 4)
        val GROUP_NAMES = listOf("Points", "Deadman", "Rules")

        /** The page (window pixels): fact rows from [ROW_Y], 18 px each, 318 wide from [ROW_X]; the live bar at the bottom. */
        const val ROW_X = 167
        const val ROW_Y = 81
        const val ROW_H = 18
        const val ROW_W = 318
        const val TEXT_X = 169
        const val TEXT_W = 314
        const val TEXT_BOTTOM = 279
        const val BAR_X = 167
        const val BAR_Y = 283
        const val MAP_X = 393
        const val MAP_Y = 287

        fun subject(i: Int) = SUBJECT_FIRST + i * SUBJECT_STRIDE

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE

        /** Window y of subject [i]'s row. */
        fun subjectY(i: Int): Int {
            var y = LIST_Y
            var left = i
            for (g in GROUP_SIZES.indices) {
                y += GROUP_H
                if (left < GROUP_SIZES[g]) return y + left * SUBJECT_H
                y += GROUP_SIZES[g] * SUBJECT_H
                left -= GROUP_SIZES[g]
            }
            error("subject $i")
        }

        /** Window y of group [g]'s header (just above its first subject). */
        fun groupY(g: Int): Int = subjectY(GROUP_SIZES.take(g).sum()) - GROUP_H
    }

    /** The subjects' icon names (zi_ic_* in the list, zi_big_* on the page), QuestTabInfo.Subject order. */
    val INFO_ICONS = listOf("loyalty", "donator", "deadman", "emblem", "breach", "chest", "protection", "skull", "brackets", "teleports")

    fun info(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.root()
        b.window()
        b.g(I.BG, 0, 0, 1, "zi_bg")
        b.t(I.TITLE, 0, 4, 500, 18, 1, fonts.b12, ORANGE, "Deadman Info", alignX = 1)
        closeButton(b, I.CLOSE)
        for (g in 0 until I.GROUPS) b.t(I.GROUP_FIRST + g, 13, I.groupY(g), 140, I.GROUP_H, 1, fonts.p11, LABEL, I.GROUP_NAMES[g], alignY = 2)
        for (s in 0 until I.SUBJECTS) {
            val base = I.subject(s)
            val y = I.subjectY(s)
            b.g(base, I.LIST_X, y, 1, "zi_sel", hidden = true)
            b.g(base + 1, 13, y + 4, 1, "zi_ic_${INFO_ICONS[s]}")
            b.t(base + 2, 36, y, 118, I.SUBJECT_H, 1, fonts.p11, ORANGE)
            b.hit(base + 3, I.LIST_X, y, 148, I.SUBJECT_H, 1, "View")
        }
        // N319 (owner 2026-10-24 "centreer alles goed"): measured 2 px above the middle of its title + tag line - 2 px down.
        b.g(I.BIG, 169, 37, 1, "zi_big_loyalty")
        b.t(I.NAME, 209, 33, 280, 16, 1, fonts.b12, ORANGE)
        // N285 (owner 2026-10-24: readable in fixed + Stretched): lighter labels, facts in p12.
        b.t(I.TAG, 209, 50, 280, 15, 1, fonts.p11, LABEL)
        for (r in 0 until I.ROWS) {
            val base = I.row(r)
            val y = I.ROW_Y + r * I.ROW_H
            b.g(base, I.ROW_X, y, 1, "zi_stripe", hidden = true)
            b.t(base + 1, I.ROW_X + 6, y, 200, I.ROW_H, 1, fonts.p12, LABEL, hidden = true)
            b.t(base + 2, I.ROW_X + 100, y, 80, I.ROW_H, 1, fonts.p11, WHITE, hidden = true)
            b.t(base + 3, I.ROW_X + 180, y, 80, I.ROW_H, 1, fonts.p11, WHITE, hidden = true)
            b.t(base + 4, I.ROW_X + 270, y, 40, I.ROW_H, 1, fonts.p11, WHITE, hidden = true)
            b.t(base + I.R_VALUE, I.ROW_X, y, I.ROW_W - 6, I.ROW_H, 1, fonts.p12, WHITE, alignX = 2, hidden = true)
        }
        b.t(I.TEXT, I.TEXT_X, I.ROW_Y, I.TEXT_W, I.TEXT_BOTTOM - I.ROW_Y, 1, fonts.p11, TXT, alignX = 0, alignY = 0, lineHeight = 15)
        b.g(I.BAR, I.BAR_X, I.BAR_Y, 1, "zi_bar")
        b.t(I.BAR_TEXT, I.BAR_X + 8, I.BAR_Y, 220, 26, 1, fonts.p12, TXT)
        b.g(I.MAP, I.MAP_X, I.MAP_Y, 1, "zi_map", hidden = true, ops = listOf("Show on map"))
        b.t(I.MAP_TEXT, I.MAP_X + 22, I.MAP_Y, 64, 18, 1, fonts.p11, ORANGE, "Show on map", hidden = true)
        return b.done(I.COUNT)
    }

    // ================================================================== Combat Brackets window (DMM-TAB D4, owner design 2026-11-20)

    /**
     * The OSRS Adventure Paths frame (500 x 334, background zz_cb_bg drawn from the wiki picture at 1x): five bracket bars with the
     * eye (the bracket shown on the right), the next-bracket bar and three lines of explanation on the left; on the right a card with
     * the bracket, its unlocked quests and the two storyline buttons. Positions = the approved mock (make_mock_v8.py tutor6/tutor7).
     */
    object CB {
        const val WINDOW = 1
        const val BG = 2
        const val CLOSE = 3
        const val TITLE = 4
        const val YOUR = 5
        const val ROW_FIRST = 6 // per bracket: fill clip, green fill, orange fill, name, right, open eye, hit
        const val ROW_STRIDE = 7
        const val ROWS = 5
        const val NEXT_CLIP = ROW_FIRST + ROWS * ROW_STRIDE
        const val NEXT_FILL = NEXT_CLIP + 1
        const val NEXT_TEXT = NEXT_CLIP + 2
        const val HELP_FIRST = NEXT_CLIP + 3 // 3 lines
        const val CARD_TITLE = HELP_FIRST + 3
        const val CARD_SUB = CARD_TITLE + 1
        const val UNLOCKED = CARD_TITLE + 2
        const val QUEST_FIRST = CARD_TITLE + 3 // 14 quest lines
        const val QUESTS = 14
        const val DIV_DARK = QUEST_FIRST + QUESTS
        const val DIV_LIGHT = DIV_DARK + 1
        const val STORY = DIV_DARK + 2
        const val STORY_STATUS = DIV_DARK + 3
        const val BTN_FIRST = DIV_DARK + 4 // 2 buttons: sprite, name, line under it, hit
        const val BTN_STRIDE = 4
        const val COUNT = BTN_FIRST + 2 * BTN_STRIDE

        const val BAR_X = 13
        const val BAR_Y = 66
        const val BAR_STEP = 33
        const val FILL_W = 189
        const val NEXT_W = 218
        const val GREEN = 0x009600
        const val ORANGE_FILL = 0x965500
        const val CARD_X = 242
        const val CARD_W = 230
        const val BTN_Y = 205
        const val BTN_STEP = 58

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE

        fun btn(i: Int) = BTN_FIRST + i * BTN_STRIDE
    }

    fun brackets(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.add(Comp(CB.WINDOW, TYPE_LAYER, 0, 0, 500, 334, 0, reposX = 1, reposY = 1))
        b.g(CB.BG, 0, 0, CB.WINDOW, "zz_cb_bg")
        b.hit(CB.CLOSE, 470, 4, 26, 24, CB.WINDOW, "Close")
        b.t(CB.TITLE, 0, 10, 500, 16, CB.WINDOW, fonts.b12, ORANGE, "Combat Brackets", alignX = 1, alignY = 0)
        b.t(CB.YOUR, 13, 46, 220, 16, CB.WINDOW, fonts.p12, ORANGE, alignY = 0)
        for (i in 0 until CB.ROWS) {
            val base = CB.row(i)
            val y = CB.BAR_Y + i * CB.BAR_STEP
            b.layer(base, CB.BAR_X + 2, y + 2, CB.FILL_W, 25, CB.WINDOW)
            b.rect(base + 1, -CB.FILL_W, 0, CB.FILL_W, 25, base, CB.GREEN, filled = true)
            b.rect(base + 2, -CB.FILL_W, 0, CB.FILL_W, 25, base, CB.ORANGE_FILL, filled = true)
            b.t(base + 3, CB.BAR_X + 10, y + 6, 100, 16, CB.WINDOW, fonts.b12, ORANGE, alignY = 0)
            b.t(base + 4, CB.BAR_X + 90, y + 6, 93, 16, CB.WINDOW, fonts.b12, ORANGE, alignX = 2, alignY = 0)
            b.g(base + 5, 207, y, CB.WINDOW, "zz_cb_eye", hidden = true)
            b.hit(base + 6, CB.BAR_X, y, 223, 29, CB.WINDOW, "View")
        }
        b.layer(CB.NEXT_CLIP, CB.BAR_X + 2, 241, CB.NEXT_W, 18, CB.WINDOW)
        b.rect(CB.NEXT_FILL, -CB.NEXT_W, 0, CB.NEXT_W, 18, CB.NEXT_CLIP, CB.ORANGE_FILL, filled = true)
        b.t(CB.NEXT_TEXT, CB.BAR_X, 244, 222, 14, CB.WINDOW, fonts.p11, ORANGE, alignX = 1, alignY = 0)
        val help = listOf("Quests unlock automatically" to WHITE, "(no quest XP or item rewards)." to WHITE, "From 51 - 70: pick 1 storyline." to 0xFFFF00)
        help.forEachIndexed { k, (line, col) -> b.t(CB.HELP_FIRST + k, CB.BAR_X, intArrayOf(274, 287, 304)[k], 222, 14, CB.WINDOW, fonts.p11, col, line, alignX = 1, alignY = 0) }
        b.t(CB.CARD_TITLE, CB.CARD_X, 46, CB.CARD_W, 16, CB.WINDOW, fonts.b12, ORANGE, alignX = 1, alignY = 0)
        b.t(CB.CARD_SUB, CB.CARD_X, 63, CB.CARD_W, 14, CB.WINDOW, fonts.p11, WHITE, alignX = 1, alignY = 0)
        b.t(CB.UNLOCKED, CB.CARD_X + 12, 85, 200, 16, CB.WINDOW, fonts.p12, ORANGE, "Unlocked quests", alignY = 0)
        for (k in 0 until CB.QUESTS) b.t(CB.QUEST_FIRST + k, CB.CARD_X + 12, 101 + k * 15, 206, 16, CB.WINDOW, fonts.p12, 0x0DC10D, alignY = 0, hidden = true)
        b.rect(CB.DIV_DARK, CB.CARD_X + 8, 179, CB.CARD_W - 16, 1, CB.WINDOW, 0x0E0E0C, filled = true)
        b.rect(CB.DIV_LIGHT, CB.CARD_X + 8, 180, CB.CARD_W - 16, 1, CB.WINDOW, 0x474745, filled = true)
        b.t(CB.STORY, CB.CARD_X + 12, 185, 100, 16, CB.WINDOW, fonts.p12, ORANGE, "Storyline", alignY = 0)
        b.t(CB.STORY_STATUS, CB.CARD_X + 100, 187, CB.CARD_W - 112, 14, CB.WINDOW, fonts.p11, 0xFFFF00, alignX = 2, alignY = 0)
        for (k in 0 until 2) {
            val base = CB.btn(k)
            val y = CB.BTN_Y + k * CB.BTN_STEP
            b.g(base, CB.CARD_X + 8, y, CB.WINDOW, "zz_cb_btn")
            b.t(base + 1, CB.CARD_X + 8, y + 7, 214, 16, CB.WINDOW, fonts.p12, ORANGE, alignX = 1, alignY = 0)
            b.t(base + 2, CB.CARD_X, y + 35, CB.CARD_W, 14, CB.WINDOW, fonts.p11, 0xC8BEAA, alignX = 1, alignY = 0)
            b.hit(base + 3, CB.CARD_X + 8, y, 214, 30, CB.WINDOW, "Choose")
        }
        return b.done(CB.COUNT)
    }

    // ================================================================== import

    private const val TAB_HOVER_SCRIPT = 44
    // Same native IF_SETGRAPHIC verified by the clue import (docs/CLUE/cache/hover.json).
    private const val TAB_HOVER_SCRIPT_SHA1 = "31fa82b591efec6f85896573068371868d9dfd39"

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        if ("--collection-log-only" in args) {
            patchCollectionLog(apply)
            return
        }
        val index = DeathsOfficeInterfaceImportTool.INDEX_INTERFACES
        val spritesIndex = DeathsOfficeInterfaceImportTool.INDEX_SPRITES
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val fonts: LootKeyInterfaceImportTool.Fonts
        val current = HashMap<Int, Map<Int, String>>()
        val currentSprites = HashMap<Int, String>()
        val ids = listOf(CONTAINER, DEADMAN, QUESTS, TASKS, INFO, VIEWER, DROPS_LOG, LOG, TASK_WINDOW, BRACKETS, DIARIES)
        val currentExtra = HashMap<Int, String>()
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            ids.forEach { id ->
                val files = library.index(index).archive(id)?.fileIds()?.toList() ?: emptyList()
                current[id] = files.associateWith { f -> CacheItemProbeTool.sha1(library.data(index, id, f)!!) }
            }
            println("BRACKETS $BRACKETS before: ${current.getValue(BRACKETS).size} files")
            SPRITES.indices.forEach { i ->
                library.data(spritesIndex, SPRITE_BASE + i, 0)?.let { currentSprites[SPRITE_BASE + i] = CacheItemProbeTool.sha1(it) }
            }
            EXTRA_SPRITES.values.forEach { id -> library.data(spritesIndex, id, 0)?.let { currentExtra[id] = CacheItemProbeTool.sha1(it) } }
            require(library.index(spritesIndex).archive(SPRITE_BASE - 1) == null || SPRITE_BASE - 1 <= 8518) { "sprite range moved" }
            // N645 (24-11): this range grew over the Ruinous Powers icons at 8759..8764 on 20-11 (tx-20261120-205644, 165 sprites);
            // five of those icons moved to RuinousPowersCacheTool.RELOCATED_COLOUR_BASE. 8765.. is still Ruinous: never grow into it.
            val last = SPRITE_BASE + SPRITES.size - 1
            require(last < RuinousPowersCacheTool.N108_SPRITE_LIMIT) {
                "n108 sprites $SPRITE_BASE..$last reach the Ruinous Powers icons (${RuinousPowersCacheTool.N108_SPRITE_LIMIT}..): give new n108 art its own free range"
            }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        SPRITES.forEachIndexed { i, name ->
            val image = ImageIO.read(File("$ART_DIR/$name.png")) ?: error("missing $ART_DIR/$name.png")
            mutations += CacheMutation(spritesIndex, SPRITE_BASE + i, 0, StoreArtTool.encode(image), "n108 sprite $name -> ${SPRITE_BASE + i}", expectedCurrentSha1 = currentSprites[SPRITE_BASE + i])
        }
        EXTRA_SPRITES.forEach { (name, id) ->
            val image = ImageIO.read(File("$EXTRA_DIR/$name.png")) ?: error("missing $EXTRA_DIR/$name.png")
            mutations += CacheMutation(spritesIndex, id, 0, StoreArtTool.encode(image), "n108 extra sprite $name -> $id", expectedCurrentSha1 = currentExtra[id])
        }
        val screens =
            listOf(
                CONTAINER to container(fonts),
                DEADMAN to deadman(fonts),
                QUESTS to quests(fonts),
                TASKS to tasks(fonts),
                INFO to info(fonts),
                VIEWER to viewer(fonts),
                DROPS_LOG to summary(fonts),
                LOG to log(fonts),
                TASK_WINDOW to taskWindow(fonts),
                BRACKETS to brackets(fonts),
                DIARIES to diaries(fonts),
            )
        screens.forEach { (id, comps) ->
            val have = current.getValue(id)
            comps.forEach { c ->
                mutations += CacheMutation(index, id, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $id:${c.id} type=${c.type}", expectedCurrentSha1 = have[c.id])
            }
            have.keys.filter { it >= comps.size }.sorted().forEach { f ->
                mutations += CacheMutation(index, id, f, null, "interface $id:$f (old layout)", expectedCurrentSha1 = have[f])
            }
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.take(20).forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interfaces $ids and sprites $SPRITE_BASE..${SPRITE_BASE + SPRITES.size - 1}")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }

    private fun patchCollectionLog(apply: Boolean) {
        val targets = LootKeyInterfaceImportTool.TARGETS
        targets.forEach { path ->
            val cache = CacheLibrary(path)
            try {
                val script = requireNotNull(cache.data(12, TAB_HOVER_SCRIPT, 0)) { "Tab hover script missing in $path" }
                check(CacheItemProbeTool.sha1(script) == TAB_HOVER_SCRIPT_SHA1) { "Unexpected tab hover script in $path" }
            } finally {
                cache.close()
            }
        }
        val index = DeathsOfficeInterfaceImportTool.INDEX_INTERFACES
        val cache = CacheLibrary(targets.first())
        val mutations = try {
            val tabs = (0 until C.CATS).map { C.cat(it) + 4 }.toSet()
            val firstNewSlot = C.slot(C.LEGACY_SLOTS)
            log(LootKeyInterfaceImportTool.fonts(cache)).filter { it.id in tabs || it.id >= firstNewSlot }.map { component ->
                val before = cache.data(index, LOG, component.id)
                val after = DeathsOfficeInterfaceImportTool.encode(component)
                if (component.id in tabs) {
                    val withoutHover = DeathsOfficeInterfaceImportTool.encode(
                        component.copy(onMouseOver = emptyList(), onMouseLeave = emptyList()),
                    )
                    check(before != null && (before.contentEquals(withoutHover) || before.contentEquals(after))) {
                        "Collection Log tab ${component.id} differs from the supported layout"
                    }
                } else {
                    check(before == null || before.contentEquals(after)) {
                        "Collection Log item component ${component.id} is already in use"
                    }
                }
                check(component.id in tabs || before == null || before.contentEquals(after)) {
                    "Collection Log slot component ${component.id} already exists with different content"
                }
                CacheMutation(index, LOG, component.id, after, "Collection Log component ${component.id}", expectedCurrentSha1 = before?.let(CacheItemProbeTool::sha1))
            }
        } finally {
            cache.close()
        }
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        check(errors.isEmpty()) { "Collection Log preflight blocked: $errors" }
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        if (!apply) return
        transaction.apply(plan)
        val problems = transaction.verify()
        check(problems.isEmpty()) { "Collection Log verification failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
