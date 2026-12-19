package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool.Component
import java.io.File

/**
 * Builds the OSRS rune pouch window (OSRS interface 190, owner 2026-10-04 024434: "the rune pouch and the divine rune pouch need
 * an GUI just like osrs when storing runes or withdrawing them") as the revision-667 if3 interface [INTERFACE_ID], through the same
 * transactional, both-caches route as [DizanasQuiverInterfaceImportTool].
 *
 * Source (read-only): OSRS 190 decoded from the pinned OpenRS2 2686 cache (`tools/cache667/osrs_if3.py`, 2026-10-05) - the window
 * 352x326; contents layer 190:2 (10 in from the sides, 10 from the bottom, 50 shorter); 190:3 the top 60 with the pouch box 190:4
 * (150 narrower, centred) on tiled sprite 1040 and its title 190:6 "Pouch" (font 495, 0xFF981F, shadowed, centred); 190:7 the
 * "Inventory" box 332 wide at y 65, 108 shorter than the contents, same backing and title; 190:10 the bottom row 38 high with the
 * four 38x38 quantity buttons 190:11-14 at -105 / -35 / 35 / 105 from the centre (RuneLite gameval InterfaceID.RunePouch: _1 / _5 /
 * X / ALL). OSRS draws the rune slots, the inventory runes and the buttons with clientscripts; here the slots are the 667 item grid
 * (clientscript 150, which spreads its cells over the layer it is given), the buttons are the square button sprite 170 with a text,
 * and the chosen quantity is a highlight the server shows.
 *
 * Usage: `./gradlew :game:runRunePouchInterfaceImportTool --args="[--apply]"`
 */
object RunePouchInterfaceImportTool {
    const val INTERFACE_ID = 1177

    /** 667 sprite for OSRS sprite 1040 (the tiled box backing of 190:5 / 190:8): the first id above the cache's sprites (8337). */
    const val BACKING_SPRITE = 8338
    const val OSRS_BACKING_SPRITE = 1040

    const val WIDTH = 352
    const val HEIGHT = 326

    const val ROOT = 0
    const val WINDOW = 1
    const val TITLE = 11
    const val CLOSE = 12
    const val POUCH_BOX = 13
    /** DIVINE-RUNEPOUCH-1812: after both pouch boxes (667 draws siblings in id order), else the divine box hides it. */
    const val POUCH_TITLE = 31
    const val POUCH_GRID = 15
    const val INVENTORY_BOX = 16
    const val INVENTORY_TITLE = 17
    const val INVENTORY_GRID = 18

    /** Quantity buttons 1 / 5 / X / All: background, highlight, text = 19 + 3 * index (+0 / +1 / +2). */
    const val BUTTON_FIRST = 19
    const val BUTTON_STRIDE = 3
    val BUTTON_LABELS = listOf("1", "5", "X", "All")

    /**
     * DIVINE-RUNEPOUCH-1812 (owner 18-12: "divine runepouch interface uit de donors halen"), from OSRS [proc,rune_pouch_toplayout]:
     * the pouch box is 2 + g + n*36 + (n-1)*g + g + 2 wide with g = 3 + 5 * (6 - n) - 184 for the 3-slot pouch ([POUCH_BOX] /
     * [POUCH_GRID]), 213 for the 4-slot divine pouch ([POUCH_BOX_DIVINE] / [POUCH_GRID_DIVINE]); the server shows the right one.
     */
    const val POUCH_BOX_DIVINE = 14
    const val POUCH_GRID_DIVINE = 32

    /** The big pouch model left and right of the pouch box (OSRS 190:3 children 0/1); the server sets the item and its zoom. */
    const val MODEL_LEFT = 33
    const val MODEL_RIGHT = 34

    /** 28 fade rectangles over the Inventory cells: OSRS draws items that are no rune at transparency 150 (rune_pouch_drawinventory_slot). */
    const val FADE_FIRST = 35
    const val INVENTORY_SLOTS = 28
    const val INVENTORY_COLUMNS = 7
    const val COMPONENT_COUNT = FADE_FIRST + INVENTORY_SLOTS

    /** The first version of this window (2026-10): 19 + 4 * 3 components; [main] may replace it. */
    const val FIRST_VERSION_COMPONENTS = 31

    /** Pouch box geometry per slot count, OSRS rune_pouch_toplayout. */
    fun pouchWidth(slots: Int): Int {
        val gap = 3 + 5 * (6 - slots)
        return maxOf(150, 2 + gap + slots * 36 + (slots - 1) * gap + gap + 2)
    }

    fun pouchGridWidth(slots: Int): Int {
        val gap = 3 + 5 * (6 - slots)
        return slots * 36 + (slots - 1) * gap
    }

    /** Left edge of a pouch box inside the window. */
    fun pouchX(slots: Int): Int = CONTENTS_X + (CONTENTS_W - pouchWidth(slots)) / 2

    /** The pouch model: min(margin, 60) - 6 square, centred in the margin beside the box. */
    fun modelSize(slots: Int): Int = minOf((CONTENTS_W - pouchWidth(slots)) / 2, 60) - 6

    fun modelLeftX(slots: Int): Int = CONTENTS_X + maxOf(0, ((CONTENTS_W - pouchWidth(slots)) / 2 - modelSize(slots)) / 2)

    fun modelRightX(slots: Int): Int = CONTENTS_X + CONTENTS_W - (modelLeftX(slots) - CONTENTS_X) - modelSize(slots)

    const val MODEL_Y = 40 + 3

    /** Inventory grid (clientscript 150 spreads 7 x 4 cells over it): cell i at gapX/gapY as script 153 computes them. */
    const val INVENTORY_GRID_X = 10 + 8
    const val INVENTORY_GRID_Y = 40 + 65 + 22
    const val INVENTORY_GRID_W = 332 - 16
    const val INVENTORY_GRID_H = 276 - 108 - 28

    fun cellX(slot: Int): Int = INVENTORY_GRID_X + (36 + (INVENTORY_GRID_W - 36 * INVENTORY_COLUMNS) / (INVENTORY_COLUMNS - 1)) * (slot % INVENTORY_COLUMNS)

    fun cellY(slot: Int): Int {
        val rows = INVENTORY_SLOTS / INVENTORY_COLUMNS
        return INVENTORY_GRID_Y + (32 + (INVENTORY_GRID_H - 32 * rows) / (rows - 1)) * (slot / INVENTORY_COLUMNS)
    }

    /** The box backing (OSRS sprite 1040, 0x4E453A measured on the OSRS window) over an item at 255 - 150 left visible. */
    const val FADE_COLOUR = 0x4E453A
    const val FADE_TRANSPARENCY = 105

    /** Contents layer 190:2 inside the window. */
    const val CONTENTS_X = 10
    const val CONTENTS_Y = HEIGHT - 10 - (HEIGHT - 50)
    const val CONTENTS_W = WIDTH - 20
    const val CONTENTS_H = HEIGHT - 50

    private const val TYPE_LAYER = 0
    private const val TYPE_RECTANGLE = 3
    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5

    private const val TITLE_ORANGE = 0xFF981F
    private const val TITLE_FONT = 495

    fun components(fonts: LootKeyInterfaceImportTool.Fonts): List<Component> {
        val list = mutableListOf<Component>()
        fun add(c: Component) {
            require(list.none { it.id == c.id }) { "duplicate component ${c.id}" }
            list += c
        }
        fun graphic(id: Int, x: Int, y: Int, w: Int, h: Int, sprite: Int, tiling: Boolean = false, ops: List<String> = emptyList()) =
            add(Component(id, TYPE_GRAPHIC, x, y, w, h, WINDOW, graphic = sprite, tiling = tiling, ops = ops))
        fun text(id: Int, x: Int, y: Int, w: Int, h: Int, font: Int, text: String, colour: Int = TITLE_ORANGE, ops: List<String> = emptyList()) =
            add(Component(id, TYPE_TEXT, x, y, w, h, WINDOW, font = font, text = text, colour = colour, alignX = 1, alignY = 1, shadow = true, ops = ops))
        val s = LootKeyInterfaceImportTool::sprite

        add(Component(ROOT, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        add(Component(WINDOW, TYPE_LAYER, 0, 0, WIDTH, HEIGHT, ROOT, reposX = 1, reposY = 1, noClickThrough = true))
        // Stone frame (OSRS steelborder): the loot-key frame sprites, same geometry as the quiver window.
        graphic(2, 1, 1, WIDTH - 2, HEIGHT - 2, s(297), tiling = true)
        graphic(3, 32, -13, WIDTH - 64, 20, s(820), tiling = true)
        graphic(4, 32, HEIGHT - 20, WIDTH - 64, 20, s(822), tiling = true)
        graphic(5, -13, 32, 20, HEIGHT - 64, s(821), tiling = true)
        graphic(6, WIDTH - 20, 32, 20, HEIGHT - 64, s(823), tiling = true)
        graphic(7, 0, 0, 32, 32, s(824))
        graphic(8, WIDTH - 32, 0, 32, 32, s(825))
        graphic(9, 0, HEIGHT - 32, 32, 32, s(826))
        graphic(10, WIDTH - 32, HEIGHT - 32, 32, 32, s(827))
        text(TITLE, 0, 8, WIDTH, 20, fonts.b12, "Rune Pouch")
        graphic(CLOSE, WIDTH - 26 - 6, 6, 26, 23, DizanasQuiverInterfaceImportTool.CLOSE_SPRITE, ops = listOf("Close"))

        // 190:3/4/5/6: the pouch box (width per slot count, rune_pouch_toplayout), centred, 60 high, the title in its top 20; the
        // rune cells start (boxW + 1 - cellsW) / 2 + 1 in and 23 down.
        val pouchY = CONTENTS_Y
        fun pouch(box: Int, grid: Int, slots: Int, hidden: Boolean) {
            val w = pouchWidth(slots)
            val x = pouchX(slots)
            val cells = pouchGridWidth(slots)
            add(Component(box, TYPE_GRAPHIC, x + 1, pouchY + 1, w - 2, 60 - 2, WINDOW, graphic = BACKING_SPRITE, tiling = true, hidden = hidden))
            add(Component(grid, TYPE_LAYER, x + (w + 1 - cells) / 2 + 1, pouchY + 23, cells, 32, WINDOW))
        }
        pouch(POUCH_BOX, POUCH_GRID, 3, hidden = false)
        text(POUCH_TITLE, CONTENTS_X, pouchY, CONTENTS_W, 20, TITLE_FONT, "Pouch")

        // 190:7/8/9: the inventory box, 332 wide at y 65, 108 shorter than the contents.
        val invY = CONTENTS_Y + 65
        val invH = CONTENTS_H - 108
        graphic(INVENTORY_BOX, CONTENTS_X + 1, invY + 1, CONTENTS_W - 2, invH - 2, BACKING_SPRITE, tiling = true)
        text(INVENTORY_TITLE, CONTENTS_X, invY, CONTENTS_W, 20, TITLE_FONT, "Inventory")
        add(Component(INVENTORY_GRID, TYPE_LAYER, INVENTORY_GRID_X, INVENTORY_GRID_Y, INVENTORY_GRID_W, INVENTORY_GRID_H, WINDOW))
        check(INVENTORY_GRID_X == CONTENTS_X + 8 && INVENTORY_GRID_Y == invY + 22 && INVENTORY_GRID_W == CONTENTS_W - 16 && INVENTORY_GRID_H == invH - 28)

        // 190:10-14: four 38x38 quantity buttons, bottom row of the contents, centred at -105 / -35 / 35 / 105.
        val rowY = CONTENTS_Y + CONTENTS_H - 38
        listOf(-105, -35, 35, 105).forEachIndexed { i, offset ->
            val bx = CONTENTS_X + CONTENTS_W / 2 + offset - 19
            val base = BUTTON_FIRST + i * BUTTON_STRIDE
            graphic(base, bx, rowY, 38, 38, s(170), ops = listOf("Select"))
            add(Component(base + 1, TYPE_RECTANGLE, bx + 2, rowY + 2, 34, 34, WINDOW, colour = 0xFFFFFF, filled = true, transparency = 200, hidden = true))
            text(base + 2, bx, rowY, 38, 38, fonts.b12, BUTTON_LABELS[i])
        }

        pouch(POUCH_BOX_DIVINE, POUCH_GRID_DIVINE, 4, hidden = true)
        // The pouch models; drawn over the window, the item set by the server (IF_SETOBJECT on a model component uses its zoom).
        add(Component(MODEL_LEFT, LootKeyInterfaceImportTool.TYPE_MODEL, modelLeftX(3), MODEL_Y, modelSize(3), modelSize(3), WINDOW, xan = 512, yan = 475, zoom = 350))
        add(Component(MODEL_RIGHT, LootKeyInterfaceImportTool.TYPE_MODEL, modelRightX(3), MODEL_Y, modelSize(3), modelSize(3), WINDOW, xan = 512, yan = 475, zoom = 350))
        // Fade rectangles last, so they draw over the inventory grid's cells; no ops, so the cell below keeps its menu.
        (0 until INVENTORY_SLOTS).forEach { slot ->
            add(
                Component(
                    FADE_FIRST + slot, TYPE_RECTANGLE, cellX(slot), cellY(slot), 36, 32, WINDOW,
                    colour = FADE_COLOUR, filled = true, transparency = FADE_TRANSPARENCY, hidden = true,
                ),
            )
        }

        require(list.size == COMPONENT_COUNT) { "expected $COMPONENT_COUNT components, built ${list.size}" }
        require(list.map { it.id }.sorted() == (0 until COMPONENT_COUNT).toList()) { "component ids must be 0..${COMPONENT_COUNT - 1}" }
        return list.sortedBy { it.id }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        ModernCacheReader(File(LootKeyInterfaceImportTool.SOURCE_CACHE)).use { source ->
            val bytes = source.file(LootKeyInterfaceImportTool.INDEX_SPRITES, OSRS_BACKING_SPRITE, 0) ?: error("OSRS sprite $OSRS_BACKING_SPRITE missing")
            mutations += CacheMutation(LootKeyInterfaceImportTool.INDEX_SPRITES, BACKING_SPRITE, 0, bytes, "sprite osrs:$OSRS_BACKING_SPRITE -> 667:$BACKING_SPRITE")
        }
        // DIVINE-RUNEPOUCH-1812: the first version (31 components, 2026-10) may already be in the caches; it is ours, so its
        // components may be replaced - only when every target holds exactly that 31-file layout with the same bytes.
        val replaceable = mutableMapOf<Int, String>()
        val fonts =
            com.displee.cache.CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0]).let { library ->
                try {
                    LootKeyInterfaceImportTool.TARGETS.forEach { path ->
                        val lib = if (path == LootKeyInterfaceImportTool.TARGETS[0]) library else com.displee.cache.CacheLibrary(path)
                        try {
                            val existing = lib.index(LootKeyInterfaceImportTool.INDEX_INTERFACES).archive(INTERFACE_ID)
                            if (existing != null) {
                                val ids = existing.fileIds().toList()
                                require(ids == (0 until FIRST_VERSION_COMPONENTS).toList() || ids == (0 until COMPONENT_COUNT).toList()) {
                                    "$path: interface $INTERFACE_ID has files $ids - not the rune pouch layout, refusing"
                                }
                                ids.forEach { id ->
                                    val sha = CacheItemProbeTool.sha1(lib.data(LootKeyInterfaceImportTool.INDEX_INTERFACES, INTERFACE_ID, id) ?: ByteArray(0))
                                    val prev = replaceable.putIfAbsent(id, sha)
                                    require(prev == null || prev == sha) { "$path: interface $INTERFACE_ID:$id differs between the caches, refusing" }
                                }
                            }
                        } finally {
                            if (lib !== library) lib.close()
                        }
                    }
                    LootKeyInterfaceImportTool.fonts(library)
                } finally {
                    library.close()
                }
            }
        components(fonts).forEach { c ->
            mutations += CacheMutation(
                LootKeyInterfaceImportTool.INDEX_INTERFACES, INTERFACE_ID, c.id, LootKeyInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                expectedCurrentSha1 = replaceable[c.id],
            )
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID and sprite $BACKING_SPRITE")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        if (problems.isEmpty()) println("VERIFY_OK transaction=${transaction.id}") else {
            problems.forEach { println("  VERIFY_PROBLEM: $it") }
            error("verify failed")
        }
    }
}
