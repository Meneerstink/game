package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File

/**
 * DMM-STARTPLEK-KEUZE/02: the OSRS Deadman: Annihilation start-location page (OSRS interface 419, page layer 419:8) as the
 * revision-667 interface [INTERFACE_ID].
 *
 * Source (read-only, pinned OpenRS2 2686 cache, dump work/claude-scripts/tmp/if419.txt, 18-12-2026) + video frame
 * work/claude-scripts/tmp/dmmvid2/k0.png (0:03):
 *  - 419:2 the window, 480x315, centred; the steelborder frame + title 'Welcome to Deadman: Annihilation!' (no close button) are
 *    drawn by an OSRS clientscript, here the static steelborder pieces [DeathsOfficeInterfaceImportTool] already imported;
 *  - 419:35 the skull sprite 4839 (33x36), centred at y 35;
 *  - 419:36 the text (font 1445 = p12, colour 0xFF981F, shadowed, left/top, x 20 y 75, width - 40, height 61);
 *  - 419:37-41 the five 150x30 buttons, centred x -120/+120, y 120/70/20 from the bottom: Lumbridge, Varrock, East Ardougne
 *    (left, top to bottom), Kourend Castle, Gnome Stronghold (right). The button frame is the v2 stone button.
 *
 * Kourend Castle is greyed until the Kourend import (punt 01) but keeps its op, so a click reaches the server and the player
 * reads why it cannot be picked (STARTPLEK-KOUREND-CHAT-1812). Button [i] = DmmStartLocation.PLACES[i].
 *
 * Hover (STARTPLEK-HOVER-1812): OSRS draws each button with clientscript player_design_button_draw (3746) and on the mouse
 * player_design_button_hover (3756) redraws it with v2_stone_button_in_filled (tradebacking_dark 897 + v2_stone_button_in 921-928),
 * on leave again with v2_stone_button_filled (tradebacking 297 + v2_stone_button 913-920) - source: github.com/Joshua-F/osrs-dumps
 * script/[clientscript,player_design_button_hover].cs2 + [proc,v2_stone_button_in_filled].cs2. Here both looks are static
 * sub-layers of the button ([normal] shown, [hover] hidden) and the button layer's onMouseOver / onMouseLeave run [HOVER_SCRIPT],
 * which hides the one and shows the other.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool [--apply]
 *   [--replace-from-journal=<tx>]` (the first apply of 1290 + sprite 17949 was tx-20261218-141627).
 */
object DmmStartLocationInterfaceImportTool {
    const val INTERFACE_ID = 1290

    /** First free 667 sprite id (probe 18-12-2026: last sprite group 17948). */
    const val SKULL_SPRITE = 17949
    const val OSRS_SKULL_SPRITE = 4839

    const val WIDTH = 480
    const val HEIGHT = 315

    const val SKULL = DeathsOfficeInterfaceImportTool.FRAME_END
    const val TEXT = SKULL + 1
    const val FIRST_BUTTON = TEXT + 1
    /** Per button: the clickable layer, the [normal] look (layer + 9 pieces), the [hover] look (layer + 9 pieces), the label. */
    const val BUTTON_STRIDE = 22
    const val BUTTON_W = 150
    const val BUTTON_H = 30

    val LABELS = listOf("Lumbridge", "Varrock", "East Ardougne", "Kourend Castle", "Gnome Stronghold")

    /** Kourend Castle: greyed label until the Kourend import (the button still has its op). */
    val DISABLED = setOf(3)

    /** First free 667 clientscript (probe 18-12-2026: 5400..5464 taken): HOVER_SCRIPT(hide, show). */
    const val HOVER_SCRIPT = 5468
    private const val IF_SETHIDE = 2003

    const val COMPONENT_COUNT = FIRST_BUTTON + 5 * BUTTON_STRIDE

    /** STARTPLEK-TITEL-1812 (owner 18-12 choice): our own title; OSRS 419 says 'Welcome to Deadman: Annihilation!' (Jagex season). */
    const val TITLE = "Welcome to 78 Legacy Deadman!"
    const val TEXT_STRING = "Now begin your journey by choosing your starting location.<br>Where would you like to teleport to?"

    private const val ORANGE = 0xFF981F
    private const val GREY = 0x9F9F9F
    private const val WHITE = 0xFFFFFF

    /** The clickable layer of button [index] (0 = Lumbridge .. 4 = Gnome Stronghold). */
    fun button(index: Int): Int = FIRST_BUTTON + index * BUTTON_STRIDE

    /** The sub-layer with the normal look (v2_stone_button_filled) of the button at [button]. */
    fun normal(button: Int): Int = button + 1

    /** The hidden sub-layer with the hover look (v2_stone_button_in_filled) of the button at [button]. */
    fun hover(button: Int): Int = button + 11

    fun labelOf(button: Int): Int = button + 21

    private fun packed(component: Int) = (INTERFACE_ID shl 16) or component

    /** onMouseOver of the button at [button]: hide the normal look, show the hover look. */
    fun mouseOver(button: Int): List<Int> = listOf(HOVER_SCRIPT, packed(normal(button)), packed(hover(button)))

    /** onMouseLeave of the button at [button]: back to the normal look. */
    fun mouseLeave(button: Int): List<Int> = listOf(HOVER_SCRIPT, packed(hover(button)), packed(normal(button)))

    /** HOVER_SCRIPT(hide 0, show 1): if_sethide(true, hide); if_sethide(false, show). */
    fun hoverScript(): ByteArray =
        ControlsSettingsInterfaceImportTool.Cs2()
            .push(1).load(0).op(IF_SETHIDE)
            .push(0).load(1).op(IF_SETHIDE)
            .ret()
            .encode(intArgs = 2, intLocals = 2)

    /** The cache bytes of [c]: the button layers get their hover hooks. */
    fun encoded(c: Comp): ByteArray {
        val bytes = DeathsOfficeInterfaceImportTool.encode(c)
        return if (buttonIndex(c.id) >= 0) GeHistoryInterfaceImportTool.withHoverHooks(bytes, mouseOver(c.id), mouseLeave(c.id)) else bytes
    }

    fun buttonIndex(component: Int): Int {
        val rel = component - FIRST_BUTTON
        return if (rel >= 0 && rel % BUTTON_STRIDE == 0 && rel / BUTTON_STRIDE < LABELS.size) rel / BUTTON_STRIDE else -1
    }

    /** 419:37-41 positions: column x -120/+120 from the centre, row y 120/70/20 from the bottom. */
    fun buttonPosition(index: Int): Pair<Int, Int> {
        val (dx, dyFromBottom) =
            when (index) {
                0 -> -120 to 120
                1 -> -120 to 70
                2 -> -120 to 20
                3 -> 120 to 120
                else -> 120 to 70
            }
        return ((WIDTH - BUTTON_W) / 2 + dx) to (HEIGHT - BUTTON_H - dyFromBottom)
    }

    fun components(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.frame(WIDTH, HEIGHT, TITLE)
        // OSRS 419 has no close button: keep the frame's close slot, hidden.
        val close = b.list.indexOfFirst { it.id == DeathsOfficeInterfaceImportTool.CLOSE }
        b.list[close] = b.list[close].copy(hidden = true, ops = emptyList())
        b.graphic(SKULL, (WIDTH - 33) / 2, 35, 33, 36, DeathsOfficeInterfaceImportTool.WINDOW, SKULL_SPRITE)
        b.text(TEXT, 20, 75, WIDTH - 40, 61, DeathsOfficeInterfaceImportTool.WINDOW, fonts.p12, TEXT_STRING, colour = ORANGE, alignX = 0, alignY = 0, lineHeight = 14)
        LABELS.forEachIndexed { i, label ->
            val id = button(i)
            val (x, y) = buttonPosition(i)
            val enabled = i !in DISABLED
            b.layer(id, x, y, BUTTON_W, BUTTON_H, DeathsOfficeInterfaceImportTool.WINDOW, ops = listOf(label))
            b.layer(normal(id), 0, 0, BUTTON_W, BUTTON_H, id)
            b.stoneButton(normal(id) + 1, BUTTON_W, BUTTON_H, normal(id), 913) // OSRS v2_stone_button_filled
            b.layer(hover(id), 0, 0, BUTTON_W, BUTTON_H, id, hidden = true)
            b.stoneButton(hover(id) + 1, BUTTON_W, BUTTON_H, hover(id), 921, backing = 897) // OSRS v2_stone_button_in_filled
            // STARTPLEK-TEKST-WIT-1812: OSRS player_design_button_draw cc_setcolour(^white) + cc_settextshadow(true) (Joshua-F/osrs-dumps script 3746).
            b.text(labelOf(id), 0, 0, BUTTON_W, BUTTON_H, id, fonts.p12, label, colour = if (enabled) WHITE else GREY)
        }
        return b.done(COMPONENT_COUNT)
    }

    /** Journal key of a cache file, as CacheTransaction writes it in plan.txt. */
    private fun key(index: Int, group: Int, file: Int) = "idx${index}_grp${group}_file$file"

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val previous = args.filter { it.startsWith("--replace-from-journal=") }
            .flatMap { it.substringAfter('=').split(',') }
            .map(LootKeyInterfaceImportTool::journalIntendedSha1s)
            .fold(emptyMap<String, String>()) { a, b -> a + b }
        val interfaces = DeathsOfficeInterfaceImportTool.INDEX_INTERFACES
        val sprites = DeathsOfficeInterfaceImportTool.INDEX_SPRITES
        val scripts = DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS
        val mutations = mutableListOf<CacheMutation>()
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
            val bytes = source.file(sprites, OSRS_SKULL_SPRITE, 0) ?: error("OSRS sprite $OSRS_SKULL_SPRITE missing")
            mutations += CacheMutation(
                sprites, SKULL_SPRITE, 0, bytes, "sprite osrs:$OSRS_SKULL_SPRITE -> 667:$SKULL_SPRITE",
                expectedCurrentSha1 = previous[key(sprites, SKULL_SPRITE, 0)],
            )
        }
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val (existing, fonts) =
            try {
                val old = library.index(interfaces).archive(INTERFACE_ID)
                require(old == null || previous.keys.any { it.startsWith("idx${interfaces}_grp${INTERFACE_ID}_") }) {
                    "interface $INTERFACE_ID already exists (re-import: --replace-from-journal=<tx of the last apply>)"
                }
                require(library.index(sprites).archive(SKULL_SPRITE) == null || key(sprites, SKULL_SPRITE, 0) in previous) { "sprite $SKULL_SPRITE already exists" }
                require(library.index(scripts).archive(HOVER_SCRIPT) == null || key(scripts, HOVER_SCRIPT, 0) in previous) { "clientscript $HOVER_SCRIPT already exists" }
                (old?.fileIds()?.toSet() ?: emptySet()) to LootKeyInterfaceImportTool.fonts(library)
            } finally {
                library.close()
            }
        mutations += CacheMutation(scripts, HOVER_SCRIPT, 0, hoverScript(), "clientscript $HOVER_SCRIPT (1290 button hover)", expectedCurrentSha1 = previous[key(scripts, HOVER_SCRIPT, 0)])
        val built = components(fonts)
        // Files of an older, smaller layout that this one no longer uses would stay behind; the window only grows (71 -> 126).
        require(existing.all { id -> built.any { it.id == id } }) { "interface $INTERFACE_ID has files this layout does not write: ${existing - built.map { it.id }.toSet()}" }
        built.forEach { c ->
            mutations += CacheMutation(
                interfaces, INTERFACE_ID, c.id, encoded(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                expectedCurrentSha1 = previous[key(interfaces, INTERFACE_ID, c.id)],
            )
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID and sprite $SKULL_SPRITE")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
