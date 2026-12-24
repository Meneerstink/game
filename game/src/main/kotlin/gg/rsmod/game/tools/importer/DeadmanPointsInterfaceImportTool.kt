package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Builder
import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import java.io.File

/**
 * DMM-OSRS-GELIJK/04 (owner 13-12 'Ja, met onze regels'): the OSRS 'Deadman Points' window (OSRS interface 847, deadman_sp_points)
 * as the revision-667 interface [INTERFACE_ID], with OUR rules and numbers. It opens from the 'Points info' button of the Deadman
 * Tasks window 1184 ([N108InterfaceImportTool.W.INFO_HIT]).
 *
 * Source (read-only): pinned OpenRS2 2686 cache (`tools/cache667/osrs_ifdump.py ... 847`) and the clientscripts of
 * github.com/Joshua-F/osrs-dumps: [proc,deadman_sp_points_setup] (1870), _draw_general (1871), _draw_general_boss_button (1872),
 * _draw_bosses (1873), _draw_about (1874), script1875, deadman_points_show (1876), dynamic_stone_button_filled_main (5845);
 * rows: config/dump.dbrow deadman_points_info / deadman_points_boss_info.
 *  - 847:1 the window 480x314, centred; the steelborder (style 5: no title strip, no close button) sits 3 px in (474x308), so
 *    every OSRS coordinate is 3 less here ([Builder.frame] of 474x308).
 *  - title: b12, centred, y 10, h 35: 'Deadman Points - General' / '- Boss Points' / '- About' (0xff981f);
 *  - table 434x219 at (23,45) with a thinbox; page General = header 418x25 (white rect trans 240, line 0xb69362, 'Task' / 'Points' /
 *    'Notes') + scroll layer 418x192 + scrollbar at x 417; columns 150 / 116 (from x 149) / from x 264; a row is as high as its
 *    longest column (lines * 14 + 18, at least 43) with a black background of trans 190 / 225 in turn; two lines 0x635d55 in
 *    column 2; page Boss Points = 2 columns of 209, rows of 50 (icon 25x25, name 0xff981f, points 0xe6dbca); page About = four
 *    texts at y 10 / 50 / 85 / 150 over a black rect of trans 235;
 *  - three 140x25 stone buttons 15 px above the bottom, x -147 / 0 / +147 from the centre: About (General on the About page),
 *    Bosses (General on the boss page), Close.
 * OSRS builds the rows with cc_create from a dbtable; the 667 client has no dbtables, so the rows are static slots that the server
 * fills and places on open (DeadmanPointsUi: the numbers come from the code, not from the cache).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.DeadmanPointsInterfaceImportTool [--apply]
 *   [--replace-from-journal=<tx>]`. Writes interface [INTERFACE_ID], sprites [SPRITE_BASE]..[LAST_SPRITE] and the three new
 * components of 1184.
 */
object DeadmanPointsInterfaceImportTool {
    /** First free 667 interface (probe 23-12-2026: last interface group 1294). */
    const val INTERFACE_ID = 1295

    /** First free 667 sprite id (probe 23-12-2026: last sprite group 18308). */
    const val SPRITE_BASE = 18309

    /** OSRS icon_boss_25x25,0..64 -> [SPRITE_BASE] + n (graphic.sym: 4260.., 5621.., 6343..). */
    const val BOSS_ICONS = 65
    const val BREACH_ICON = SPRITE_BASE + BOSS_ICONS // OSRS headicons_pk_interface,7 (1096)
    const val BOSS_ICON = BREACH_ICON + 1 // OSRS league_3_boss_icons,14 (4059)
    const val PK_ICON = BREACH_ICON + 2 // OSRS headicons_pk_interface,0 (523)
    const val LAST_SPRITE = PK_ICON

    fun bossIcon(n: Int): Int = SPRITE_BASE + n.also { require(it in 0 until BOSS_ICONS) }

    fun osrsBossIcon(n: Int): Int =
        when {
            n < 40 -> 4260 + n
            n < 60 -> 5621 + n - 40
            else -> 6343 + n - 60
        }

    /** OSRS sprite -> 667 sprite, everything this tool imports. */
    fun spriteSources(): List<Pair<Int, Int>> =
        (0 until BOSS_ICONS).map { osrsBossIcon(it) to bossIcon(it) } + listOf(1096 to BREACH_ICON, 4059 to BOSS_ICON, 523 to PK_ICON)

    // The frame is the OSRS window minus the 3 px around the steelborder.
    const val WIDTH = 474
    const val HEIGHT = 308
    private const val INSET = 3

    const val TITLE_TEXT = DeathsOfficeInterfaceImportTool.FRAME_END // 14
    const val TABLE = TITLE_TEXT + 1
    const val BORDER_OUTER = TABLE + 1
    const val BORDER_INNER = TABLE + 2
    const val GENERAL = TABLE + 3
    const val HEADER = GENERAL + 1
    const val HEADER_BG = GENERAL + 2
    const val HEADER_LINE = GENERAL + 3
    const val HEAD_TASK = GENERAL + 4
    const val HEAD_POINTS = GENERAL + 5
    const val HEAD_NOTES = GENERAL + 6
    const val ROWS = GENERAL + 7 // 25: scroll layer
    const val ROWS_SCROLLBAR = ROWS + 1
    const val BOSSES = ROWS + 2 // 27
    const val BOSS_ROWS = BOSSES + 1 // scroll layer
    const val BOSS_SCROLLBAR = BOSSES + 2
    const val ABOUT = BOSSES + 3 // 30
    const val ABOUT_CONTENT = ABOUT + 1
    const val ABOUT_BG = ABOUT + 2
    const val ABOUT_TEXT_FIRST = ABOUT + 3 // 33..36
    const val BUTTON_FIRST = ABOUT_TEXT_FIRST + 4 // 37: left, middle, right

    /** Per button: click layer, normal look (layer + 9 pieces + label), hover look (layer + 9 pieces + label). */
    const val BUTTON_STRIDE = 23
    const val ROW_FIRST = BUTTON_FIRST + 3 * BUTTON_STRIDE // 106: per row bg, icon, task, points, notes
    const val ROW_STRIDE = 5
    const val ROW_SLOTS = 8
    const val R_BG = 0
    const val R_ICON = 1
    const val R_TASK = 2
    const val R_POINTS = 3
    const val R_NOTES = 4
    const val LINE_A = ROW_FIRST + ROW_SLOTS * ROW_STRIDE // 146
    const val LINE_B = LINE_A + 1

    /** The 'Boss Points' stone button of the boss row (same build as the bottom buttons). */
    const val BOSS_BUTTON = LINE_B + 1 // 148
    const val BOSS_BG_FIRST = BOSS_BUTTON + BUTTON_STRIDE // 171
    const val BOSS_SLOTS = 60
    const val BOSS_ROW_SLOTS = BOSS_SLOTS / 2 + 1
    const val BOSS_FIRST = BOSS_BG_FIRST + BOSS_ROW_SLOTS // 202: per boss icon, name, points
    const val BOSS_STRIDE = 3
    const val BOSS_LINE = BOSS_FIRST + BOSS_SLOTS * BOSS_STRIDE // 382
    const val COMPONENT_COUNT = BOSS_LINE + 1

    // OSRS measures (script 1871 / 1873), relative to their layer.
    const val TABLE_W = 434
    const val TABLE_H = 219
    const val VIEW_W = 418
    const val HEADER_H = 25
    const val ROWS_H = TABLE_H - HEADER_H - 2 // 192
    const val COL1_W = 150
    const val COL2_X = 149
    const val COL2_W = 115
    const val COL3_X = 264
    const val NOTES_X = COL3_X + 9
    const val NOTES_W = 135
    const val LINE_HEIGHT = 14
    const val ROW_PAD = 18
    const val ROW_MIN = 43
    const val BOSS_BUTTON_W = 85
    const val BOSS_BUTTON_H = 22
    const val BOSS_BUTTON_X = COL2_X + (COL2_W / 2 - BOSS_BUTTON_W / 2)
    const val BOSS_ROWS_H = 215
    const val BOSS_COL_W = 209
    const val BOSS_ROW_H = 50
    const val BUTTON_W = 140
    const val BUTTON_H = 25
    const val BUTTON_Y = 314 - BUTTON_H - 15 - INSET
    val BUTTON_X = intArrayOf(23 - INSET, 170 - INSET, 317 - INSET)
    val BUTTON_LABELS = listOf("About", "Bosses", "Close")

    const val ORANGE = 0xFF981F
    const val PALE = 0xE6DBCA
    const val SAND = 0xCCB794
    const val LINE = 0x635D55
    private const val HEADER_RULE = 0xB69362
    private const val WHITE = 0xFFFFFF
    private const val BLACK = 0x000000

    const val TITLE_PREFIX = "Deadman Points - "
    val PAGES = listOf("General", "Boss Points", "About")

    /** OSRS script 1874, with our sources and our first-kill multiplier (BossDeadmanPoints.FIRST_KILL_MULTIPLIER, tested). */
    val ABOUT_TEXTS =
        listOf(
            "Deadman Points are your main way of progressing in 78 Legacy Deadman.",
            "Earn points by playing the game: player kills, bosses, Breaches, Deadman emblems and Deadman Tasks, they all earn you points.",
            "The points are weighted to try and encourage trying out different things. The first time you kill a boss you'll get a 10x " +
                "multiplier on that bosses points. So explore and fight as many different things as you can!",
            "Note that bosses which spawn from Breaches don't count towards boss kills; however, they still reward a lot of points for " +
                "doing damage!",
        )
    val ABOUT_Y = intArrayOf(10, 50, 85, 150)
    val ABOUT_COLOURS = intArrayOf(PALE, SAND, PALE, SAND)

    fun button(index: Int): Int = BUTTON_FIRST + index * BUTTON_STRIDE

    fun normal(button: Int): Int = button + 1

    fun normalLabel(button: Int): Int = button + 11

    fun hover(button: Int): Int = button + 12

    fun hoverLabel(button: Int): Int = button + 22

    fun row(index: Int): Int = ROW_FIRST + index * ROW_STRIDE

    fun bossBg(row: Int): Int = BOSS_BG_FIRST + row

    fun boss(index: Int): Int = BOSS_FIRST + index * BOSS_STRIDE

    private fun packed(component: Int) = (INTERFACE_ID shl 16) or component

    /** The existing hide/show clientscript of the start-location buttons (5468: hide arg 0, show arg 1). */
    const val HOVER_SCRIPT = DmmStartLocationInterfaceImportTool.HOVER_SCRIPT

    fun mouseOver(button: Int): List<Int> = listOf(HOVER_SCRIPT, packed(normal(button)), packed(hover(button)))

    fun mouseLeave(button: Int): List<Int> = listOf(HOVER_SCRIPT, packed(hover(button)), packed(normal(button)))

    private fun Builder.patchLast(change: (Comp) -> Comp) {
        list[list.lastIndex] = change(list.last())
    }

    private fun Builder.box(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, colour: Int, transparency: Int = 0, hidden: Boolean = false) {
        rect(id, x, y, w, h, parent, colour, filled = true, hidden = hidden)
        patchLast { it.copy(transparency = transparency) }
    }

    /** OSRS dynamic_stone_button_filled (5845): v2_stone_button, on the mouse v2_stone_button_in with a white label. */
    private fun Builder.stone(id: Int, x: Int, y: Int, w: Int, h: Int, parent: Int, label: String, hidden: Boolean = false) {
        layer(id, x, y, w, h, parent, hidden = hidden, ops = listOf(label))
        patchLast { it.copy(onMouseOver = mouseOver(id), onMouseLeave = mouseLeave(id)) }
        layer(normal(id), 0, 0, w, h, id)
        stoneButton(normal(id) + 1, w, h, normal(id), 913)
        text(normalLabel(id), 0, 0, w, h, normal(id), fonts.p11, label, colour = DeathsOfficeInterfaceImportTool.BUTTON_TEXT)
        layer(hover(id), 0, 0, w, h, id, hidden = true)
        stoneButton(hover(id) + 1, w, h, hover(id), 921, backing = 897)
        text(hoverLabel(id), 0, 0, w, h, hover(id), fonts.p11, label, colour = WHITE)
    }

    fun components(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> {
        val b = Builder(fonts)
        val window = DeathsOfficeInterfaceImportTool.WINDOW
        b.frame(WIDTH, HEIGHT, "")
        // Steelborder style 5: no title strip (12) and no close button (13); the slots stay, hidden.
        listOf(12, DeathsOfficeInterfaceImportTool.CLOSE).forEach { id ->
            val at = b.list.indexOfFirst { it.id == id }
            b.list[at] = b.list[at].copy(hidden = true, ops = emptyList())
        }
        b.text(TITLE_TEXT, 0, 10 - INSET, WIDTH, 35, window, fonts.b12, TITLE_PREFIX + PAGES[0], colour = ORANGE)
        b.layer(TABLE, 23 - INSET, 45 - INSET, TABLE_W, TABLE_H, window)
        b.rect(BORDER_OUTER, 0, 0, TABLE_W, TABLE_H, TABLE, DeathsOfficeInterfaceImportTool.THINBOX_OUTER)
        b.rect(BORDER_INNER, 1, 1, TABLE_W - 2, TABLE_H - 2, TABLE, DeathsOfficeInterfaceImportTool.THINBOX_INNER)

        // Page General.
        b.layer(GENERAL, 0, 0, TABLE_W, TABLE_H, TABLE)
        b.layer(HEADER, 0, 0, VIEW_W, HEADER_H, GENERAL)
        b.box(HEADER_BG, 1, 1, VIEW_W - 2, 23, HEADER, WHITE, transparency = 240)
        b.box(HEADER_LINE, 2, 24, VIEW_W, 1, HEADER, HEADER_RULE)
        b.text(HEAD_TASK, 0, 0, COL1_W, HEADER_H, HEADER, fonts.p11, "Task", colour = ORANGE)
        b.text(HEAD_POINTS, COL2_X, 0, COL2_W + 1, HEADER_H, HEADER, fonts.p11, "Points", colour = ORANGE)
        b.text(HEAD_NOTES, COL3_X, 0, 156, HEADER_H, HEADER, fonts.p11, "Notes", colour = ORANGE)
        b.layer(ROWS, 0, HEADER_H, VIEW_W, ROWS_H, GENERAL)
        b.scrollbarFor(ROWS_SCROLLBAR, VIEW_W - 1, 0, TABLE_H, GENERAL, INTERFACE_ID, ROWS)
        for (r in 0 until ROW_SLOTS) {
            val base = row(r)
            val y = r * ROW_MIN
            b.box(base + R_BG, 0, y, TABLE_W, ROW_MIN, ROWS, BLACK, transparency = if (r % 2 == 0) 190 else 225, hidden = true)
            b.graphic(base + R_ICON, 10, y + 9, 25, 25, ROWS, PK_ICON)
            b.patchLast { it.copy(hidden = true) }
            b.text(base + R_TASK, 40, y, COL1_W, ROW_MIN, ROWS, fonts.p11, "", colour = ORANGE, alignX = 0, lineHeight = LINE_HEIGHT, hidden = true)
            b.text(base + R_POINTS, COL2_X, y, COL2_W, ROW_MIN, ROWS, fonts.p11, "", colour = ORANGE, lineHeight = LINE_HEIGHT, hidden = true)
            b.text(base + R_NOTES, NOTES_X, y, NOTES_W, ROW_MIN, ROWS, fonts.p11, "", colour = ORANGE, lineHeight = LINE_HEIGHT, hidden = true)
        }
        b.box(LINE_A, COL2_X + 1, 0, 1, ROWS_H, ROWS, LINE)
        b.box(LINE_B, COL2_X + COL2_W, 0, 1, ROWS_H, ROWS, LINE)
        b.stone(BOSS_BUTTON, BOSS_BUTTON_X, ROW_MIN + (ROW_MIN - BOSS_BUTTON_H) / 2, BOSS_BUTTON_W, BOSS_BUTTON_H, ROWS, "Boss Points", hidden = true)

        // Page Boss Points.
        b.layer(BOSSES, 0, 0, TABLE_W, TABLE_H, TABLE, hidden = true)
        b.layer(BOSS_ROWS, 0, 2, VIEW_W, BOSS_ROWS_H, BOSSES)
        b.scrollbarFor(BOSS_SCROLLBAR, VIEW_W - 1, 0, TABLE_H, BOSSES, INTERFACE_ID, BOSS_ROWS)
        for (r in 0 until BOSS_ROW_SLOTS) {
            b.box(bossBg(r), 0, r * BOSS_ROW_H, VIEW_W, BOSS_ROW_H, BOSS_ROWS, BLACK, transparency = if (r % 2 == 0) 190 else 225, hidden = true)
        }
        for (i in 0 until BOSS_SLOTS) {
            val base = boss(i)
            val x = (i % 2) * BOSS_COL_W
            val y = (i / 2) * BOSS_ROW_H
            b.graphic(base, x + 16, y + BOSS_ROW_H / 2 - 25 / 2, 25, 25, BOSS_ROWS, BOSS_ICON)
            b.patchLast { it.copy(hidden = true) }
            b.text(base + 1, x + 12, y - 9, BOSS_COL_W, BOSS_ROW_H, BOSS_ROWS, fonts.p11, "", colour = ORANGE, hidden = true)
            b.text(base + 2, x + 12, y + 9, BOSS_COL_W, BOSS_ROW_H, BOSS_ROWS, fonts.p11, "", colour = PALE, hidden = true)
        }
        b.box(BOSS_LINE, BOSS_COL_W, 2, 1, BOSS_ROWS_H, BOSS_ROWS, LINE)

        // Page About.
        b.layer(ABOUT, 0, 0, TABLE_W, TABLE_H, TABLE, hidden = true)
        b.layer(ABOUT_CONTENT, 0, 2, TABLE_W, BOSS_ROWS_H, ABOUT)
        b.box(ABOUT_BG, 0, 0, TABLE_W - 2, BOSS_ROWS_H - 2, ABOUT_CONTENT, BLACK, transparency = 235)
        ABOUT_TEXTS.forEachIndexed { i, text ->
            b.text(ABOUT_TEXT_FIRST + i, 10, ABOUT_Y[i], TABLE_W - 20, BOSS_ROWS_H - 20, ABOUT_CONTENT, fonts.p11, text, colour = ABOUT_COLOURS[i], alignY = 0, lineHeight = 12)
        }

        BUTTON_LABELS.forEachIndexed { i, label -> b.stone(button(i), BUTTON_X[i], BUTTON_Y, BUTTON_W, BUTTON_H, window, label) }
        return b.done(COMPONENT_COUNT)
    }

    /** The three components the 'Points info' button adds to the Deadman Tasks window 1184. */
    fun taskWindowButton(fonts: LootKeyInterfaceImportTool.Fonts): List<Comp> =
        N108InterfaceImportTool.taskWindow(fonts).filter { it.id >= N108InterfaceImportTool.W.INFO_BG }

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
        val tasks = N108InterfaceImportTool.TASK_WINDOW
        val mutations = mutableListOf<CacheMutation>()
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { source ->
            spriteSources().forEach { (osrs, local) ->
                val bytes = source.file(sprites, osrs, 0) ?: error("OSRS sprite $osrs missing")
                mutations += CacheMutation(sprites, local, 0, bytes, "sprite osrs:$osrs -> 667:$local", expectedCurrentSha1 = previous[key(sprites, local, 0)])
            }
        }
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val fonts =
            try {
                val old = library.index(interfaces).archive(INTERFACE_ID)
                require(old == null || previous.keys.any { it.startsWith("idx${interfaces}_grp${INTERFACE_ID}_") }) {
                    "interface $INTERFACE_ID already exists (re-import: --replace-from-journal=<tx of the last apply>)"
                }
                require((old?.fileIds()?.maxOrNull() ?: -1) < COMPONENT_COUNT) { "interface $INTERFACE_ID has more files than this layout writes" }
                spriteSources().forEach { (_, local) ->
                    require(library.index(sprites).archive(local) == null || key(sprites, local, 0) in previous) { "sprite $local already exists" }
                }
                require(library.data(sprites, DeathsOfficeInterfaceImportTool.sprite(913), 0) != null) { "stone button sprites missing" }
                require(library.data(DeathsOfficeInterfaceImportTool.INDEX_CLIENTSCRIPTS, HOVER_SCRIPT, 0) != null) { "hover script $HOVER_SCRIPT missing" }
                val taskFiles = library.index(interfaces).archive(tasks)?.fileIds()?.toSet() ?: emptySet()
                require(N108InterfaceImportTool.W.INFO_BG - 1 in taskFiles) { "interface $tasks is not the layout this tool extends" }
                (N108InterfaceImportTool.W.INFO_BG until N108InterfaceImportTool.W.COUNT).forEach { id ->
                    require(id !in taskFiles || key(interfaces, tasks, id) in previous) { "interface $tasks:$id already exists" }
                }
                LootKeyInterfaceImportTool.fonts(library)
            } finally {
                library.close()
            }
        components(fonts).forEach { c ->
            mutations += CacheMutation(
                interfaces, INTERFACE_ID, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $INTERFACE_ID:${c.id} type=${c.type}",
                expectedCurrentSha1 = previous[key(interfaces, INTERFACE_ID, c.id)],
            )
        }
        taskWindowButton(fonts).forEach { c ->
            mutations += CacheMutation(
                interfaces, tasks, c.id, DeathsOfficeInterfaceImportTool.encode(c), "interface $tasks:${c.id} type=${c.type} (Points info)",
                expectedCurrentSha1 = previous[key(interfaces, tasks, c.id)],
            )
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write interface $INTERFACE_ID, sprites $SPRITE_BASE..$LAST_SPRITE and $tasks:${N108InterfaceImportTool.W.INFO_BG}..")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
