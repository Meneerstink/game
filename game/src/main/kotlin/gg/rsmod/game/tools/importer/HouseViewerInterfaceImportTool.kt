package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File

/**
 * HOUSE-VIEWER (owner 2026-11-28, design v1 approved: screens/HOUSE-VIEWER/mock/houseviewer_v1.png, register
 * GOEDGEKEURDE-ONTWERPEN.txt): the OSRS House Viewer (interface 422 `poh_viewer`, Joshua-F/osrs-dumps, local copy
 * reference/osrs-poh-viewer) as a server-driven revision-667 if3 interface [VIEWER] (OSRS draws it from db tables the 667
 * client does not have), through the same transactional, both-caches route as [PohBuildInterfaceImportTool].
 *
 * Layout from `poh_viewer.if3` (498x304): left the map container 304x304 (tradebacking_light) with a 9x9 map of 32 px cells
 * (`poh_viewer_finalise`: 7 + 2 cells, rooms drawn from enum_1423 = sprite `poh_room_layouts`, turned with
 * `16384 * (4 - rot)`, the `tick` in a selected room's corner); right the steelborder "House Viewer" panel 200 wide with the
 * side content at 308,40 180x254: the room name (p12 orange), its 64x64 plan with the door marks of its neighbours, Move /
 * Rotate (89x25 at y 90), Delete (y 117) with the two turn arrows, the hint text (y 142), Cancel / Done (80x25) and the level
 * buttons Dungeon / Ground / Upstairs (50x20) on the bottom row. Buttons are the OSRS options buttons (grey 1141-1149, red
 * 1150-1158), the arrows `miscgraphics3` 2/3 (OSRS 1366/1367) on the round button 195.
 *
 * Every cell's room picture, its turn and its menu option are set by the server through two small clientscripts:
 * [GFX_SCRIPT] (component, sprite, angle) and [OPS_SCRIPT] (component, hasOp, op, opbase).
 *
 * House Options 398 gets the OSRS "View House" button (components 35-39, a copy of the arrival button's layout at 93,53).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.HouseViewerInterfaceImportTool [--apply] [--replace-from-journal=<tx>]`
 * with the servers stopped. Ids were measured free on 2026-11-28 (interface 1254, sprite 9247 and clientscript 5438 were the
 * highest in both caches); the first run refuses when one is taken.
 */
object HouseViewerInterfaceImportTool {
    const val VIEWER = 1255
    const val HOUSE_OPTIONS = 398

    const val INDEX_INTERFACES = 3
    const val INDEX_SPRITES = 8
    const val INDEX_CLIENTSCRIPTS = 12

    /** First sprite this tool imports; 667 id = [SPRITE_FIRST] + index in [OSRS_SPRITES]. */
    const val SPRITE_FIRST = 9248
    const val GFX_SCRIPT = 5439
    const val OPS_SCRIPT = 5440

    /**
     * HOUSE-VIEWER wens 28-11 ('kamers groter'): [LAYOUT_SCRIPT] (int layer, int square, int room, int x, int y, int size) places
     * a map cell and sizes it, so the server zooms the map to the house (5-8 cells a side over the same 288 px instead of 9 x 32 px).
     */
    const val LAYOUT_SCRIPT = 5441

    /** OSRS sprites imported: 0-26 `poh_room_layouts` 0-26, then the tick, the two arrows, the round button and the red button. */
    val OSRS_SPRITES: IntArray =
        (1368..1394).toList().toIntArray() + intArrayOf(1210, 1366, 1367, 195) + (1150..1158).toList().toIntArray()

    private fun own(osrsId: Int): Int {
        val i = OSRS_SPRITES.indexOf(osrsId)
        require(i >= 0) { "OSRS sprite $osrsId is not part of the house viewer import" }
        return SPRITE_FIRST + i
    }

    /** The 667 sprite of OSRS `poh_room_layouts` frame [frame] (enum_1423 maps an OSRS room type to its frame). */
    fun roomSprite(frame: Int): Int = SPRITE_FIRST + frame.also { require(it in 0..26) }

    val TICK: Int get() = own(1210)
    val CLOCKWISE: Int get() = own(1366)
    val ANTICLOCKWISE: Int get() = own(1367)

    const val CELLS = 9
    const val CELL = 32
    const val ORANGE = 0xFF981F

    /** Component ids. */
    const val ROOT = 0
    const val WINDOW = 1
    const val BACKING = 2
    const val MAP_CONTAINER = 3
    const val MAP_BACKING = 4
    const val MAP = 5
    const val FRAME = 6
    const val TITLE = 7
    const val CLOSE = 17
    const val SIDE = 18
    const val NAME = 19
    const val GFX_CONTAINER = 20
    const val NEIGHBOUR_N = 24
    const val NEIGHBOUR_S = 25
    const val NEIGHBOUR_E = 26
    const val NEIGHBOUR_W = 27
    const val GFX = 28
    const val HINT = 29

    /** A text button: +0 layer (op), +1 grey layer (9 pieces +2..+10), +11 red layer (9 pieces +12..+20), +21 label. */
    const val BUTTON_STRIDE = 22
    const val BUTTON_RED = 11
    const val BUTTON_LABEL = 21
    const val MOVE = 30
    const val ROTATE = MOVE + BUTTON_STRIDE
    const val DELETE = ROTATE + BUTTON_STRIDE
    const val CANCEL = DELETE + BUTTON_STRIDE
    const val DONE = CANCEL + BUTTON_STRIDE
    const val LEVEL_BUTTONS = DONE + BUTTON_STRIDE
    const val DUNGEON = LEVEL_BUTTONS + 1
    const val GROUND = DUNGEON + BUTTON_STRIDE
    const val UPSTAIRS = GROUND + BUTTON_STRIDE

    /** A turn arrow: +0 layer (op), +1 round button, +2 arrow, +3 the arrow dimmed (shown while it can't be used). */
    const val ARROW_STRIDE = 4
    const val ARROW_DIM = 3
    const val CLOCKWISE_BUTTON = UPSTAIRS + BUTTON_STRIDE
    const val ANTICLOCKWISE_BUTTON = CLOCKWISE_BUTTON + ARROW_STRIDE

    /** A map cell: +0 layer (op), +1 grid square, +2 room picture, +3 tick. Cell (col, row) = index col + row * [CELLS], row 0 at the bottom. */
    const val CELL_STRIDE = 4
    const val CELL_ROOM = 2
    const val CELL_TICK = 3
    const val CELL_FIRST = ANTICLOCKWISE_BUTTON + ARROW_STRIDE

    fun cell(col: Int, row: Int): Int = CELL_FIRST + (col + row * CELLS) * CELL_STRIDE

    /**
     * HOUSE-VIEWER hover (owner 24-12 'houseviewer heeft ook hover nodig'), after OSRS `poh_viewer_room_hover`: the room picture
     * under the mouse goes see-through (cc_settrans 175, back to 0 on leave) and - ours, so an empty cell shows it too - the cell's
     * grid square turns yellow. Both are mouse hooks on the cell (its layer and its square), run by the client alone, with the
     * two small scripts the All Settings window already brought ([AllSettingsData.SET_TRANS_SCRIPT] / SET_COLOUR_SCRIPT:
     * (int component, int value)). Written with `--hover` (only these 162 components).
     */
    const val HOVER_TRANS_SCRIPT = AllSettingsData.SET_TRANS_SCRIPT
    const val HOVER_COLOUR_SCRIPT = AllSettingsData.SET_COLOUR_SCRIPT
    const val HOVER_TRANS = 175
    const val SQUARE = 0xAFAFAF
    const val HOVER_SQUARE = 0xFFFF00

    private fun hash(component: Int): Int = (VIEWER shl 16) or component

    const val COUNT = CELL_FIRST + CELLS * CELLS * CELL_STRIDE

    /** House Options 398: the new View House button (layer, three pieces, label). */
    const val VIEW_HOUSE = 35
    const val HOUSE_OPTIONS_OLD_COUNT = 35
    const val HOUSE_OPTIONS_COUNT = 40

    private fun sprite(osrs: Int) = DeathsOfficeInterfaceImportTool.sprite(osrs)

    /** OSRS options button 9-slice of 6 px pieces ([first] = top-left; grey 1141, red 1150). */
    private fun Builder.slice(firstId: Int, w: Int, h: Int, parent: Int, piece: (Int) -> Int) {
        graphic(firstId, 0, 0, 6, 6, parent, piece(0))
        graphic(firstId + 1, 6, 0, w - 12, 6, parent, piece(1), tiling = true)
        graphic(firstId + 2, w - 6, 0, 6, 6, parent, piece(2))
        graphic(firstId + 3, 0, 6, 6, h - 12, parent, piece(3), tiling = true)
        graphic(firstId + 4, 6, 6, w - 12, h - 12, parent, piece(4), tiling = true)
        graphic(firstId + 5, w - 6, 6, 6, h - 12, parent, piece(5), tiling = true)
        graphic(firstId + 6, 0, h - 6, 6, 6, parent, piece(6))
        graphic(firstId + 7, 6, h - 6, w - 12, 6, parent, piece(7), tiling = true)
        graphic(firstId + 8, w - 6, h - 6, 6, 6, parent, piece(8))
    }

    private fun Builder.button(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, label: String, font: Int) {
        layer(id, x, y, w, h, parent, ops = listOf(label))
        layer(id + 1, 0, 0, w, h, id)
        slice(id + 2, w, h, id + 1) { sprite(1141 + it) }
        layer(id + BUTTON_RED, 0, 0, w, h, id, hidden = true)
        slice(id + BUTTON_RED + 1, w, h, id + BUTTON_RED) { own(1150 + it) }
        text(id + BUTTON_LABEL, 0, 0, w, h, id, font, label)
    }

    private fun Builder.arrow(id: Int, x: Int, y: Int, parent: Int, label: String, arrow: Int) {
        layer(id, x, y, 25, 25, parent, ops = listOf(label))
        graphic(id + 1, 0, 0, 25, 25, id, own(195))
        graphic(id + 2, 0, 0, 25, 25, id, arrow)
        add(Comp(id + ARROW_DIM, 5, 0, 0, 25, 25, id, graphic = arrow, transparency = 170))
    }

    fun viewer(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        val w = 498
        val h = 304
        b.add(Comp(ROOT, 0, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.add(Comp(WINDOW, 0, 0, 0, w, h, ROOT, reposX = 1, reposY = 1))
        b.graphic(BACKING, 0, 0, w, h, WINDOW, sprite(297), tiling = true)
        b.layer(MAP_CONTAINER, 0, 0, 304, 304, WINDOW)
        b.graphic(MAP_BACKING, 0, 0, 304, 304, MAP_CONTAINER, sprite(1040), tiling = true)
        b.layer(MAP, (304 - CELLS * CELL) / 2, (304 - CELLS * CELL) / 2, CELLS * CELL, CELLS * CELL, MAP_CONTAINER)
        // The steelborder (clientscript 228) on the right-hand panel only, as OSRS `frame` (498 - 298 = 200 wide).
        val fw = 200
        b.layer(FRAME, w - fw, 0, fw, h, WINDOW)
        b.text(TITLE, 6, 6, fw - 12, 24, FRAME, fonts.b12, "House Viewer")
        b.graphic(8, 0, 0, 25, 30, FRAME, sprite(310), tiling = true)
        b.graphic(9, fw - 25, 0, 25, 30, FRAME, sprite(311), tiling = true)
        b.graphic(10, 0, h - 30, 25, 30, FRAME, sprite(312), tiling = true)
        b.graphic(11, fw - 25, h - 30, 25, 30, FRAME, sprite(313), tiling = true)
        b.graphic(12, -15, 30, 36, h - 60, FRAME, sprite(172), tiling = true)
        b.graphic(13, fw - 36 + 15, 30, 36, h - 60, FRAME, sprite(315), tiling = true)
        b.graphic(14, 25, -15, fw - 50, 36, FRAME, sprite(314), tiling = true)
        b.graphic(15, 25, h - 36 + 15, fw - 50, 36, FRAME, sprite(173), tiling = true)
        b.graphic(16, 5, 14, fw - 10, 26, FRAME, sprite(2546), tiling = true)
        b.graphic(CLOSE, fw - 26 - 3, 6, 26, 23, FRAME, sprite(535), ops = listOf("Close"))
        // Side content: 318 minus / 50 minus, 10 from the right and bottom = 308,40 180x254.
        val sw = 180
        val sh = 254
        b.layer(SIDE, w - sw - 10, h - sh - 10, sw, sh, WINDOW)
        b.text(NAME, 0, 0, sw, 20, SIDE, fonts.p12, "---")
        b.layer(GFX_CONTAINER, (sw - 68) / 2, 20, 68, 68, SIDE)
        b.graphic(21, 0, 0, 68, 68, GFX_CONTAINER, sprite(1040), tiling = true)
        b.rect(22, 0, 0, 68, 68, GFX_CONTAINER, 0x000000)
        b.rect(23, 1, 1, 66, 66, GFX_CONTAINER, 0x303030)
        b.rect(NEIGHBOUR_N, 26, 0, 16, 2, GFX_CONTAINER, 0x9F0000, filled = true, hidden = true)
        b.rect(NEIGHBOUR_S, 26, 66, 16, 2, GFX_CONTAINER, 0x9F0000, filled = true, hidden = true)
        b.rect(NEIGHBOUR_E, 66, 26, 2, 16, GFX_CONTAINER, 0x9F0000, filled = true, hidden = true)
        b.rect(NEIGHBOUR_W, 0, 26, 2, 16, GFX_CONTAINER, 0x9F0000, filled = true, hidden = true)
        b.add(Comp(GFX, 5, 2, 2, 64, 64, GFX_CONTAINER, graphic = -1))
        b.text(HINT, 0, 142, sw, sh - 189, SIDE, fonts.p12, "Select a room on the map.")
        b.button(MOVE, 0, 90, 89, 25, SIDE, "Move", fonts.p12)
        b.button(ROTATE, sw - 89, 90, 89, 25, SIDE, "Rotate", fonts.p12)
        b.button(DELETE, 0, 117, 89, 25, SIDE, "Delete", fonts.p12)
        b.button(CANCEL, 0, sh - 25 - 22, 80, 25, SIDE, "Cancel", fonts.p12)
        b.button(DONE, sw - 80, sh - 25 - 22, 80, 25, SIDE, "Done", fonts.p12)
        b.layer(LEVEL_BUTTONS, 0, sh - 20, sw, 20, SIDE)
        b.button(DUNGEON, 0, 0, 56, 20, LEVEL_BUTTONS, "Dungeon", fonts.p12)
        b.button(GROUND, (sw - 50) / 2, 0, 50, 20, LEVEL_BUTTONS, "Ground", fonts.p12)
        b.button(UPSTAIRS, sw - 56, 0, 56, 20, LEVEL_BUTTONS, "Upstairs", fonts.p12)
        b.arrow(CLOCKWISE_BUTTON, sw - 25 - 13, 117, SIDE, "Clockwise", CLOCKWISE)
        b.arrow(ANTICLOCKWISE_BUTTON, sw - 25 - 50, 117, SIDE, "Counter-clockwise", ANTICLOCKWISE)
        for (row in 0 until CELLS) {
            for (col in 0 until CELLS) {
                val id = cell(col, row)
                b.layer(id, col * CELL, (CELLS - 1 - row) * CELL, CELL, CELL, MAP)
                b.rect(id + 1, 0, 0, CELL, CELL, id, SQUARE)
                b.add(Comp(id + CELL_ROOM, 5, 0, 0, CELL, CELL, id, graphic = -1))
                b.add(Comp(id + CELL_TICK, 5, 2, 2, 17, 17, id, hidden = true, graphic = TICK))
            }
        }
        return b.done(COUNT).map { c ->
            val k = c.id - CELL_FIRST
            when {
                k < 0 -> c
                k % CELL_STRIDE == 0 -> c.copy(onMouseOver = listOf(HOVER_TRANS_SCRIPT, hash(c.id + CELL_ROOM), HOVER_TRANS), onMouseLeave = listOf(HOVER_TRANS_SCRIPT, hash(c.id + CELL_ROOM), 0))
                k % CELL_STRIDE == 1 -> c.copy(onMouseOver = listOf(HOVER_COLOUR_SCRIPT, hash(c.id), HOVER_SQUARE), onMouseLeave = listOf(HOVER_COLOUR_SCRIPT, hash(c.id), SQUARE))
                else -> c
            }
        }
    }

    /** House Options 398 components 35-39: "View House", laid out as the arrival buttons 25/26 (pieces 176, 174, 183 + label). */
    fun houseOptions(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> =
        listOf(
            Comp(VIEW_HOUSE, 0, 93, 53, 84, 36, -1, ops = listOf("View House")),
            Comp(VIEW_HOUSE + 1, 5, 48, 0, 36, 36, VIEW_HOUSE, graphic = 176),
            Comp(VIEW_HOUSE + 2, 5, 0, 0, 36, 36, VIEW_HOUSE, graphic = 174),
            Comp(VIEW_HOUSE + 3, 5, 20, 0, 36, 36, VIEW_HOUSE, graphic = 183),
            Comp(VIEW_HOUSE + 4, 4, 9, 2, 66, 34, VIEW_HOUSE, font = fonts.p11, text = "View House", colour = ORANGE),
        )

    /** Encoder for the two small scripts: (opcode, operand) pairs; string operands for opcode 3. */
    private class Script(private val intArgs: Int, private val stringArgs: Int) {
        private val out = java.io.ByteArrayOutputStream()
        private var count = 0

        init {
            out.write(0) // no name
        }

        private fun u16(v: Int) {
            out.write(v ushr 8 and 0xFF)
            out.write(v and 0xFF)
        }

        private fun i32(v: Int) {
            u16(v ushr 16)
            u16(v and 0xFFFF)
        }

        fun op(opcode: Int, operand: Int = 0) {
            u16(opcode)
            if (opcode >= 150 || opcode == 21 || opcode == 38 || opcode == 39) out.write(operand and 0xFF) else i32(operand)
            count++
        }

        fun bytes(): ByteArray {
            i32(count)
            u16(intArgs) // int locals
            u16(stringArgs) // string locals
            u16(0) // long locals
            u16(intArgs)
            u16(stringArgs)
            u16(0)
            out.write(0) // switch table count
            u16(1) // switch section length
            return out.toByteArray()
        }
    }

    private const val PUSH_CONSTANT_INT = 0
    private const val BRANCH_EQUALS = 8
    private const val RETURN = 21
    private const val PUSH_INT_LOCAL = 33
    private const val PUSH_STRING_LOCAL = 35
    private const val IF_SETPOSITION = 2000
    private const val IF_SETSIZE = 2001
    private const val IF_SETGRAPHIC = 2105
    private const val IF_SET2DANGLE = 2106
    private const val IF_SETOP = 2300
    private const val IF_SETOPBASE = 2305
    private const val IF_CLEAROPS = 2307

    /** [GFX_SCRIPT] (int component, int sprite, int angle): IF_SETGRAPHIC + IF_SET2DANGLE. */
    fun gfxScript(): ByteArray =
        Script(3, 0).apply {
            op(PUSH_INT_LOCAL, 1)
            op(PUSH_INT_LOCAL, 0)
            op(IF_SETGRAPHIC)
            op(PUSH_INT_LOCAL, 2)
            op(PUSH_INT_LOCAL, 0)
            op(IF_SET2DANGLE)
            op(RETURN)
        }.bytes()

    /** [LAYOUT_SCRIPT] (int layer, int square, int room, int x, int y, int size): layer at x,y and layer/square/room size x size. */
    fun layoutScript(): ByteArray =
        Script(6, 0).apply {
            op(PUSH_INT_LOCAL, 3)
            op(PUSH_INT_LOCAL, 4)
            op(PUSH_CONSTANT_INT, 0)
            op(PUSH_CONSTANT_INT, 0)
            op(PUSH_INT_LOCAL, 0)
            op(IF_SETPOSITION)
            for (comp in 0..2) {
                op(PUSH_INT_LOCAL, 5)
                op(PUSH_INT_LOCAL, 5)
                op(PUSH_CONSTANT_INT, 0)
                op(PUSH_CONSTANT_INT, 0)
                op(PUSH_INT_LOCAL, comp)
                op(IF_SETSIZE)
            }
            op(RETURN)
        }.bytes()

    /** [OPS_SCRIPT] (int component, int hasOp, string op, string opbase): IF_CLEAROPS, then op 1 + opbase when hasOp != 0. */
    fun opsScript(): ByteArray =
        Script(2, 2).apply {
            op(PUSH_INT_LOCAL, 0)
            op(IF_CLEAROPS)
            op(PUSH_INT_LOCAL, 1)
            op(PUSH_CONSTANT_INT, 0)
            op(BRANCH_EQUALS, 7) // no op: skip the seven instructions below, straight to RETURN
            op(PUSH_STRING_LOCAL, 0)
            op(PUSH_CONSTANT_INT, 1)
            op(PUSH_INT_LOCAL, 0)
            op(IF_SETOP)
            op(PUSH_STRING_LOCAL, 1)
            op(PUSH_INT_LOCAL, 0)
            op(IF_SETOPBASE)
            op(RETURN)
        }.bytes()

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        // --hover: only the map cells' layer and square (their mouse hooks); everything else of the window stays as it is.
        val hoverOnly = "--hover" in args
        val previous = args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val fonts: LootKeyInterfaceImportTool.Fonts
        val mutations = mutableListOf<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val source = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            if (previous.isEmpty()) {
                require(library.index(INDEX_INTERFACES).archive(VIEWER) == null) { "interface $VIEWER already exists" }
                OSRS_SPRITES.indices.forEach { require(library.index(INDEX_SPRITES).archive(SPRITE_FIRST + it) == null) { "sprite ${SPRITE_FIRST + it} already exists" } }
                listOf(GFX_SCRIPT, OPS_SCRIPT).forEach { require(library.index(INDEX_CLIENTSCRIPTS).archive(it) == null) { "clientscript $it already exists" } }
                val files = library.index(INDEX_INTERFACES).archive(HOUSE_OPTIONS)!!.fileIds()
                require(files.size == HOUSE_OPTIONS_OLD_COUNT && files.max() == HOUSE_OPTIONS_OLD_COUNT - 1) { "House Options $HOUSE_OPTIONS changed: ${files.size} components" }
            }
            if (!hoverOnly) OSRS_SPRITES.forEachIndexed { i, osrs ->
                val bytes = source.file(INDEX_SPRITES, osrs, 0) ?: error("OSRS sprite $osrs missing")
                mutations +=
                    CacheMutation(
                        INDEX_SPRITES, SPRITE_FIRST + i, 0, bytes, "sprite osrs:$osrs -> 667:${SPRITE_FIRST + i}",
                        expectedCurrentSha1 = previous["idx${INDEX_SPRITES}_grp${SPRITE_FIRST + i}_file0"],
                    )
            }
        } finally {
            library.close()
            source.close()
        }
        viewer(fonts).filter { c -> !hoverOnly || (c.id >= CELL_FIRST && (c.id - CELL_FIRST) % CELL_STRIDE <= 1) }.forEach { c ->
            mutations +=
                CacheMutation(
                    INDEX_INTERFACES, VIEWER, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $VIEWER:${c.id}",
                    expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${VIEWER}_file${c.id}"],
                )
        }
        if (!hoverOnly) houseOptions(fonts).forEach { c ->
            mutations +=
                CacheMutation(
                    INDEX_INTERFACES, HOUSE_OPTIONS, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $HOUSE_OPTIONS:${c.id} View House",
                    expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${HOUSE_OPTIONS}_file${c.id}"],
                )
        }
        // LAYOUT_SCRIPT came after the first apply (tx-20261128-191650): new unless an earlier journal already wrote it.
        if (!hoverOnly && previous["idx${INDEX_CLIENTSCRIPTS}_grp${LAYOUT_SCRIPT}_file0"] == null) {
            val check = CacheLibrary(OsrsItemImportTool.TARGETS[0])
            try {
                require(check.index(INDEX_CLIENTSCRIPTS).archive(LAYOUT_SCRIPT) == null) { "clientscript $LAYOUT_SCRIPT already exists" }
            } finally {
                check.close()
            }
        }
        if (!hoverOnly) listOf(GFX_SCRIPT to gfxScript(), OPS_SCRIPT to opsScript(), LAYOUT_SCRIPT to layoutScript()).forEach { (id, bytes) ->
            mutations +=
                CacheMutation(
                    INDEX_CLIENTSCRIPTS, id, 0, bytes, "clientscript $id (house viewer)",
                    expectedCurrentSha1 = previous["idx${INDEX_CLIENTSCRIPTS}_grp${id}_file0"],
                )
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $VIEWER, House Options $HOUSE_OPTIONS:$VIEW_HOUSE.., sprites $SPRITE_FIRST.., scripts $GFX_SCRIPT/$OPS_SCRIPT")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
