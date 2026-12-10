package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File

/**
 * CONTROLS-SETTINGS (owner 2026-11-28 14:3x: 'pk skull prevention player attack options npc attack options die moeten we allemaal
 * hebben precies als osrs'; design v3 approved 2026-11-29 00:1x: screens/CONTROLS-SETTINGS/mock/controls_v3.png): the OSRS settings
 * side panel (OSRS 116 `settings_side`, osrs-dumps settings_side.if3) as the 667 Settings tab, a revision-667 if3 interface of
 * 190x261 (the size of the old tab 261):
 *
 *  - three tabs at the top (stone buttons, the shown one pressed in): Controls (gear), Audio (speaker, opens 743), Display
 *    (monitor, opens 742) - the 667 sound and graphics windows stay what they were;
 *  - "Controls Settings" (b12 orange) over a dark steel box with: "PK Skull Prevention" and its checkbox (OSRS 116:5, op "Toggle
 *    skull prevention"), "Player 'Attack' options:" and "NPC 'Attack' options:" each with a dropdown (OSRS 116:6/7: Depends on
 *    combat levels / Always right-click / Left-click where available / Hidden), and the button row Accept Aid / Run (with the run
 *    energy) / House Options / Key Bindings (OSRS has Bond Pouch there; there are no bonds here, the F1 button keeps the
 *    Keybinding window of the old tab);
 *  - "All Settings" (OSRS 116:32) = the old 667 tab 261 with everything else (chat setup, mouse buttons, adventurer's log ...).
 *
 * The dropdown lists are hidden layers under their box, drawn last so they cover the rows below; the server shows and hides them.
 * The tool also appends a "Back" button to 261 ([BACK], top right) so All Settings leads back to this panel.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.ControlsSettingsInterfaceImportTool [--apply] [--replace-from-journal=<tx>]`
 * with the servers stopped. The interface id is the first free one at the first run (fixed here once applied).
 */
object ControlsSettingsInterfaceImportTool {
    const val INTERFACE_ID = 1258
    const val INDEX_INTERFACES = 3

    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5

    const val WIDTH = 190
    const val HEIGHT = 261
    private const val ORANGE = 0xFF981F
    private const val WHITE = 0xFFFFFF
    private const val BOX_FILL = 0x2E281D
    private const val BOX_LINE = 0x544834

    /** 667 sprites already in the cache (old tab 261 and the run orb 750). */
    const val STONE = 761
    const val STONE_ON = 762 // 29-11 CONTROLS-OVERLAP: 4584 was the 667 profanity-filter button (bubble + red no-sign), not a red stone
    const val ICON_ACCEPT_AID = 665
    const val ICON_HOUSE = 676 // 29-11: 667 House Options icon of tab 261:13 (7909 = the green adventurer icon)
    const val ICON_DISPLAY = 1392
    const val ICON_AUDIO = 661
    const val ICON_RUN = 1199

    private fun kb(osrsId: Int) = KeybindingInterfaceImportTool.sprite(osrsId)

    val ICON_CONTROLS get() = kb(908)
    val ICON_KEYS get() = kb(1161)
    /**
     * 29-11 (testclient + OSRS-foto eigenaar): OSRS script 5523 settings_side_skull_prevention_toggle uses radio_buttons,5 (off, red
     * cross) / radio_buttons,6 (on, green tick) = OSRS sprites 8383 / 8384 - not the keybinding checkbox 8378/8379 (empty circle / cross).
     * This tool imports them itself: 667 id = [SPRITE_FIRST] + index (first free sprite group, counted 29-11).
     */
    const val INDEX_SPRITES = 8
    const val SPRITE_FIRST = 9288
    val OSRS_SPRITES = intArrayOf(8383, 8384)
    const val CHECK_OFF = SPRITE_FIRST
    const val CHECK_ON = SPRITE_FIRST + 1

    /** A pressable stone: +0 layer (op), +1..+9 out pieces, +10 in-layer (hidden), +11..+19 in pieces, +20 icon. */
    const val TAB_FIRST = 1
    const val TAB_STRIDE = 21
    const val TAB_IN = 10
    const val TAB_ICON = 20
    val TAB_OPS = listOf("Controls", "Audio", "Display")

    fun tab(i: Int) = TAB_FIRST + i * TAB_STRIDE

    val HEADER = tab(3)
    val BOX_BACK = HEADER + 1
    val BOX_OUTER = HEADER + 2
    val BOX_INNER = HEADER + 3

    /** Skull row: +0 layer (op), +1 label, +2 checkbox. */
    val SKULL = HEADER + 4
    val SKULL_CHECK get() = SKULL + 2

    /** Dropdown row: +0 label, +1 box layer (op Select), +2 fill, +3 outline, +4 value text, +5 arrow. */
    val PLAYER_ROW = SKULL + 3
    val NPC_ROW = PLAYER_ROW + 6
    const val ROW_BOX = 1
    const val ROW_VALUE = 4

    /** Button: +0 layer (op), +1 stone, +2 red stone (on, hidden), +3 icon, +4 text (run energy). */
    val BUTTON_FIRST = NPC_ROW + 6
    const val BUTTON_STRIDE = 5
    val BUTTON_OPS = listOf("Toggle Accept Aid", "Toggle Run", "View House Options", "Key Bindings")

    fun button(i: Int) = BUTTON_FIRST + i * BUTTON_STRIDE

    const val BUTTON_ON = 2
    const val BUTTON_TEXT = 4
    val ACCEPT_AID get() = button(0)
    val RUN get() = button(1)
    val HOUSE get() = button(2)
    val KEYS get() = button(3)

    /** Chat Setup (All Settings until 10-12): +0 layer (op), +1..+9 stone pieces, +10 label. Same component, so saves/tests keep it. */
    val CHAT_SETUP = button(4)

    /** Dropdown list: +0 layer (hidden), +1 fill, +2 outline, then per option +0 layer (op Select) +1 text. */
    val PLAYER_LIST = CHAT_SETUP + 11
    val NPC_LIST get() = PLAYER_LIST + LIST_SIZE
    const val OPTION_H = 16
    val OPTIONS = listOf("Depends on combat levels", "Always right-click", "Left-click where available", "Hidden")
    val LIST_SIZE get() = 3 + OPTIONS.size * 2

    fun option(list: Int, i: Int) = list + 3 + i * 2

    val COUNT get() = NPC_LIST + LIST_SIZE

    // layout
    const val BOX_X = 3
    const val BOX_Y = 54
    const val BOX_W = 184
    const val BOX_H = 171 // 10-12 TANDWIEL-MENU-OPSCHONEN (mock v5 B, eigenaar akkoord): the box ends at 225 like OSRS 116
    const val ROW_X = 9
    const val ROW_W = 172

    // 10-12: the three rows spread evenly between the box top (+6) and the button row (mock v5 B)
    const val SKULL_Y = 64
    const val PLAYER_Y = 92
    const val NPC_Y = 134
    const val DROP_H = 20

    /** OSRS 116: a 168-wide row of four 40px buttons 2 apart, centred in the box, 10 above its bottom edge. */
    const val BUTTON_Y = 175
    const val BUTTON_X = 12
    const val BUTTON_STEP = 42
    const val LIST_H = 4 * OPTION_H + 4

    /** The row's box is 17 below its label; the list opens right under the box. */
    fun listY(rowY: Int) = rowY + 17 + DROP_H

    // ---- the Back button appended to the 667 tab 261 (components 0..25 exist: 0..22 cache, 23..25 KeybindingInterfaceImportTool) ----
    const val OLD_TAB = 261
    const val BACK = 26
    const val BACK_LABEL = 27

    private fun hover(component: Int): Pair<List<Int>, List<Int>> =
        listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, WHITE) to listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, ORANGE)

    private fun Builder.pressStone(base: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, op: String) {
        layer(base, x, y, w, h, parent, ops = listOf(op))
        stoneButton(base + 1, w, h, base, 929) // v2_stone_button_out
        layer(base + TAB_IN, 0, 0, w, h, base, hidden = true)
        stoneButton(base + TAB_IN + 1, w, h, base + TAB_IN, 921) // v2_stone_button_in
    }

    private fun Builder.dropdownRow(base: Int, y: Int, label: String) {
        val f = fonts
        text(base, ROW_X, y, ROW_W, 16, 0, f.p12, label, alignX = 0)
        val box = base + ROW_BOX
        val (over, leave) = hover((INTERFACE_ID shl 16) or (base + ROW_VALUE))
        add(Comp(box, 0, ROW_X, y + 17, ROW_W, DROP_H, 0, ops = listOf("Select"), opBase = label.removeSuffix(":"), onMouseOver = over, onMouseLeave = leave))
        rect(base + 2, 1, 1, ROW_W - 2, DROP_H - 2, box, BOX_FILL, filled = true)
        rect(base + 3, 0, 0, ROW_W, DROP_H, box, BOX_LINE)
        // 29-11 CONTROLS-OVERLAP (owner photo): p12 ran into the arrow - smaller font, centred between the left edge and the arrow (OSRS)
        text(base + ROW_VALUE, 2, 0, ROW_W - 22, DROP_H, box, f.p11, OPTIONS[0], alignX = 1)
        add(Comp(base + 5, TYPE_GRAPHIC, ROW_W - 18, 2, 16, 16, box, graphic = kb(316), vflip = true))
    }

    private fun Builder.list(base: Int, y: Int, label: String) {
        layer(base, ROW_X, y, ROW_W, LIST_H, 0, hidden = true)
        rect(base + 1, 0, 0, ROW_W, LIST_H, base, BOX_FILL, filled = true)
        rect(base + 2, 0, 0, ROW_W, LIST_H, base, BOX_LINE)
        OPTIONS.forEachIndexed { i, name ->
            val o = option(base, i)
            val (over, leave) = hover((INTERFACE_ID shl 16) or (o + 1))
            add(Comp(o, 0, 2, 2 + i * OPTION_H, ROW_W - 4, OPTION_H, base, ops = listOf("Select"), opBase = "$label: $name", onMouseOver = over, onMouseLeave = leave))
            text(o + 1, 4, 0, ROW_W - 8, OPTION_H, o, fonts.p12, name, alignX = 0)
        }
    }

    fun build(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.layer(0, 0, 0, WIDTH, HEIGHT, -1)
        TAB_OPS.forEachIndexed { i, op ->
            val t = tab(i)
            b.pressStone(t, 4 + i * 61, 2, 60, 30, 0, op)
            b.graphic(t + TAB_ICON, 14, 1, 32, 28, t, listOf(ICON_CONTROLS, ICON_AUDIO, ICON_DISPLAY)[i])
        }
        b.text(HEADER, 0, 34, WIDTH, 19, 0, fonts.b12, "Controls Settings")
        b.graphic(BOX_BACK, BOX_X + 1, BOX_Y + 1, BOX_W - 2, BOX_H - 2, 0, DeathsOfficeInterfaceImportTool.sprite(897), tiling = true)
        b.rect(BOX_OUTER, BOX_X, BOX_Y, BOX_W, BOX_H, 0, 0x0E0E0C)
        b.rect(BOX_INNER, BOX_X + 1, BOX_Y + 1, BOX_W - 2, BOX_H - 2, 0, 0x474745)
        b.layer(SKULL, ROW_X, SKULL_Y, ROW_W, 24, 0, ops = listOf("Toggle skull prevention"))
        // 29-11 (eigenaar 'zet de groene vinkje aan de linkerkant net zoals osrs'): OSRS 116:5 = checkbox left, label right after it
        b.text(SKULL + 1, 21, 0, ROW_W - 21, 24, SKULL, fonts.p12, "PK Skull Prevention", alignX = 0)
        b.graphic(SKULL_CHECK, 0, 3, 17, 17, SKULL, CHECK_OFF)
        b.dropdownRow(PLAYER_ROW, PLAYER_Y, "Player 'Attack' options:")
        b.dropdownRow(NPC_ROW, NPC_Y, "NPC 'Attack' options:")
        BUTTON_OPS.forEachIndexed { i, op ->
            val base = button(i)
            b.layer(base, BUTTON_X + i * BUTTON_STEP, BUTTON_Y, 40, 40, 0, ops = listOf(op))
            b.graphic(base + 1, 0, 0, 40, 40, base, STONE)
            b.graphic(base + BUTTON_ON, 0, 0, 40, 40, base, STONE_ON)
            when (i) {
                1 -> b.graphic(base + 3, 10, 4, 20, 20, base, ICON_RUN)
                3 -> b.graphic(base + 3, 4, 4, 32, 32, base, ICON_KEYS)
                else -> b.graphic(base + 3, 4, 4, 32, 32, base, if (i == 0) ICON_ACCEPT_AID else ICON_HOUSE)
            }
            b.text(base + BUTTON_TEXT, 0, 23, 40, 14, base, fonts.p11, if (i == 1) "100%" else "", colour = ORANGE)
        }
        // 10-12 (eigenaar: Chat Setup in het tandwielmenu, All Settings weg): OSRS 116:32 place and size (140x30, centred, 3 above
        // the bottom), now opening Chat Setup (982) instead of the old tab 261.
        b.layer(CHAT_SETUP, 25, 228, 140, 30, 0, ops = listOf("Chat Setup"))
        b.stoneButton(CHAT_SETUP + 1, 140, 30, CHAT_SETUP, 913)
        b.text(CHAT_SETUP + 10, 0, 0, 140, 30, CHAT_SETUP, fonts.b12, "Chat Setup")
        b.list(PLAYER_LIST, listY(PLAYER_Y), "Player 'Attack' options")
        b.list(NPC_LIST, listY(NPC_Y), "NPC 'Attack' options")
        return b.done(COUNT)
    }

    /** The two components appended to 261: a small "Back" text button at the top right of the tab (op Back). */
    fun back(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> =
        listOf(
            Comp(BACK, 0, 150, 1, 38, 16, 0, ops = listOf("Back"), opBase = "Controls Settings"),
            Comp(BACK_LABEL, TYPE_TEXT, 0, 0, 38, 16, BACK, font = fonts.p11, text = "Back", colour = ORANGE, alignX = 1, alignY = 1),
        )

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
                require(max + 1 == INTERFACE_ID) { "first free interface is ${max + 1}, the tool has $INTERFACE_ID - fix the constant" }
                val old = library.index(INDEX_INTERFACES).archive(OLD_TAB)?.fileIds()?.maxOrNull() ?: -1
                require(old + 1 == BACK) { "261 ends at component $old, the tool appends from $BACK - fix the constants" }
            }
        } finally {
            library.close()
        }
        val mutations = mutableListOf<CacheMutation>()
        val check = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val source = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
        try {
            OSRS_SPRITES.forEachIndexed { i, osrs ->
                val key = "idx${INDEX_SPRITES}_grp${SPRITE_FIRST + i}_file0"
                require(check.index(INDEX_SPRITES).archive(SPRITE_FIRST + i) == null || key in previous) { "sprite ${SPRITE_FIRST + i} already exists" }
                val bytes = source.file(INDEX_SPRITES, osrs, 0) ?: error("OSRS sprite $osrs missing")
                mutations += CacheMutation(INDEX_SPRITES, SPRITE_FIRST + i, 0, bytes, "sprite osrs:$osrs -> 667:${SPRITE_FIRST + i}", expectedCurrentSha1 = previous[key])
            }
        } finally {
            check.close()
            source.close()
        }
        listOf(INTERFACE_ID to build(fonts), OLD_TAB to back(fonts)).forEach { (interfaceId, comps) ->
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
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID and the Back button of $OLD_TAB")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
