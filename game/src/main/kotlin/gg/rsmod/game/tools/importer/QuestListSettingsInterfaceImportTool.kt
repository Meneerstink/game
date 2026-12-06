package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp

/**
 * QUEST-FILTER-KNOP (owner 05-12 21:5x: 'OSRS Settings-venster importeren'; 'de filterknop precieze keuzemenu van osrs'): the OSRS
 * Settings window (OSRS 134, 512x335, OSRS Wiki File:Settings_interface.png) rebuilt statically as a revision-667 if3 interface -
 * OSRS builds 134 at run time from ~586 clientscripts, which the 667 client cannot run (register/bugs/QUEST-FILTER-KNOP.txt punt 02).
 *
 *  - the steel frame "Settings" with its close button, "Show more information" top left;
 *  - the category column Activities .. Popout (stone buttons; Interfaces pressed in - in OSRS the Quest List settings live there);
 *  - "Search:" and its box;
 *  - the content box with a scrollbar: the header "Quest List" and the 15 OSRS Quest List settings in OSRS order and wording
 *    (OSRS Wiki Settings#Quest_List): dropdowns, checkboxes and the four colour rows;
 *  - one dropdown list (hidden) that the server moves under the row clicked.
 *
 * The server ([gg.rsmod.plugins.content.quests.tab.QuestListSettings]) fills values, ticks and colours with the N108Ui lines.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.QuestListSettingsInterfaceImportTool [--apply] [--replace-from-journal=<tx>]`
 * with the servers stopped.
 */
object QuestListSettingsInterfaceImportTool {
    const val INTERFACE_ID = 1259
    const val INDEX_INTERFACES = 3

    private const val TYPE_TEXT = 4
    private const val TYPE_GRAPHIC = 5

    const val WIDTH = 512
    const val HEIGHT = 335
    private const val ORANGE = 0xFF981F
    private const val WHITE = 0xFFFFFF
    private const val BOX_FILL = 0x2E281D
    private const val BOX_LINE = 0x544834
    private const val DARK_LINE = 0x0E0E0C

    private const val STONE = 913
    private const val STONE_IN = 921

    // ---- the frame (DeathsOfficeInterfaceImportTool.Builder.frame): 0..13, close = 13 ----
    const val WINDOW = DeathsOfficeInterfaceImportTool.WINDOW
    const val CLOSE = DeathsOfficeInterfaceImportTool.CLOSE

    /** "Show more information": +0 layer, +1..+9 stone, +10 text. */
    const val MORE = 14

    /** Category buttons: +0 layer, +1..+9 stone pieces, +10 text. */
    const val CAT_FIRST = 25
    const val CAT_STRIDE = 11
    val CATEGORIES = listOf("Activities", "Audio", "Chat", "Controls", "Display", "Gameplay", "Interfaces", "Warnings", "Popout")
    const val SELECTED_CATEGORY = 6

    /** The categories with settings windows of their own here (Controls = the Settings tab, Audio 743, Display 742); the rest show only. */
    val CLICKABLE_CATEGORIES = setOf("Audio", "Controls", "Display")

    fun category(i: Int) = CAT_FIRST + i * CAT_STRIDE

    val SEARCH_LABEL = category(CATEGORIES.size)
    val SEARCH_BOX = SEARCH_LABEL + 1
    val SEARCH_LINE = SEARCH_LABEL + 2
    val SEARCH_TEXT = SEARCH_LABEL + 3
    val CONTENT_BACK = SEARCH_LABEL + 4
    val CONTENT_LINE = SEARCH_LABEL + 5
    val CONTENT_BOX = SEARCH_LABEL + 6
    val CONTENT = SEARCH_LABEL + 7
    val SCROLLBAR = SEARCH_LABEL + 8
    val HEADER = SEARCH_LABEL + 9

    /** Setting row: +0 layer (op), +1 label, +2 checkbox, +3 box fill, +4 box outline, +5 value text, +6 arrow, +7 colour swatch. */
    val ROW_FIRST = HEADER + 1
    const val ROW_STRIDE = 8
    const val R_LABEL = 1
    const val R_CHECK = 2
    const val R_FILL = 3
    const val R_LINE = 4
    const val R_VALUE = 5
    const val R_ARROW = 6
    const val R_SWATCH = 7

    fun row(i: Int) = ROW_FIRST + i * ROW_STRIDE

    enum class Kind { DROPDOWN, CHECK, COLOUR }

    /** The OSRS Quest List settings, in OSRS order and wording (OSRS Wiki Settings#Quest_List, read 05-12 / 06-12). */
    class Setting(val label: String, val kind: Kind, val options: List<String> = emptyList())

    val SETTINGS =
        listOf(
            Setting("Quest list sorting", Kind.DROPDOWN, listOf("Classic", "Alphabetically", "Status", "Difficulty", "Length", "Storyline")),
            Setting("Show quests you lack the requirements for", Kind.DROPDOWN, listOf("Show as normal", "Show as unavailable", "Hide")),
            Setting("Show quests you lack the recommended stats for", Kind.DROPDOWN, listOf("Show as normal", "Show as unavailable", "Hide")),
            Setting("Hide unstarted quests", Kind.CHECK),
            Setting("Hide quests in progress", Kind.CHECK),
            Setting("Hide completed quests", Kind.CHECK),
            Setting("Hide miniquests", Kind.CHECK),
            Setting("Hide quests", Kind.CHECK),
            Setting("Quest list text size", Kind.DROPDOWN, listOf("Small", "Large")),
            Setting("Hide quest list headers", Kind.CHECK),
            Setting("Disable quest list text shadows", Kind.CHECK),
            Setting("Unstarted quest text colour", Kind.COLOUR),
            Setting("In progress quest text colour", Kind.COLOUR),
            Setting("Completed quest text colour", Kind.COLOUR),
            Setting("Unavailable quest text colour", Kind.COLOUR),
        )

    /** The shared dropdown list: +0 layer (hidden), +1 fill, +2 outline, then per option +0 layer (op Select) +1 text. */
    val LIST get() = row(SETTINGS.size)
    const val LIST_OPTIONS = 6
    const val OPTION_H = 16

    fun option(i: Int) = LIST + 3 + i * 2

    val COUNT get() = LIST + 3 + LIST_OPTIONS * 2

    // ---- layout (measured on the OSRS Wiki picture, 512x335) ----
    const val CAT_X = 10
    const val CAT_Y = 40
    const val CAT_W = 76
    const val CAT_H = 24
    const val CAT_STEP = 26
    const val CONTENT_X = 96
    const val CONTENT_Y = 68
    const val CONTENT_W = 392
    const val CONTENT_H = 258
    const val HEADER_H = 26
    const val ROW_H = 26
    const val BOX_W = 136
    const val BOX_H = 20
    val BOX_X = CONTENT_W - BOX_W - 8
    val CHECK_X = CONTENT_W - 17 - 12

    fun rowY(i: Int) = HEADER_H + i * ROW_H

    /** Full scroll height of the content. */
    val SCROLL_HEIGHT get() = HEADER_H + SETTINGS.size * ROW_H + 6

    private fun hover(component: Int): Pair<List<Int>, List<Int>> =
        listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, WHITE) to listOf(PohTeleportInterfaceImportTool.COLOUR_SCRIPT, component, ORANGE)

    fun build(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        b.frame(WIDTH, HEIGHT, "Settings")
        b.layer(MORE, 6, 5, 150, 24, WINDOW)
        b.stoneButton(MORE + 1, 150, 24, MORE, STONE)
        b.text(MORE + 10, 0, 0, 150, 24, MORE, fonts.p12, "Show <col=ffffff>more</col> information")
        CATEGORIES.forEachIndexed { i, name ->
            val c = category(i)
            val on = i == SELECTED_CATEGORY
            b.layer(c, CAT_X, CAT_Y + i * CAT_STEP, CAT_W, CAT_H, WINDOW, ops = if (name in CLICKABLE_CATEGORIES) listOf("View") else emptyList(), opBase = name)
            b.stoneButton(c + 1, CAT_W, CAT_H, c, if (on) STONE_IN else STONE)
            b.text(c + 10, 0, 0, CAT_W, CAT_H, c, fonts.p12, name, colour = if (on) WHITE else ORANGE)
        }
        b.text(SEARCH_LABEL, CONTENT_X + 4, 40, 50, 24, WINDOW, fonts.p12, "Search:", alignX = 0)
        b.rect(SEARCH_BOX, CONTENT_X + 54, 40, CONTENT_W + 18 - 54, 24, WINDOW, BOX_FILL, filled = true)
        b.rect(SEARCH_LINE, CONTENT_X + 54, 40, CONTENT_W + 18 - 54, 24, WINDOW, BOX_LINE)
        b.text(SEARCH_TEXT, CONTENT_X + 62, 40, CONTENT_W - 60, 24, WINDOW, fonts.p12, "Quest list", colour = WHITE, alignX = 0)
        b.rect(CONTENT_BACK, CONTENT_X, CONTENT_Y, CONTENT_W, CONTENT_H, WINDOW, 0x3E3529, filled = true)
        b.rect(CONTENT_LINE, CONTENT_X - 1, CONTENT_Y - 1, CONTENT_W + 18, CONTENT_H + 2, WINDOW, DARK_LINE)
        b.layer(CONTENT_BOX, CONTENT_X, CONTENT_Y, CONTENT_W + 16, CONTENT_H, WINDOW)
        b.layer(CONTENT, 0, 0, CONTENT_W, CONTENT_H, CONTENT_BOX)
        b.scrollbarFor(SCROLLBAR, CONTENT_W, 0, CONTENT_H, CONTENT_BOX, INTERFACE_ID, CONTENT)
        b.text(HEADER, 0, 0, CONTENT_W, HEADER_H, CONTENT, fonts.b12, "Quest List", colour = WHITE)
        SETTINGS.forEachIndexed { i, s ->
            val r = row(i)
            val y = rowY(i)
            val op =
                when (s.kind) {
                    Kind.DROPDOWN -> "Select"
                    Kind.CHECK -> "Toggle"
                    Kind.COLOUR -> "Pick colour"
                }
            b.layer(r, 0, y, CONTENT_W, ROW_H, CONTENT, ops = listOf(op), opBase = s.label)
            b.text(r + R_LABEL, 6, 0, if (s.kind == Kind.CHECK) CHECK_X - 10 else BOX_X - 10, ROW_H, r, fonts.p12, s.label, alignX = 0)
            b.graphic(r + R_CHECK, CHECK_X, (ROW_H - 17) / 2, 17, 17, r, ControlsSettingsInterfaceImportTool.CHECK_OFF).also { hideIf(b, r + R_CHECK, s.kind != Kind.CHECK) }
            val boxY = (ROW_H - BOX_H) / 2
            val box = s.kind != Kind.CHECK
            b.rect(r + R_FILL, BOX_X, boxY, BOX_W, BOX_H, r, BOX_FILL, filled = true, hidden = s.kind != Kind.DROPDOWN)
            b.rect(r + R_LINE, BOX_X, boxY, BOX_W, BOX_H, r, BOX_LINE, hidden = !box)
            val (over, leave) = hover((INTERFACE_ID shl 16) or (r + R_VALUE))
            b.add(
                Comp(
                    r + R_VALUE, TYPE_TEXT, BOX_X + 2, boxY, BOX_W - 22, BOX_H, r, hidden = s.kind != Kind.DROPDOWN, font = fonts.p11,
                    text = s.options.firstOrNull().orEmpty(), colour = ORANGE, alignX = 1, alignY = 1, onMouseOver = over, onMouseLeave = leave,
                ),
            )
            b.add(Comp(r + R_ARROW, TYPE_GRAPHIC, BOX_X + BOX_W - 18, boxY + 2, 16, 16, r, hidden = s.kind != Kind.DROPDOWN, graphic = KeybindingInterfaceImportTool.sprite(316), vflip = true))
            b.rect(r + R_SWATCH, BOX_X + 1, boxY + 1, BOX_W - 2, BOX_H - 2, r, 0xFF0000, filled = true, hidden = s.kind != Kind.COLOUR)
        }
        // the dropdown list last, so it covers the rows below it
        val listH = LIST_OPTIONS * OPTION_H + 4
        b.layer(LIST, BOX_X, 0, BOX_W, listH, CONTENT, hidden = true)
        b.rect(LIST + 1, 0, 0, BOX_W, listH, LIST, BOX_FILL, filled = true)
        b.rect(LIST + 2, 0, 0, BOX_W, listH, LIST, BOX_LINE)
        for (i in 0 until LIST_OPTIONS) {
            val o = option(i)
            val (over, leave) = hover((INTERFACE_ID shl 16) or (o + 1))
            b.add(Comp(o, 0, 2, 2 + i * OPTION_H, BOX_W - 4, OPTION_H, LIST, ops = listOf("Select"), opBase = "Option", onMouseOver = over, onMouseLeave = leave))
            b.text(o + 1, 4, 0, BOX_W - 8, OPTION_H, o, fonts.p11, "", alignX = 0)
        }
        return b.done(COUNT)
    }

    /** Rebuilds the last component with hidden = [hide] (the Builder's graphic() has no hidden flag). */
    private fun hideIf(b: Builder, id: Int, hide: Boolean) {
        if (!hide) return
        val i = b.list.indexOfFirst { it.id == id }
        b.list[i] = b.list[i].copy(hidden = true)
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
                require(max + 1 == INTERFACE_ID) { "first free interface is ${max + 1}, the tool has $INTERFACE_ID - fix the constant" }
            }
        } finally {
            library.close()
        }
        val mutations =
            build(fonts).map { c ->
                CacheMutation(
                    INDEX_INTERFACES, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                    expectedCurrentSha1 = previous["idx${INDEX_INTERFACES}_grp${INTERFACE_ID}_file${c.id}"],
                )
            }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
