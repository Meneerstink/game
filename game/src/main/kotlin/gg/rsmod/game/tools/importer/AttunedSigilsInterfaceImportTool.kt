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
     * SIGIL-1OP1-OSRS (owner 18-12 'ja 1 op 1 overnemen', his picture = OSRS newspost 2023-08-16 SigilInterface.png): component ids and
     * pixels of OSRS interface 719 deadman_sigils, from the OSRS source (import-source/donors/github-2811/Joshua-F_osrs-dumps rev 243:
     * deadman_sigils.if3, [proc,deadman_sigils_draw|buildoffer|buildslot|applysize]). OSRS builds the rows with cc_create; this cache
     * has them as fixed components that the server places ([gg.rsmod.plugins...AttunedSigilsUi]).
     *
     * Frame: steelborder "Attuned Sigils" 504 wide, height 320..parent-8 (the server sets it). Top, only while the free sigil can be
     * claimed: a thinbox with "First, choose a free sigil:" and the three free choices (item icon, "Combat: Sigil of X", the effect text,
     * a v2 stone button "Select"), at most 160 high, then it scrolls. Bottom: a thinbox with the three slots - "Slot N", the 96x96 skull
     * with the sigil's icon (an empty slot: the red cross), the name, and "Type / Tier / effect".
     */
    object AS {
        // the steelborder frame ([DeathsOfficeInterfaceImportTool.Builder.frame]): 0 root, 1 window, 2 background, 3 title, 4-12 border, 13 close
        const val WINDOW = DeathsOfficeInterfaceImportTool.WINDOW
        const val FRAME_BG = DeathsOfficeInterfaceImportTool.FRAME_BG
        const val TITLE = DeathsOfficeInterfaceImportTool.TITLE
        const val CORNER_BL = 6
        const val CORNER_BR = 7
        const val EDGE_LEFT = 8
        const val EDGE_RIGHT = 9
        const val EDGE_BOTTOM = 11
        const val CLOSE = DeathsOfficeInterfaceImportTool.CLOSE

        // 719:3 offered_container (thinbox) + 719:4 offered_scrolling + 719:9 offered_scrollbar
        const val OFF_BOX = 14
        const val OFF_OUTER = 15
        const val OFF_INNER = 16
        const val OFF_LIST = 17
        const val OFF_BAR = 18
        const val OFF_TITLE = 19
        const val CHOICE_FIRST = 20
        const val CHOICES = 3
        const val CHOICE_STRIDE = 24

        // per free choice (inside OFF_LIST)
        const val C_LAYER = 0
        const val C_FILL = 1 // white, transparency 235 / 255 / 235
        const val C_ICON = 2
        const val C_TITLE = 3
        const val C_TEXT = 4
        const val C_BUTTON = 5 // 719:6..8 choice0..2: the 80x30 stone button, op "Select"
        const val C_STONE = 6 // 8 pieces v2_stone_button
        const val C_IN = 14 // the mouse-over look: hidden layer with the 8 pieces v2_stone_button_in
        const val C_LABEL = 23

        // 719:10 attuned (thinbox) + 719:11 list + 719:15 scrollbar
        const val ATT_BOX = CHOICE_FIRST + CHOICES * CHOICE_STRIDE // 92
        const val ATT_OUTER = ATT_BOX + 1
        const val ATT_INNER = ATT_BOX + 2
        const val ATT_LIST = ATT_BOX + 3
        const val ATT_BAR = ATT_BOX + 4
        const val SLOT_FIRST = ATT_BOX + 5 // 97
        const val SLOTS = 3
        const val SLOT_STRIDE = 10
        const val COUNT = SLOT_FIRST + SLOTS * SLOT_STRIDE // 127

        // per slot (719:12..14 slot0..2, inside ATT_LIST)
        const val S_LAYER = 0
        const val S_FILL = 1 // red / blue / yellow / black, transparency 235
        const val S_HEAD = 2
        const val S_PICTURE = 3
        const val S_NAME = 4
        const val S_TEXT = 5
        const val S_LINE = 6 // 4 one-pixel lines: x0 0x0e0e0c, x1 0x474745, right 0x0e0e0c, right-1 0x474745

        // pixels (OSRS)
        const val WIN_W = 504
        const val WIN_H = 320 // the minimum (applysize: max(320, ...))
        const val WIN_H_MAX = 800
        const val BOX_X = 10
        const val BOX_Y = 40
        const val BOX_W = WIN_W - 20 // 484
        const val OFF_MAX = 160
        const val OFF_LIST_X = 2
        const val OFF_LIST_W = BOX_W - 20 // 464
        const val BAR_W = 16
        const val BAR_X = BOX_W - 2 - BAR_W // 466
        const val ATT_LIST_X = 1
        const val ATT_LIST_W = BOX_W - 18 // 466
        const val CHOICE_H_MIN = 32
        const val ICON_X = 8
        const val TEXT_X = 8 + 36 + 3 // 47
        const val TEXT_W = BOX_W - (28 + 36 + 3 + 5 + 80 + 8) // 324
        const val BTN_W = 80
        const val BTN_H = 30
        const val BTN_X = TEXT_X + TEXT_W + 5 // 376
        const val SLOT_W = 156
        const val SLOT_TEXT_W = SLOT_W - 10 // 146
        const val HEAD_Y = 5
        const val PICTURE = 96
        const val PICTURE_Y = HEAD_Y + 25 + 3 // 33
        const val CROSS = 72
        const val NAME_Y = PICTURE_Y + PICTURE + 8 // 137
        const val LINE_P12 = 12
        const val LINE_P11 = 10

        fun choice(i: Int) = CHOICE_FIRST + i * CHOICE_STRIDE

        fun slot(i: Int) = SLOT_FIRST + i * SLOT_STRIDE

        /** A slot's left edge in ATT_LIST: abs_left / abs_centre / abs_right of 156 in 466. */
        fun slotX(i: Int) = i * (ATT_LIST_W - SLOT_W) / 2
    }

    private const val TYPE_LAYER = 0
    private const val TYPE_RECT = 3
    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5
    const val ORANGE = 0xFF981F
    const val YELLOW_TEXT = 0xFFB83F
    const val THIN_OUTER = 0x0E0E0C
    const val THIN_INNER = 0x474745
    const val GREEN = 0x0DC10D
    const val GREY = 0x9F9F9F
    const val FILL_COMBAT = 0xFF0000
    const val FILL_SKILLING = 0x0070FF
    const val FILL_UTILITY = 0xFFFF00
    const val FILL_EMPTY = 0x000000
    const val SELECT_LABEL = "<col=0dc10d>Select</col>"

    private fun packed(component: Int) = (INTERFACE_ID shl 16) or component

    private fun Builder.fillRect(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, colour: Int, filled: Boolean, trans: Int = 0) =
        add(Comp(id, TYPE_RECT, x, y, w, h, parent, colour = colour, filled = filled, transparency = trans))

    private fun Builder.txt(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, font: Int, text: String, colour: Int, alignX: Int, alignY: Int) =
        add(Comp(id, TYPE_TEXT, x, y, w, h, parent, font = font, text = text, colour = colour, alignX = alignX, alignY = alignY, lineHeight = 0))

    /** OSRS [proc,thinbox]: two unfilled rectangles, 0x0e0e0c the full size and 0x474745 one pixel in. */
    private fun Builder.thinbox(first: Int, parent: Int, w: Int, h: Int) {
        fillRect(first, 0, 0, w, h, parent, THIN_OUTER, false)
        fillRect(first + 1, 1, 1, w - 2, h - 2, parent, THIN_INNER, false)
    }

    /** OSRS [proc,v2_stone_button]: the eight 9 px pieces from [piece] (no backing). */
    private fun Builder.stone(first: Int, w: Int, h: Int, parent: Int, piece: Int) {
        fun s(n: Int, x: Int, y: Int, sw: Int, sh: Int) =
            add(Comp(first + n, TYPE_GRAPHIC, x, y, sw, sh, parent, graphic = DeathsOfficeInterfaceImportTool.sprite(piece + n), tiling = true))
        s(0, 0, 0, 9, 9)
        s(1, w - 9, 0, 9, 9)
        s(2, 0, h - 9, 9, 9)
        s(3, w - 9, h - 9, 9, 9)
        s(4, 0, 9, 9, h - 18)
        s(5, 9, 0, w - 18, 9)
        s(6, w - 9, 9, 9, h - 18)
        s(7, 9, h - 9, w - 18, 9)
    }

    private const val STONE = 913
    private const val STONE_IN = 921

    fun window(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.frame(AS.WIN_W, AS.WIN_H, "Attuned Sigils")
        // top: the free choices (hidden until the server shows them)
        val offH = 160
        b.add(Comp(AS.OFF_BOX, TYPE_LAYER, AS.BOX_X, AS.BOX_Y, AS.BOX_W, offH, AS.WINDOW, hidden = true))
        b.thinbox(AS.OFF_OUTER, AS.OFF_BOX, AS.BOX_W, offH)
        b.layer(AS.OFF_LIST, AS.OFF_LIST_X, 2, AS.OFF_LIST_W, offH - 4, AS.OFF_BOX)
        b.scrollbarFor(AS.OFF_BAR, AS.BAR_X, 2, offH - 4, AS.OFF_BOX, INTERFACE_ID, AS.OFF_LIST)
        b.txt(AS.OFF_TITLE, 3, 3, AS.OFF_LIST_W - 6, 25, AS.OFF_LIST, fonts.p12, "First, choose a free sigil:", ORANGE, 1, 1)
        for (i in 0 until AS.CHOICES) {
            val c = AS.choice(i)
            val y = 28 + i * 40
            val h = 40
            b.add(Comp(c + AS.C_LAYER, TYPE_LAYER, 0, y, AS.OFF_LIST_W, h, AS.OFF_LIST))
            b.fillRect(c + AS.C_FILL, 0, 0, AS.OFF_LIST_W, h, c + AS.C_LAYER, 0xFFFFFF, true, trans = if (i == 1) 255 else 235)
            b.item(c + AS.C_ICON, AS.ICON_X, (h - 32) / 2, c + AS.C_LAYER, ops = emptyList(), outline = 1, hidden = false)
            b.txt(c + AS.C_TITLE, AS.TEXT_X, 0, AS.TEXT_W, 21, c + AS.C_LAYER, fonts.p12, "", ORANGE, 0, 2)
            b.txt(c + AS.C_TEXT, AS.TEXT_X, 21, AS.TEXT_W, 22, c + AS.C_LAYER, fonts.p11, "", ORANGE, 0, 1)
            val btn = c + AS.C_BUTTON
            val over = listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(c + AS.C_IN), 0, packed(c + AS.C_LABEL), ORANGE)
            val leave = listOf(QuestGuideInterfaceImportTool.HOVER_SCRIPT, packed(c + AS.C_IN), 1, packed(c + AS.C_LABEL), ORANGE)
            b.add(Comp(btn, TYPE_LAYER, AS.BTN_X, (h - AS.BTN_H) / 2, AS.BTN_W, AS.BTN_H, c + AS.C_LAYER, ops = listOf("Select"), onMouseOver = over, onMouseLeave = leave))
            b.stone(c + AS.C_STONE, AS.BTN_W, AS.BTN_H, btn, STONE)
            b.add(Comp(c + AS.C_IN, TYPE_LAYER, 0, 0, AS.BTN_W, AS.BTN_H, btn, hidden = true))
            b.stone(c + AS.C_IN + 1, AS.BTN_W, AS.BTN_H, c + AS.C_IN, STONE_IN)
            b.txt(c + AS.C_LABEL, 0, 0, AS.BTN_W, AS.BTN_H, btn, fonts.p12, SELECT_LABEL, ORANGE, 1, 1)
        }
        // bottom: the three slots
        val attY = AS.BOX_Y
        val attH = AS.WIN_H - 50
        b.add(Comp(AS.ATT_BOX, TYPE_LAYER, AS.BOX_X, attY, AS.BOX_W, attH, AS.WINDOW))
        b.thinbox(AS.ATT_OUTER, AS.ATT_BOX, AS.BOX_W, attH)
        b.layer(AS.ATT_LIST, AS.ATT_LIST_X, 2, AS.ATT_LIST_W, attH - 4, AS.ATT_BOX)
        b.scrollbarFor(AS.ATT_BAR, AS.BAR_X, 2, attH - 4, AS.ATT_BOX, INTERFACE_ID, AS.ATT_LIST)
        for (i in 0 until AS.SLOTS) {
            val s = AS.slot(i)
            val h = attH - 4
            val layer = s + AS.S_LAYER
            b.add(Comp(layer, TYPE_LAYER, AS.slotX(i), 0, AS.SLOT_W, h, AS.ATT_LIST))
            b.fillRect(s + AS.S_FILL, 1, 1, AS.SLOT_W - 2, h - 2, layer, FILL_EMPTY, true, trans = 235)
            b.txt(s + AS.S_HEAD, 5, AS.HEAD_Y, AS.SLOT_TEXT_W, 25, layer, fonts.b12, "Slot ${i + 1}", ORANGE, 1, 1)
            b.add(Comp(s + AS.S_PICTURE, TYPE_GRAPHIC, (AS.SLOT_W - AS.CROSS) / 2, AS.PICTURE_Y + (AS.PICTURE - AS.CROSS) / 2, AS.CROSS, AS.CROSS, layer, graphic = spriteId("cross")))
            b.txt(s + AS.S_NAME, 5, AS.NAME_Y, AS.SLOT_TEXT_W, 16, layer, fonts.p12, "<col=9f9f9f>Empty slot</col>", YELLOW_TEXT, 1, 1)
            b.txt(s + AS.S_TEXT, 5, AS.NAME_Y + 28, AS.SLOT_TEXT_W, 40, layer, fonts.p12, "", ORANGE, 1, 1)
            b.fillRect(s + AS.S_LINE, 0, 0, 1, h, layer, THIN_OUTER, false)
            b.fillRect(s + AS.S_LINE + 1, 1, 0, 1, h, layer, THIN_INNER, false)
            b.fillRect(s + AS.S_LINE + 2, AS.SLOT_W - 1, 0, 1, h, layer, THIN_OUTER, false)
            b.fillRect(s + AS.S_LINE + 3, AS.SLOT_W - 2, 0, 1, h, layer, THIN_INNER, false)
        }
        return b.done(AS.COUNT)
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
