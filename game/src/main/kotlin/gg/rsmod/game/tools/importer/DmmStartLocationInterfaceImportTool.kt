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
 * Kourend Castle is greyed (no op) until the Kourend import (punt 01). Button [i] = DmmStartLocation.PLACES[i].
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.DmmStartLocationInterfaceImportTool [--apply]`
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
    const val BUTTON_STRIDE = 11
    const val BUTTON_W = 150
    const val BUTTON_H = 30

    val LABELS = listOf("Lumbridge", "Varrock", "East Ardougne", "Kourend Castle", "Gnome Stronghold")

    /** Kourend Castle: greyed until the Kourend import. */
    val DISABLED = setOf(3)

    const val COMPONENT_COUNT = FIRST_BUTTON + 5 * BUTTON_STRIDE

    const val TITLE = "Welcome to Deadman: Annihilation!"
    const val TEXT_STRING = "Now begin your journey by choosing your starting location.<br>Where would you like to teleport to?"

    private const val ORANGE = 0xFF981F
    private const val GREY = 0x9F9F9F

    /** The clickable layer of button [index] (0 = Lumbridge .. 4 = Gnome Stronghold). */
    fun button(index: Int): Int = FIRST_BUTTON + index * BUTTON_STRIDE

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
            b.layer(id, x, y, BUTTON_W, BUTTON_H, DeathsOfficeInterfaceImportTool.WINDOW, ops = if (enabled) listOf(label) else emptyList())
            b.stoneButton(id + 1, BUTTON_W, BUTTON_H, id, 913) // OSRS v2_stone_button 0-7
            b.text(id + 10, 0, 0, BUTTON_W, BUTTON_H, id, fonts.p12, label, colour = if (enabled) ORANGE else GREY)
        }
        return b.done(COMPONENT_COUNT)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val mutations = mutableListOf<CacheMutation>()
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
            val bytes = source.file(DeathsOfficeInterfaceImportTool.INDEX_SPRITES, OSRS_SKULL_SPRITE, 0) ?: error("OSRS sprite $OSRS_SKULL_SPRITE missing")
            mutations += CacheMutation(DeathsOfficeInterfaceImportTool.INDEX_SPRITES, SKULL_SPRITE, 0, bytes, "sprite osrs:$OSRS_SKULL_SPRITE -> 667:$SKULL_SPRITE")
        }
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val fonts =
            try {
                require(library.index(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES).archive(INTERFACE_ID) == null) { "interface $INTERFACE_ID already exists" }
                require(library.index(DeathsOfficeInterfaceImportTool.INDEX_SPRITES).archive(SKULL_SPRITE) == null) { "sprite $SKULL_SPRITE already exists" }
                LootKeyInterfaceImportTool.fonts(library)
            } finally {
                library.close()
            }
        components(fonts).forEach { c ->
            mutations += CacheMutation(DeathsOfficeInterfaceImportTool.INDEX_INTERFACES, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}")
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
