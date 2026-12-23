package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.tools.importer.DeadmanPointsInterfaceImportTool
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setInterfaceEvents
import gg.rsmod.plugins.content.mechanics.deadman.BossDeadmanPoints
import gg.rsmod.plugins.content.mechanics.pvp.Killstreaks
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachPoints
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem

/**
 * DMM-OSRS-GELIJK/04 (owner 13-12 'Ja, met onze regels'): the OSRS 'Deadman Points' window (OSRS 847, here interface 1295 of
 * [DeadmanPointsInterfaceImportTool]) with OUR rules. Three pages as in OSRS: General (what pays how much), Boss Points (points per
 * boss) and About. Every number shown comes from the code that pays it, never from the cache. It opens from 'Points info' in the
 * Deadman Tasks window.
 *
 * OSRS builds the rows with cc_create (scripts 1871 / 1873); here the cache holds hidden slots and this object places them with
 * the same sums.
 */
object DeadmanPointsUi {
    val T = DeadmanPointsInterfaceImportTool
    const val INTERFACE = DeadmanPointsInterfaceImportTool.INTERFACE_ID

    const val PAGE_GENERAL = 0
    const val PAGE_BOSSES = 1
    const val PAGE_ABOUT = 2

    private val PAGE = AttributeKey<Int>()
    private const val EVENTS_OP1 = 0x2
    private const val FONT = "p11_full"

    /** A row of the General page; [sprite] is a cache sprite id, or [spriteName] an N108 sprite; [points] null = the 'Boss Points' button. */
    class Row(
        val task: String,
        val sprite: Int,
        val spriteName: String?,
        val iconW: Int,
        val iconH: Int,
        val dx: Int,
        val points: String?,
        val notes: String,
    )

    /** OSRS dbrows deadman_points_info, with our sources and our numbers. */
    fun rows(): List<Row> =
        listOf(
            Row(
                "Player<br> - Kill", T.PK_ICON, null, 25, 25, 0, "${Killstreaks.DEADMAN_POINTS_PER_KILL}",
                "Awarded per valid player kill.<br>+1 per ${Killstreaks.STREAK_KILLS_PER_BONUS} kills on your killstreak, up to +${Killstreaks.STREAK_BONUS_MAX}.",
            ),
            Row(
                "Boss<br> - Kill", T.BOSS_ICON, null, 20, 20, -4, null,
                "Gained per boss kill.<br>${BossDeadmanPoints.FIRST_KILL_MULTIPLIER}x multiplier for the first kill of the boss.<br>" +
                    "Half points for a kill beyond the ${BossDeadmanPoints.FULL_POINTS_KILLS}th.",
            ),
            Row(
                "Breaches", T.BREACH_ICON, null, 25, 25, 0, "1",
                "Awarded per point of damage dealt to any boss spawned from a Breach.<br>Cap of ${N108Ui.number(BreachPoints.DP_CAP)} points from breach bosses.",
            ),
            Row(
                "Deadman<br>emblem", -1, "zi_ic_emblem", 16, 16, 0,
                DeadmanEmblem.POINTS.withIndex().joinToString("<br>") { (tier, points) -> "Tier ${tier + 1} = ${N108Ui.number(points)}" },
                "Awarded when an emblem is cashed in.",
            ),
            Row(
                "Deadman<br> - Task", -1, "tk_all19", 21, 19, 0,
                DeadmanTasks.Tier.values().joinToString("<br>") { "${it.title} = ${DeadmanTasks.DP.getValue(it)}" },
                "Awarded per task completion.<br>Bonus for completing a whole tier: " +
                    DeadmanTasks.Tier.values().joinToString(" / ") { "${DeadmanTasks.TIER_BONUS.getValue(it)}" } + ".",
            ),
        )

    /** How many lines [text] takes at [width] px: '<br>' breaks, and each piece wraps on words like the 667 text component. */
    fun lines(text: String, width: Int, measure: (String) -> Int): Int {
        val space = measure(" ")
        return text.split("<br>").sumOf { piece ->
            var lines = 1
            var line = 0
            for (word in piece.trim().split(' ')) {
                val w = measure(word)
                if (line > 0 && line + space + w > width) {
                    lines++
                    line = w
                } else {
                    line += (if (line > 0) space else 0) + w
                }
            }
            lines
        }
    }

    /** A placed General row (OSRS script 1871): the row is as high as its longest column, the icon + text sit centred in column 1. */
    class Placed(val row: Row, val y: Int, val h: Int, val iconX: Int, val iconY: Int, val taskX: Int)

    fun layout(measure: (String) -> Int): List<Placed> {
        var y = 0
        return rows().map { row ->
            val most = maxOf(
                lines(row.task, T.COL1_W, measure),
                if (row.points == null) 1 else lines(row.points, T.COL2_W, measure),
                lines(row.notes, T.NOTES_W, measure),
            )
            val h = maxOf(most * T.LINE_HEIGHT + T.ROW_PAD, T.ROW_MIN)
            val block = row.task.split("<br>").maxOf(measure) + 4 + row.iconW
            val left = T.COL1_W / 2 - block / 2
            Placed(row, y, h, left + row.dx, y + h / 2 - row.iconH / 2, left + row.iconW + 4).also { y += h }
        }
    }

    /** A boss of the Boss Points page; [sprite] is the cache sprite, [generic] = our boss without an OSRS icon (20 px league icon). */
    class Boss(val name: String, val points: Int, val sprite: Int, val generic: Boolean)

    /** OSRS icon_boss_25x25,N per boss (dbrows deadman_points_boss_info); bosses that OSRS has no icon for are not in here. */
    val OSRS_ICON: Map<String, Int> =
        mapOf(
            "tztok-jad" to 48, "corporeal beast" to 27, "kree'arra" to 25, "general graardor" to 22, "commander zilyana" to 24,
            "kalphite queen" to 10, "k'ril tsutsaroth" to 23, "dagannoth rex" to 33, "dagannoth prime" to 34, "dagannoth supreme" to 32,
            "giant mole" to 3, "chaos elemental" to 40, "artio" to 41, "callisto" to 41, "spindel" to 43, "venenatis" to 43,
            "calvar'ion" to 42, "vet'ion" to 42, "the mimic" to 0, "scorpia" to 47, "king black dragon" to 14, "nex" to 31,
            "chaos fanatic" to 44, "crazy archaeologist" to 45,
        )
    const val ICON_BARROWS = 7
    const val ICON_COX = 28
    const val ICON_TOA = 37
    const val ICON_TOA_EXPERT = 38

    private val NAMES = mapOf("tztok-jad" to "TzTok-Jad")

    fun displayName(key: String): String =
        NAMES[key] ?: key.split(' ').joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

    /** Every source that pays per kill / chest / completion, alphabetical like OSRS (the three Tombs of Amascut levels in their order). */
    fun bosses(): List<Boss> {
        val kills = BossDeadmanPoints.PER_KILL.map { (key, points) ->
            val n = OSRS_ICON[key]
            displayName(key) to Boss(displayName(key), points, if (n == null) T.BOSS_ICON else T.bossIcon(n), n == null)
        }
        val others = listOf(
            "Barrows chest" to Boss("Barrows chest", BossDeadmanPoints.BARROWS, T.bossIcon(ICON_BARROWS), false),
            "Chambers of Xeric" to Boss("Chambers of Xeric", BossDeadmanPoints.COX, T.bossIcon(ICON_COX), false),
            "Tombs of Amascut 0" to Boss("Tombs of Amascut: Entry", BossDeadmanPoints.toa(0), T.bossIcon(ICON_TOA), false),
            "Tombs of Amascut 1" to Boss("Tombs of Amascut: Normal", BossDeadmanPoints.toa(150), T.bossIcon(ICON_TOA), false),
            "Tombs of Amascut 2" to Boss("Tombs of Amascut: Expert", BossDeadmanPoints.toa(300), T.bossIcon(ICON_TOA_EXPERT), false),
        )
        return (kills + others).sortedBy { it.first.lowercase() }.map { it.second }
    }

    /** OSRS script 1873: rows = n / 2 + 1 backgrounds. */
    fun bossRows(count: Int): Int = count / 2 + 1

    fun isOpen(player: Player) = player.interfaces.isVisible(INTERFACE)

    fun open(player: Player) {
        player.openInterface(INTERFACE, InterfaceDestination.MAIN_SCREEN)
        N108Ui.reset(player, INTERFACE)
        for (b in 0 until 3) player.setInterfaceEvents(INTERFACE, T.button(b), -1..-1, EVENTS_OP1)
        player.setInterfaceEvents(INTERFACE, T.BOSS_BUTTON, -1..-1, EVENTS_OP1)
        drawGeneral(player)
        drawBosses(player)
        page(player, PAGE_GENERAL)
    }

    /** The left button: About (back to General on the About page); the middle: Bosses (General on the boss page); the right: Close. */
    fun click(player: Player, button: Int) {
        if (!isOpen(player)) return
        val now = player.attr[PAGE] ?: PAGE_GENERAL
        when (button) {
            0 -> page(player, if (now == PAGE_ABOUT) PAGE_GENERAL else PAGE_ABOUT)
            1 -> page(player, if (now == PAGE_BOSSES) PAGE_GENERAL else PAGE_BOSSES)
            2 -> player.closeInterface(INTERFACE)
        }
    }

    /** The labels of the three bottom buttons on [page]. */
    fun buttonLabels(page: Int): List<String> =
        listOf(if (page == PAGE_ABOUT) "General" else T.BUTTON_LABELS[0], if (page == PAGE_BOSSES) "General" else T.BUTTON_LABELS[1], T.BUTTON_LABELS[2])

    fun page(player: Player, page: Int) {
        if (!isOpen(player)) return
        val i = INTERFACE
        player.attr[PAGE] = page
        N108Ui.hidden(player, i, T.GENERAL, page != PAGE_GENERAL)
        N108Ui.hidden(player, i, T.BOSSES, page != PAGE_BOSSES)
        N108Ui.hidden(player, i, T.ABOUT, page != PAGE_ABOUT)
        N108Ui.text(player, i, T.TITLE_TEXT, T.TITLE_PREFIX + T.PAGES[page])
        buttonLabels(page).forEachIndexed { b, label ->
            val button = T.button(b)
            N108Ui.text(player, i, T.normalLabel(button), label)
            N108Ui.text(player, i, T.hoverLabel(button), label)
            N108Ui.op(player, i, button, label)
        }
    }

    private fun drawGeneral(player: Player) {
        val i = INTERFACE
        val world = player.world
        val placed = layout { N108Ui.textWidth(world, FONT, it) }
        placed.forEachIndexed { r, p ->
            val base = T.row(r)
            N108Ui.pos(player, i, base + T.R_BG, 0, p.y)
            N108Ui.size(player, i, base + T.R_BG, T.TABLE_W, p.h)
            N108Ui.hidden(player, i, base + T.R_BG, false)
            val icon = base + T.R_ICON
            if (p.row.spriteName != null) {
                N108Ui.sprite(player, i, icon, p.row.spriteName)
            } else {
                player.setComponentSprite(i, icon, p.row.sprite)
            }
            N108Ui.size(player, i, icon, p.row.iconW, p.row.iconH)
            N108Ui.pos(player, i, icon, p.iconX, p.iconY)
            N108Ui.hidden(player, i, icon, false)
            N108Ui.pos(player, i, base + T.R_TASK, p.taskX, p.y)
            N108Ui.size(player, i, base + T.R_TASK, T.COL1_W, p.h)
            N108Ui.text(player, i, base + T.R_TASK, p.row.task)
            N108Ui.hidden(player, i, base + T.R_TASK, false)
            if (p.row.points != null) {
                N108Ui.pos(player, i, base + T.R_POINTS, T.COL2_X, p.y)
                N108Ui.size(player, i, base + T.R_POINTS, T.COL2_W, p.h)
                N108Ui.text(player, i, base + T.R_POINTS, p.row.points)
                N108Ui.hidden(player, i, base + T.R_POINTS, false)
            } else {
                N108Ui.pos(player, i, T.BOSS_BUTTON, T.BOSS_BUTTON_X, p.y + p.h / 2 - T.BOSS_BUTTON_H / 2)
                N108Ui.hidden(player, i, T.BOSS_BUTTON, false)
            }
            N108Ui.pos(player, i, base + T.R_NOTES, T.NOTES_X, p.y)
            N108Ui.size(player, i, base + T.R_NOTES, T.NOTES_W, p.h)
            N108Ui.text(player, i, base + T.R_NOTES, p.row.notes)
            N108Ui.hidden(player, i, base + T.R_NOTES, false)
        }
        val total = maxOf(placed.sumOf { it.h }, T.ROWS_H)
        N108Ui.size(player, i, T.LINE_A, 1, total)
        N108Ui.size(player, i, T.LINE_B, 1, total)
        N108Ui.scroll(player, i, T.ROWS, T.ROWS_SCROLLBAR, total)
    }

    private fun drawBosses(player: Player) {
        val i = INTERFACE
        val list = bosses().take(T.BOSS_SLOTS)
        val rows = bossRows(list.size)
        for (r in 0 until rows) N108Ui.hidden(player, i, T.bossBg(r), false)
        list.forEachIndexed { n, boss ->
            val base = T.boss(n)
            player.setComponentSprite(i, base, boss.sprite)
            if (boss.generic) {
                // The league boss icon is 20 px: keep it 20 px, centred in the 25 px slot.
                val x = (n % 2) * T.BOSS_COL_W + 16
                val y = (n / 2) * T.BOSS_ROW_H + T.BOSS_ROW_H / 2 - 25 / 2
                N108Ui.size(player, i, base, 20, 20)
                N108Ui.pos(player, i, base, x + 2, y + 2)
            }
            N108Ui.hidden(player, i, base, false)
            N108Ui.text(player, i, base + 1, boss.name)
            N108Ui.hidden(player, i, base + 1, false)
            N108Ui.text(player, i, base + 2, "${boss.points}")
            N108Ui.hidden(player, i, base + 2, false)
        }
        val height = maxOf(rows * T.BOSS_ROW_H, T.BOSS_ROWS_H)
        N108Ui.size(player, i, T.BOSS_LINE, 1, height)
        N108Ui.scroll(player, i, T.BOSS_ROWS, T.BOSS_SCROLLBAR, height)
    }
}
