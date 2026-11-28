package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * WERKBANK-GUI + LESSENAAR-GUI (owner 2026-11-28 22:0x, design v3 approved: screens/WERKBANK-GUI/mock/werkbank_lessenaar_v3.png;
 * 'Werkbank zonder Make-knop'): two Construction screens instead of the chat menus, revision-667 if3 interfaces through the same
 * transactional, both-caches route, steelborder frame and v2 stone buttons as [PohBuildInterfaceImportTool].
 *
 *  - [WORKBENCH] the OSRS 397 frame "Furniture Creation Menu" (512x334, Kronos rev-184 cache): "Select a furniture category to see
 *    more", the categories on the left as stone buttons (a picked one is pressed in = the v2_stone_button_in pieces shown), the
 *    pieces of that category on the right (icon, "Name (Lvl N)", materials); a click on a piece makes its flatpack (OSRS: no
 *    confirm button).
 *  - [LECTERN] OSRS 403 `teletabs_craft_if` "Spell Tablets" (456x302, `[clientscript,teletab_steelborder]`): tablet buttons 120x45
 *    in 3 columns (icon 36x32 at 5, name p11 right of it; a picked one pressed in, again = released), the box below with the
 *    ingredients (soft clay + runes, item counts for the chosen amount), "<Tablet>: Level N" and "Create", and on the right the
 *    amount buttons 1 / 5 / 10 / X / All (37x37, the chosen one pressed in).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.PohCraftInterfaceImportTool [--apply] [--replace-from-journal=<tx>]`
 * with the servers stopped. The two interface ids are the first free ones at the first run (kept by a re-run through the journal).
 */
object PohCraftInterfaceImportTool {
    /** Interface ids: counted at the first run (2026-11-28: the first two free after 1255 (House Viewer)), fixed here once applied. */
    const val WORKBENCH = 1256
    const val LECTERN = 1257

    const val INDEX_INTERFACES = 3
    const val LILAC = 0xCCCCFF
    const val ORANGE = 0xFF981F
    private const val STONE_IN = 921
    private const val STONE_OUT = 929

    /** A stone button that can show pressed: +0 layer (clickable), +1..+9 out pieces, +10 in-layer (hidden), +11..+19 in pieces. */
    const val BUTTON_IN = 10
    const val BUTTON_SIZE = 20

    object Bench {
        const val WIDTH = 512
        const val HEIGHT = 334
        const val HEADER = 14
        const val LEFT_BOX = 15 // +0 outer, +1 inner rectangle
        const val LEFT_LIST = 17
        const val LEFT_SCROLL = 18
        const val RIGHT_BOX = 19
        const val RIGHT_LIST = 21
        const val RIGHT_SCROLL = 22
        const val CAT_FIRST = 23
        const val CATS = 20

        /** Category: the stone button (+0..+19), +20 icon, +21 name. */
        const val CAT_STRIDE = BUTTON_SIZE + 2
        const val CAT_ICON = BUTTON_SIZE
        const val CAT_NAME = BUTTON_SIZE + 1
        const val CAT_W = 176
        const val ROW_H = 41
        const val ROW_STEP = 43
        const val LIST_TOP = 68
        const val LIST_H = 248

        fun cat(i: Int) = CAT_FIRST + i * CAT_STRIDE

        val PIECE_FIRST = CAT_FIRST + CATS * CAT_STRIDE
        const val PIECES = 16

        /** Piece: +0 layer (op Make), +1..+9 out pieces, +10 icon, +11 name, +12 materials. */
        const val PIECE_STRIDE = 13
        const val PIECE_ICON = 10
        const val PIECE_NAME = 11
        const val PIECE_MATERIALS = 12
        const val PIECE_W = 254

        fun piece(i: Int) = PIECE_FIRST + i * PIECE_STRIDE

        val COUNT: Int get() = PIECE_FIRST + PIECES * PIECE_STRIDE
    }

    object Lectern {
        const val WIDTH = 456
        const val HEIGHT = 302
        const val TAB_BOX = 14 // +0 outer, +1 inner
        const val TAB_LIST = 16
        const val TAB_SCROLL = 17
        const val RUNE_BACK = 18
        const val RUNE_BOX = 19 // +0 outer, +1 inner
        const val LEVEL = 21
        const val INGREDIENT_FIRST = 22
        const val INGREDIENTS = 5
        val CREATE = INGREDIENT_FIRST + INGREDIENTS // +0 layer, +1..+9 pieces, +10 text
        val CREATE_TEXT get() = CREATE + 10
        val AMOUNT_FIRST get() = CREATE + 11
        val AMOUNTS = listOf("1", "5", "10", "X", "All")

        /** Amount: the stone button (+0..+19), +20 label. */
        const val AMOUNT_STRIDE = BUTTON_SIZE + 1

        fun amount(i: Int) = AMOUNT_FIRST + i * AMOUNT_STRIDE

        val TAB_FIRST get() = AMOUNT_FIRST + AMOUNTS.size * AMOUNT_STRIDE
        const val TABS = 15

        /** Tablet: the stone button (+0..+19), +20 icon, +21 name. */
        const val TAB_STRIDE = BUTTON_SIZE + 2
        const val TAB_ICON = BUTTON_SIZE
        const val TAB_NAME = BUTTON_SIZE + 1
        const val TAB_W = 120
        const val TAB_H = 45

        fun tab(i: Int) = TAB_FIRST + i * TAB_STRIDE

        // content area (11, 40, 434, 251): tablets 392x151 at the top, the rune box 392x95 at the bottom, amounts on the right
        const val CX = 11
        const val CY = 40
        const val TABS_W = 392
        const val TABS_H = 151
        const val BOX_Y = CY + 251 - 95
        const val BOX_H = 95

        val COUNT: Int get() = TAB_FIRST + TABS * TAB_STRIDE
    }

    private fun Builder.thinbox(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int) {
        rect(id, x, y, w, h, parent, 0x0E0E0C)
        rect(id + 1, x + 1, y + 1, w - 2, h - 2, parent, 0x474745)
    }

    /** [BUTTON_SIZE] components from [base]: a clickable layer with the out pieces and a hidden pressed-in layer. */
    private fun Builder.pressButton(base: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, op: String, hidden: Boolean = false) {
        layer(base, x, y, w, h, parent, hidden = hidden, ops = listOf(op))
        stoneButton(base + 1, w, h, base, STONE_OUT)
        layer(base + BUTTON_IN, 0, 0, w, h, base, hidden = true)
        stoneButton(base + BUTTON_IN + 1, w, h, base + BUTTON_IN, STONE_IN)
    }

    fun workbench(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val c = Bench
        val w = DeathsOfficeInterfaceImportTool.WINDOW
        val b = Builder(fonts)
        b.frame(c.WIDTH, c.HEIGHT, "Furniture Creation Menu")
        b.text(c.HEADER, 0, 42, c.WIDTH, 18, w, fonts.p12, "Select a furniture category to see more")
        b.thinbox(c.LEFT_BOX, 14, 66, 202, 252, w)
        b.layer(c.LEFT_LIST, 16, c.LIST_TOP, 180, c.LIST_H, w)
        b.scrollbarFor(c.LEFT_SCROLL, 198, c.LIST_TOP, c.LIST_H, w, WORKBENCH, c.LEFT_LIST)
        b.thinbox(c.RIGHT_BOX, 222, 66, 276, 252, w)
        b.layer(c.RIGHT_LIST, 224, c.LIST_TOP, 256, c.LIST_H, w)
        b.scrollbarFor(c.RIGHT_SCROLL, 480, c.LIST_TOP, c.LIST_H, w, WORKBENCH, c.RIGHT_LIST)
        for (i in 0 until c.CATS) {
            val base = c.cat(i)
            b.pressButton(base, 1, 1 + i * c.ROW_STEP, c.CAT_W, c.ROW_H, c.LEFT_LIST, "Select", hidden = true)
            b.item(base + c.CAT_ICON, 4, 4, base, emptyList(), outline = 1, hidden = false)
            b.text(base + c.CAT_NAME, 46, 0, c.CAT_W - 50, c.ROW_H, base, fonts.p12, "", colour = LILAC, alignX = 0, alignY = 1)
        }
        for (i in 0 until c.PIECES) {
            val base = c.piece(i)
            b.layer(base, 1, 1 + i * c.ROW_STEP, c.PIECE_W - 2, c.ROW_H, c.RIGHT_LIST, hidden = true, ops = listOf("Make"))
            b.stoneButton(base + 1, c.PIECE_W - 2, c.ROW_H, base, STONE_OUT)
            b.item(base + c.PIECE_ICON, 4, 4, base, emptyList(), outline = 1, hidden = false)
            b.text(base + c.PIECE_NAME, 46, 4, c.PIECE_W - 52, 14, base, fonts.p11, "", alignX = 0, alignY = 0)
            b.text(base + c.PIECE_MATERIALS, 46, 20, c.PIECE_W - 52, 14, base, fonts.p11, "", colour = LILAC, alignX = 0, alignY = 0)
        }
        return b.done(c.COUNT)
    }

    fun lectern(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val c = Lectern
        val w = DeathsOfficeInterfaceImportTool.WINDOW
        val b = Builder(fonts)
        b.frame(c.WIDTH, c.HEIGHT, "Spell Tablets")
        b.thinbox(c.TAB_BOX, c.CX, c.CY, c.TABS_W, c.TABS_H, w)
        b.layer(c.TAB_LIST, c.CX + 2, c.CY + 2, c.TABS_W - 20, c.TABS_H - 4, w)
        b.scrollbarFor(c.TAB_SCROLL, c.CX + c.TABS_W - 18, c.CY + 2, c.TABS_H - 4, w, LECTERN, c.TAB_LIST)
        b.graphic(c.RUNE_BACK, c.CX + 1, c.BOX_Y + 1, c.TABS_W - 2, c.BOX_H - 2, w, DeathsOfficeInterfaceImportTool.sprite(297), tiling = true)
        b.thinbox(c.RUNE_BOX, c.CX, c.BOX_Y, c.TABS_W, c.BOX_H, w)
        b.text(c.LEVEL, c.CX + 6, c.BOX_Y + c.BOX_H - 34, c.TABS_W - 122, 28, w, fonts.p12, "Select a tablet", alignX = 0, alignY = 1)
        for (i in 0 until c.INGREDIENTS) b.item(c.INGREDIENT_FIRST + i, c.CX + 20 + i * 46, c.BOX_Y + 10, w, emptyList(), outline = 1, hidden = true)
        val cx = c.CX + c.TABS_W - 110
        val cy = c.BOX_Y + c.BOX_H - 34
        b.layer(c.CREATE, cx, cy, 104, 28, w, ops = listOf("Create"))
        b.stoneButton(c.CREATE + 1, 104, 28, c.CREATE, STONE_OUT)
        b.text(c.CREATE_TEXT, 0, 0, 104, 28, c.CREATE, fonts.p12, "<col=9f9f9f>---</col>")
        c.AMOUNTS.forEachIndexed { j, label ->
            val base = c.amount(j)
            b.pressButton(base, c.CX + 434 - 37, c.CY + j * 41, 37, 37, w, label)
            b.text(base + BUTTON_SIZE, 0, 0, 37, 37, base, fonts.p12, label)
        }
        for (i in 0 until c.TABS) {
            val base = c.tab(i)
            b.pressButton(base, 2 + (i % 3) * 123, 2 + (i / 3) * 48, c.TAB_W, c.TAB_H, c.TAB_LIST, "Select", hidden = true)
            b.item(base + c.TAB_ICON, 5, 6, base, emptyList(), outline = 1, hidden = false)
            b.text(base + c.TAB_NAME, 44, 0, c.TAB_W - 48, c.TAB_H, base, fonts.p11, "")
        }
        return b.done(c.COUNT)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val previous = args.firstOrNull { it.startsWith("--replace-from-journal=") }?.substringAfter('=')?.let(LootKeyInterfaceImportTool::journalIntendedSha1s) ?: emptyMap()
        val fonts: LootKeyInterfaceImportTool.Fonts
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            if (previous.isEmpty()) {
                val max = library.index(INDEX_INTERFACES).archiveIds().maxOrNull() ?: -1
                require(max + 1 == WORKBENCH) { "first free interface is ${max + 1}, the tool has $WORKBENCH - fix the constants" }
            }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        listOf(WORKBENCH to workbench(fonts), LECTERN to lectern(fonts)).forEach { (interfaceId, comps) ->
            comps.forEach { c ->
                mutations +=
                    CacheMutation(
                        INDEX_INTERFACES, interfaceId, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $interfaceId:${c.id} type=${c.type}",
                        expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${interfaceId}_file${c.id}"],
                    )
            }
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interfaces $WORKBENCH / $LECTERN")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
