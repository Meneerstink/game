package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File
import javax.imageio.ImageIO

/**
 * SIGIL-INFO-UI (owner design 2026-11-21, screens/SIGILS/mock/sigil_venster_v3.png, team/dossiers/GOEDGEKEURDE-ONTWERPEN.txt): the
 * "Attuned Sigils" window - the OSRS Adventure Paths frame (504 x 320, OSRS size; was 500 x 334) with three columns Slot 1 / 2 / 3. A filled slot shows the
 * sigil's picture (its skull by tier x kind with its own icon, as the OSRS window draws it), name, type, tier, the wiki effect
 * text and an Unattune button; an empty slot shows the red cross and the wiki's "Look out for sigils" line.
 *
 * Its own interface and its own sprite range: the N108 art takes its sprite ids from the SORTED manifest (8600..8767) and the ids
 * right after it belong to other imports (census 2026-11-21: sprites 8600..9110 and interfaces ..1240 are in the cache), so these
 * sprites start at [SPRITE_BASE] in the fixed order of [SPRITES] - append only, never reorder.
 *
 * Art: data/art/sigils at 1x - frame, columns, button and cross by screens/SIGILS/mock/make_sigil_art.py; the 65 sigil pictures by
 * make_sigil_slots.py (skull = OSRS cache sprites 3503-3511 by OUR tier and kind, icon = the OSRS Wiki's "Sigil of X icon"). Dry run by default; `--apply` writes through a
 * [CacheTransaction] (stop the test server and the file server first). `--art <dir>` reads the pictures from another checkout.
 */
object AttunedSigilsInterfaceImportTool {
    /** First free interface (census 2026-11-21: 1240 Combat Brackets is the last one). */
    const val INTERFACE_ID = 1241

    /** First free sprite (census 2026-11-21: 9110 is the last one). */
    const val SPRITE_BASE = 9111

    /** The sigils S01..S65 (Sigil.number) of the first import, in the range from [SPRITE_BASE]. */
    const val SIGILS = 65

    /** Sprite names in id order. NEVER GROWS: the id right after it (9183) belongs to another import (Call follower whistle). */
    val SPRITES: List<String> =
        listOf("bg", "col_combat", "col_utility", "col_skilling", "col_empty", "btn", "cross") +
            (1..SIGILS).map { "sigil_%02d".format(it) }

    /**
     * SIGIL-FERAL-FIGHTER (04-12): sprites added later live in their own range (census 04-12: 9289 is the last sprite).
     * APPEND ONLY.
     */
    const val EXTRA_SPRITE_BASE = 9290
    val EXTRA_SPRITES: List<String> = listOf("sigil_66")

    /** Every sigil number that has a picture. */
    val PICTURED: IntRange = 1..(SIGILS + EXTRA_SPRITES.count { it.startsWith("sigil_") })

    fun spriteId(name: String): Int {
        val i = SPRITES.indexOf(name)
        if (i >= 0) return SPRITE_BASE + i
        val e = EXTRA_SPRITES.indexOf(name)
        require(e >= 0) { "sprite '$name' is not in the sigil art" }
        return EXTRA_SPRITE_BASE + e
    }

    /** The picture of sigil [number] (1..[SIGILS]): its skull with its icon. */
    fun sigil(number: Int): Int = spriteId("sigil_%02d".format(number))

    /** The column fill of a kind, or the grey one of an empty slot. */
    fun column(kind: String?): Int = spriteId("col_${kind?.lowercase() ?: "empty"}")

    /**
     * Component ids and window pixels. SIGIL-VENSTER-OSRS (owner 04-12, his photo of the OSRS window = video B0aty 1cCnKkMGLPc 2:58,
     * work/claude-scripts/bewijs/dmm-video-0412/attuned-sigils-venster.png): the OSRS layout replaces the three-column design of 21-11.
     * Top: a scrolling LIST of sigils, one row each (item icon, orange "Combat: Sigil of X", the effect text, a stone button with a
     * green label: "Select" for the free starting sigil, "Attune" for an unattuned sigil the player carries). Bottom: the three
     * SLOTS ("Slot 1/2/3", the big red cross of an empty slot; a filled one shows its picture, name, type, tier, effect and
     * Unattune), with their own scrollbar. Art: make_sigil_bg_osrs.py (bg), make_sigil_66.py (Feral Fighter picture).
     */
    object AS {
        const val WINDOW = 1
        const val BG = 2
        const val CLOSE = 3
        const val TITLE = 4
        const val LIST = 5
        const val LIST_BAR = 6
        const val SLOTS_LAYER = 7
        const val SLOTS_BAR = 8
        const val ROW_FIRST = 9
        const val ROW_STRIDE = 8
        const val ROWS = 10
        const val SLOT_FIRST = ROW_FIRST + ROWS * ROW_STRIDE
        const val SLOT_STRIDE = 10
        const val SLOTS = 3
        const val COUNT = SLOT_FIRST + SLOTS * SLOT_STRIDE

        // per row (inside LIST)
        const val R_BG = 0 // filled rectangle, alternating shade
        const val R_ICON = 1 // the sigil's item icon (IF_SETITEM)
        const val R_TITLE = 2
        const val R_TEXT = 3
        const val R_BUTTON = 4
        const val R_BUTTON_TEXT = 5
        const val R_HIT_SELECT = 6 // "Select": the free starting sigil
        const val R_HIT_UNATTUNE = 7 // "Unselect": an attuned sigil (the item option's rules)

        // per slot (inside SLOTS_LAYER)
        const val S_HEAD = 0
        const val S_PICTURE = 1 // the sigil's picture, or the red cross of an empty slot
        const val S_NAME = 2
        const val S_TYPE = 3
        const val S_TIER = 4
        const val S_EFFECT = 5
        const val S_BUTTON = 6
        const val S_BUTTON_TEXT = 7
        const val S_BUTTON_HIT = 8
        const val S_HINT = 9

        // window pixels (make_sigil_bg_osrs.py). INTERFACES-OSRS-GROOTTE 28 (owner 09-12 15:3x 'Naar OSRS-maat'): the window is the
        // OSRS size 504 x 320 (OpenRS2 2686 719:1; was 500 x 334): list 203 high (was 207), slot row 66 (was 76), 4 px wider.
        const val WIN_W = 504
        const val WIN_H = 320
        const val IN_X = 11
        const val LIST_Y = 37
        // SPELER-20261206-2 (owner 06-12 klikvraag 'Ja, zo'): 3 sigils fit without a scrollbar (the list was 159 high); the slot row
        // below with a small picture and the name beside it.
        const val LIST_H = 203
        const val SLOTS_Y = 246
        const val SLOTS_H = 66
        const val IN_W = 466
        const val BAR_X = 478

        // a row
        const val ROW_MIN_H = 44
        const val ICON_X = 12
        const val TITLE_X = 58
        const val TEXT_W = 290 // the title (left of the button)
        const val BTN_Y = 2 // the button sits on the title line, top right
        const val TEXT_Y = 26 // the effect text below the title line, the full width
        const val TEXT_FULL_W = IN_W - TITLE_X - 10
        const val BTN_W = 96
        const val BTN_H = 24
        const val BTN_X = IN_W - BTN_W - 10
        const val LINE_P12 = 14
        const val LINE_P11 = 13

        // a slot column
        const val COL_W = 154
        const val COL_STEP = 155
        const val HEAD_Y = 3
        const val CROSS = 44
        const val CROSS_Y = 20
        const val PICTURE_W = 40 // the 76x81 art drawn scaled (InterfaceManager: a graphic is scaled to its component size)
        const val PICTURE_H = 43
        const val PICTURE_X = 10
        const val PICTURE_Y = 20
        const val NAME_X = PICTURE_X + PICTURE_W + 6
        const val NAME_Y = 19
        const val NAME_W = COL_W - NAME_X - 4
        const val EFFECT_W = COL_W - 12
        const val SLOT_BTN_W = 96

        fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE

        fun slot(i: Int) = SLOT_FIRST + i * SLOT_STRIDE

        /** A column's left edge inside [SLOTS_LAYER]. */
        fun colX(i: Int) = i * COL_STEP
    }

    private const val TYPE_LAYER = 0
    private const val TYPE_GRAPHIC = 5
    const val ORANGE = 0xFF981F
    const val WHITE = 0xFFFFFF
    const val BUTTON_TEXT = 0xDFDFDF
    /** The OSRS window's text colours (video 2:58): effect text a lighter orange, the button label green, an empty line grey. */
    const val TEXT = 0xFFB040
    const val GREEN = 0x1FAF1F
    const val GREY_TEXT = 0x9A9083
    const val ROW_LIGHT = 0x4E4538
    const val ROW_DARK = 0x443C30

    private fun Builder.g(
        id: Int,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        sprite: String,
        hidden: Boolean = false,
        parent: Int = AS.WINDOW,
    ) = add(Comp(id, TYPE_GRAPHIC, x, y, w, h, parent, hidden = hidden, graphic = spriteId(sprite)))

    fun window(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.add(Comp(0, TYPE_LAYER, 0, 0, 0, 0, -1, resizeX = 1, resizeY = 1))
        b.add(Comp(AS.WINDOW, TYPE_LAYER, 0, 0, AS.WIN_W, AS.WIN_H, 0, reposX = 1, reposY = 1))
        b.g(AS.BG, 0, 0, AS.WIN_W, AS.WIN_H, "bg")
        b.layer(AS.CLOSE, AS.WIN_W - 30, 4, 26, 24, AS.WINDOW, ops = listOf("Close"))
        b.text(AS.TITLE, 0, 10, AS.WIN_W, 16, AS.WINDOW, fonts.b12, "Attuned Sigils", colour = ORANGE, alignX = 1, alignY = 0)
        b.layer(AS.LIST, AS.IN_X, AS.LIST_Y, AS.IN_W, AS.LIST_H, AS.WINDOW)
        b.scrollbarFor(AS.LIST_BAR, AS.BAR_X, AS.LIST_Y, AS.LIST_H, AS.WINDOW, INTERFACE_ID, AS.LIST)
        b.layer(AS.SLOTS_LAYER, AS.IN_X, AS.SLOTS_Y, AS.IN_W, AS.SLOTS_H, AS.WINDOW)
        b.scrollbarFor(AS.SLOTS_BAR, AS.BAR_X, AS.SLOTS_Y, AS.SLOTS_H, AS.WINDOW, INTERFACE_ID, AS.SLOTS_LAYER)
        for (i in 0 until AS.ROWS) {
            val base = AS.row(i)
            val y = i * AS.ROW_MIN_H
            b.rect(base + AS.R_BG, 0, y, AS.IN_W, AS.ROW_MIN_H, AS.LIST, if (i % 2 == 0) ROW_LIGHT else ROW_DARK, filled = true, hidden = true)
            b.item(base + AS.R_ICON, AS.ICON_X, y + 12, AS.LIST, ops = emptyList(), outline = 0, hidden = true)
            b.text(base + AS.R_TITLE, AS.TITLE_X, y + 4, AS.TEXT_W, 16, AS.LIST, fonts.p12, "", colour = ORANGE, alignX = 0, alignY = 0, hidden = true)
            b.text(base + AS.R_TEXT, AS.TITLE_X, y + AS.TEXT_Y, AS.TEXT_FULL_W, 4 * AS.LINE_P11, AS.LIST, fonts.p11, "", colour = TEXT, alignX = 0, alignY = 0, lineHeight = AS.LINE_P11, hidden = true)
            b.g(base + AS.R_BUTTON, AS.BTN_X, y + AS.BTN_Y, AS.BTN_W, AS.BTN_H, "btn", hidden = true, parent = AS.LIST)
            b.text(base + AS.R_BUTTON_TEXT, AS.BTN_X, y + AS.BTN_Y + 5, AS.BTN_W, 14, AS.LIST, fonts.p12, "Select", colour = GREEN, alignX = 1, alignY = 0, hidden = true)
            b.layer(base + AS.R_HIT_SELECT, AS.BTN_X, y + AS.BTN_Y, AS.BTN_W, AS.BTN_H, AS.LIST, hidden = true, ops = listOf("Select"))
            b.layer(base + AS.R_HIT_UNATTUNE, AS.BTN_X, y + AS.BTN_Y, AS.BTN_W, AS.BTN_H, AS.LIST, hidden = true, ops = listOf("Unselect")) // owner 04-12: OSRS hover text Select / Unselect (SPELER-20261204-11)
        }
        for (i in 0 until AS.SLOTS) {
            val base = AS.slot(i)
            val x = AS.colX(i)
            b.text(base + AS.S_HEAD, x, AS.HEAD_Y, AS.COL_W, 16, AS.SLOTS_LAYER, fonts.b12, "Slot ${i + 1}", colour = ORANGE, alignX = 1, alignY = 0)
            b.g(base + AS.S_PICTURE, x + (AS.COL_W - AS.CROSS) / 2, AS.CROSS_Y, AS.CROSS, AS.CROSS, "cross", parent = AS.SLOTS_LAYER)
            b.text(base + AS.S_NAME, x + AS.NAME_X, AS.NAME_Y, AS.NAME_W, 3 * AS.LINE_P12 + 2, AS.SLOTS_LAYER, fonts.p12, "", colour = ORANGE, alignX = 0, alignY = 1, lineHeight = AS.LINE_P12, hidden = true)
            b.text(base + AS.S_TYPE, x, AS.NAME_Y + 19, AS.COL_W, 14, AS.SLOTS_LAYER, fonts.p11, "", colour = ORANGE, alignX = 1, alignY = 0, hidden = true)
            b.text(base + AS.S_TIER, x, AS.NAME_Y + 32, AS.COL_W, 14, AS.SLOTS_LAYER, fonts.p11, "", colour = ORANGE, alignX = 1, alignY = 0, hidden = true)
            b.text(base + AS.S_EFFECT, x + 6, AS.NAME_Y + 49, AS.EFFECT_W, 6 * AS.LINE_P11, AS.SLOTS_LAYER, fonts.p11, "", colour = TEXT, alignX = 1, alignY = 0, lineHeight = AS.LINE_P11, hidden = true)
            val bx = x + (AS.COL_W - AS.SLOT_BTN_W) / 2
            b.g(base + AS.S_BUTTON, bx, 0, AS.SLOT_BTN_W, AS.BTN_H, "btn", hidden = true, parent = AS.SLOTS_LAYER)
            b.text(base + AS.S_BUTTON_TEXT, bx, 5, AS.SLOT_BTN_W, 14, AS.SLOTS_LAYER, fonts.p11, "Unselect", colour = BUTTON_TEXT, alignX = 1, alignY = 0, hidden = true)
            b.layer(base + AS.S_BUTTON_HIT, bx, 0, AS.SLOT_BTN_W, AS.BTN_H, AS.SLOTS_LAYER, hidden = true, ops = listOf("Unselect"))
            b.text(base + AS.S_HINT, x + 6, AS.CROSS_Y + AS.CROSS + 2, AS.EFFECT_W, 2 * AS.LINE_P11 + 2, AS.SLOTS_LAYER, fonts.p11, "", colour = GREY_TEXT, alignX = 1, alignY = 0, lineHeight = AS.LINE_P11, hidden = true)
        }
        return b.list.sortedBy { it.id }.also { list ->
            require(list.size == AS.COUNT && list.withIndex().all { (i, c) -> c.id == i }) { "component ids are not 0..${AS.COUNT - 1}" }
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val art = args.indexOf("--art").let { if (it >= 0) args[it + 1] else RspsPaths.data("art/sigils") }
        val index = DeathsOfficeInterfaceImportTool.INDEX_INTERFACES
        val spritesIndex = DeathsOfficeInterfaceImportTool.INDEX_SPRITES
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val fonts: LootKeyInterfaceImportTool.Fonts
        val current: Map<Int, String>
        val currentSprites = HashMap<Int, String>()
        try {
            fonts = LootKeyInterfaceImportTool.fonts(library)
            val files = library.index(index).archive(INTERFACE_ID)?.fileIds()?.toList() ?: emptyList()
            current = files.associateWith { f -> CacheItemProbeTool.sha1(library.data(index, INTERFACE_ID, f)!!) }
            SPRITES.indices.forEach { i ->
                library.data(spritesIndex, SPRITE_BASE + i, 0)?.let { currentSprites[SPRITE_BASE + i] = CacheItemProbeTool.sha1(it) }
            }
            val extraNow = HashMap<Int, String>()
            EXTRA_SPRITES.indices.forEach { i ->
                library.data(spritesIndex, EXTRA_SPRITE_BASE + i, 0)?.let { extraNow[EXTRA_SPRITE_BASE + i] = CacheItemProbeTool.sha1(it) }
            }
            // The extra range: a first write must land on free ids (nothing at or after EXTRA_SPRITE_BASE), a re-write only on its own.
            val lastSprite = library.index(spritesIndex).archiveIds().maxOrNull() ?: -1
            if (extraNow.isEmpty()) require(lastSprite < EXTRA_SPRITE_BASE) { "sprite $EXTRA_SPRITE_BASE is not free (last $lastSprite)" }
            currentSprites.putAll(extraNow)
            val last = library.index(spritesIndex).archiveIds().maxOrNull() ?: -1
            val lastInterface = library.index(index).archiveIds().maxOrNull() ?: -1
            println("CENSUS last sprite=$last last interface=$lastInterface | this import: interface $INTERFACE_ID (${current.size} files now), sprites $SPRITE_BASE..${SPRITE_BASE + SPRITES.size - 1} (${currentSprites.size} now)")
            // A first import must land on free ids; a re-import may only replace its own.
            if (current.isEmpty()) require(lastInterface < INTERFACE_ID) { "interface $INTERFACE_ID is not free (last $lastInterface)" }
            if (currentSprites.isEmpty()) require(last < SPRITE_BASE) { "sprite $SPRITE_BASE is not free (last $last)" }
            // Only the base range counts here: the extra range (EXTRA_SPRITE_BASE) is checked above (04-12: 73 = 72 + sigil_66 blocked a re-import).
            val baseNow = currentSprites.keys.count { it in SPRITE_BASE until SPRITE_BASE + SPRITES.size }
            require(last <= SPRITE_BASE + SPRITES.size - 1 || baseNow == SPRITES.size) { "another import took sprites after $SPRITE_BASE; move new sprites behind it" }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        SPRITES.forEachIndexed { i, name ->
            val image = ImageIO.read(File("$art/$name.png")) ?: error("missing $art/$name.png")
            mutations += CacheMutation(spritesIndex, SPRITE_BASE + i, 0, StoreArtTool.encode(image), "sigil sprite $name -> ${SPRITE_BASE + i}", expectedCurrentSha1 = currentSprites[SPRITE_BASE + i])
        }
        EXTRA_SPRITES.forEachIndexed { i, name ->
            val image = ImageIO.read(File("$art/$name.png")) ?: error("missing $art/$name.png")
            val id = EXTRA_SPRITE_BASE + i
            mutations += CacheMutation(spritesIndex, id, 0, StoreArtTool.encode(image), "sigil sprite $name -> $id", expectedCurrentSha1 = currentSprites[id])
        }
        val comps = window(fonts)
        comps.forEach { c ->
            mutations += CacheMutation(index, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}", expectedCurrentSha1 = current[c.id])
        }
        current.keys.filter { it >= comps.size }.sorted().forEach { f ->
            mutations += CacheMutation(index, INTERFACE_ID, f, null, "interface $INTERFACE_ID:$f (old layout)", expectedCurrentSha1 = current[f])
        }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.take(20).forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID (${comps.size} components) and sprites $SPRITE_BASE..${SPRITE_BASE + SPRITES.size - 1}")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
