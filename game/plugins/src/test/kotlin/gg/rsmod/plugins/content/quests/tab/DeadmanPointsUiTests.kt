package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.tools.importer.DeadmanPointsInterfaceImportTool
import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.N108InterfaceImportTool
import gg.rsmod.plugins.content.mechanics.deadman.BossDeadmanPoints
import gg.rsmod.plugins.content.mechanics.pvp.Killstreaks
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachPoints
import gg.rsmod.plugins.content.mechanics.pvp.emblem.DeadmanEmblem
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** DMM-OSRS-GELIJK/04: the OSRS Deadman Points window (847 -> 1295) with our rules; the numbers come from the code that pays. */
class DeadmanPointsUiTests {
    private val tool = DeadmanPointsInterfaceImportTool
    private val fonts = LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)
    private val measure: (String) -> Int = { it.length * 5 }

    @Test
    fun `the window has the OSRS frame without close button, the title and the three bottom buttons at the OSRS spots`() {
        val comps = tool.components(fonts)
        assertEquals(tool.COMPONENT_COUNT, comps.size)
        val byId = comps.associateBy { it.id }
        assertTrue(byId.getValue(12).hidden, "steelborder style 5 has no title strip")
        assertTrue(byId.getValue(13).hidden, "steelborder style 5 has no close button")
        assertEquals("Deadman Points - General", byId.getValue(tool.TITLE_TEXT).text)
        assertEquals(0xFF981F, byId.getValue(tool.TITLE_TEXT).colour)
        // OSRS 847: 140x25, 15 px above the bottom of the 314 high window, x 23 / 170 / 317; minus the 3 px of the steelborder.
        listOf(20, 167, 314).forEachIndexed { i, x ->
            val b = byId.getValue(tool.button(i))
            assertEquals(x to 271, b.x to b.y)
            assertEquals(140 to 25, b.width to b.height)
            assertEquals(listOf(tool.BUTTON_LABELS[i]), b.ops)
            assertEquals(tool.BUTTON_LABELS[i], byId.getValue(tool.normalLabel(b.id)).text)
            assertEquals(tool.BUTTON_LABELS[i], byId.getValue(tool.hoverLabel(b.id)).text)
            assertEquals(false, byId.getValue(tool.normal(b.id)).hidden)
            assertEquals(true, byId.getValue(tool.hover(b.id)).hidden)
        }
        assertEquals(false, byId.getValue(tool.GENERAL).hidden)
        assertEquals(true, byId.getValue(tool.BOSSES).hidden)
        assertEquals(true, byId.getValue(tool.ABOUT).hidden)
        // The table of 434x219 at (23,45) in OSRS.
        val table = byId.getValue(tool.TABLE)
        assertEquals(listOf(20, 42, 434, 219), listOf(table.x, table.y, table.width, table.height))
        // Every row slot starts hidden: the server shows what it fills.
        (0 until tool.ROW_SLOTS).forEach { r -> (0 until tool.ROW_STRIDE).forEach { assertTrue(byId.getValue(tool.row(r) + it).hidden) } }
        (0 until tool.BOSS_SLOTS).forEach { n -> (0 until tool.BOSS_STRIDE).forEach { assertTrue(byId.getValue(tool.boss(n) + it).hidden) } }
        assertTrue(byId.getValue(tool.BOSS_BUTTON).hidden)
    }

    @Test
    fun `the sprites are the 65 OSRS boss icons and the three row icons on their own new ids`() {
        val sources = tool.spriteSources()
        assertEquals(tool.BOSS_ICONS + 3, sources.size)
        assertEquals((tool.SPRITE_BASE..tool.LAST_SPRITE).toList(), sources.map { it.second })
        assertEquals(sources.size, sources.map { it.first }.toSet().size)
        assertEquals(4260, tool.osrsBossIcon(0))
        assertEquals(5621, tool.osrsBossIcon(40))
        assertEquals(6343, tool.osrsBossIcon(60))
    }

    @Test
    fun `the General rows show the numbers of the code that pays them`() {
        val rows = DeadmanPointsUi.rows()
        assertTrue(rows.size <= tool.ROW_SLOTS)
        assertEquals(listOf("Player<br> - Kill", "Boss<br> - Kill", "Breaches", "Deadman<br>emblem", "Deadman<br> - Task"), rows.map { it.task })
        assertEquals("${Killstreaks.DEADMAN_POINTS_PER_KILL}", rows[0].points)
        assertTrue(rows[0].notes.contains("+1 per ${Killstreaks.STREAK_KILLS_PER_BONUS} kills"))
        assertTrue(rows[0].notes.contains("up to +${Killstreaks.STREAK_BONUS_MAX}."))
        assertEquals(null, rows[1].points, "the boss row has the Boss Points button")
        assertEquals(1, rows.count { it.points == null })
        assertTrue(rows[1].notes.contains("${BossDeadmanPoints.FIRST_KILL_MULTIPLIER}x multiplier"))
        assertTrue(rows[1].notes.contains("beyond the ${BossDeadmanPoints.FULL_POINTS_KILLS}th"))
        assertTrue(rows[2].notes.contains("Cap of 42,000 points"))
        assertEquals(42_000, BreachPoints.DP_CAP)
        assertEquals("Tier 1 = 60<br>Tier 2 = 110<br>Tier 3 = 200<br>Tier 4 = 360<br>Tier 5 = 650<br>Tier 6 = 1,150", rows[3].points)
        assertEquals(6, DeadmanEmblem.POINTS.size)
        DeadmanEmblem.POINTS.forEach { assertTrue(rows[3].points!!.contains("= ${N108Ui.number(it)}")) }
        DeadmanTasks.Tier.values().forEach { assertTrue(rows[4].points!!.contains("${it.title} = ${DeadmanTasks.DP.getValue(it)}")) }
        assertTrue(rows[4].notes.contains(DeadmanTasks.Tier.values().joinToString(" / ") { "${DeadmanTasks.TIER_BONUS.getValue(it)}" }))
        assertTrue(tool.ABOUT_TEXTS[2].contains("${BossDeadmanPoints.FIRST_KILL_MULTIPLIER}x multiplier"), "the About text names our first-kill multiplier")
    }

    @Test
    fun `a General row is as high as its longest column and the rows follow each other`() {
        assertEquals(1, DeadmanPointsUi.lines("Breaches", 150, measure))
        assertEquals(2, DeadmanPointsUi.lines("Boss<br> - Kill", 150, measure))
        // 40 px per word of 8 letters, 5 px space: two words fit in 90 px, the third wraps.
        assertEquals(2, DeadmanPointsUi.lines("aaaaaaaa bbbbbbbb cccccccc", 90, measure))
        assertEquals(3, DeadmanPointsUi.lines("aaaaaaaa bbbbbbbb cccccccc<br>dddd", 90, measure))
        val placed = DeadmanPointsUi.layout(measure)
        var y = 0
        placed.forEach { p ->
            assertEquals(y, p.y)
            val most = maxOf(
                DeadmanPointsUi.lines(p.row.task, tool.COL1_W, measure),
                p.row.points?.let { DeadmanPointsUi.lines(it, tool.COL2_W, measure) } ?: 1,
                DeadmanPointsUi.lines(p.row.notes, tool.NOTES_W, measure),
            )
            assertEquals(maxOf(most * 14 + 18, 43), p.h, p.row.task)
            // Icon + 4 px + text sit centred in the 150 px column; the icon is centred on the row.
            val block = p.row.task.split("<br>").maxOf(measure) + 4 + p.row.iconW
            assertEquals(75 - block / 2 + p.row.dx, p.iconX)
            assertEquals(75 - block / 2 + p.row.iconW + 4, p.taskX)
            assertEquals(p.y + p.h / 2 - p.row.iconH / 2, p.iconY)
            y += p.h
        }
        // The emblem row lists six tiers: 6 lines.
        assertEquals(6 * 14 + 18, placed[3].h)
    }

    @Test
    fun `the boss page lists every paying boss with its points, alphabetical, with an OSRS icon where OSRS has one`() {
        val bosses = DeadmanPointsUi.bosses()
        assertTrue(bosses.size <= tool.BOSS_SLOTS)
        assertTrue(DeadmanPointsUi.bossRows(bosses.size) <= tool.BOSS_ROW_SLOTS)
        BossDeadmanPoints.PER_KILL.forEach { (key, points) ->
            val boss = assertNotNull(bosses.singleOrNull { it.name.lowercase() == key }, key)
            assertEquals(points, boss.points, key)
            val n = DeadmanPointsUi.OSRS_ICON[key]
            assertEquals(if (n == null) tool.BOSS_ICON else tool.SPRITE_BASE + n, boss.sprite, key)
            assertEquals(n == null, boss.generic, key)
        }
        assertEquals("TzTok-Jad", bosses.single { it.name.lowercase() == "tztok-jad" }.name)
        assertEquals("K'ril Tsutsaroth", DeadmanPointsUi.displayName("k'ril tsutsaroth"))
        assertEquals("King Black Dragon", DeadmanPointsUi.displayName("king black dragon"))
        assertEquals(BossDeadmanPoints.BARROWS, bosses.single { it.name == "Barrows chest" }.points)
        assertEquals(BossDeadmanPoints.COX, bosses.single { it.name == "Chambers of Xeric" }.points)
        assertEquals(
            listOf("Tombs of Amascut: Entry" to 100, "Tombs of Amascut: Normal" to 120, "Tombs of Amascut: Expert" to 150),
            bosses.filter { it.name.startsWith("Tombs") }.map { it.name to it.points },
        )
        assertEquals(BossDeadmanPoints.PER_KILL.size + 5, bosses.size)
        val rest = bosses.filter { !it.name.startsWith("Tombs") }.map { it.name.lowercase() }
        assertEquals(rest.sorted(), rest)
        // Only icons the import tool brings in, only for bosses that pay.
        DeadmanPointsUi.OSRS_ICON.forEach { (key, n) ->
            assertTrue(n in 0 until tool.BOSS_ICONS, key)
            assertTrue(key in BossDeadmanPoints.PER_KILL, key)
        }
        listOf(DeadmanPointsUi.ICON_BARROWS, DeadmanPointsUi.ICON_COX, DeadmanPointsUi.ICON_TOA, DeadmanPointsUi.ICON_TOA_EXPERT).forEach { assertTrue(it < tool.BOSS_ICONS) }
    }

    @Test
    fun `the bottom buttons change with the page like OSRS`() {
        assertEquals(listOf("About", "Bosses", "Close"), DeadmanPointsUi.buttonLabels(DeadmanPointsUi.PAGE_GENERAL))
        assertEquals(listOf("About", "General", "Close"), DeadmanPointsUi.buttonLabels(DeadmanPointsUi.PAGE_BOSSES))
        assertEquals(listOf("General", "Bosses", "Close"), DeadmanPointsUi.buttonLabels(DeadmanPointsUi.PAGE_ABOUT))
        assertEquals(listOf("General", "Boss Points", "About"), tool.PAGES)
    }

    @Test
    fun `the Deadman Tasks window has the Points info button and its click opens the window`() {
        val w = N108InterfaceImportTool.W
        val added = tool.taskWindowButton(fonts)
        assertEquals(listOf(w.INFO_BG, w.INFO_TEXT, w.INFO_HIT), added.map { it.id })
        assertEquals(w.COUNT, w.INFO_HIT + 1)
        assertEquals("Points info", added.single { it.id == w.INFO_TEXT }.text)
        assertEquals(listOf("Points info"), added.single { it.id == w.INFO_HIT }.ops)
        assertEquals(w.COUNT, N108InterfaceImportTool.taskWindow(fonts).size)
        val root = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab")
        assertTrue(File(root, "DeadmanTasksUi.kt").readText().contains("setInterfaceEvents(INTERFACE, W.INFO_HIT"))
        val plugin = File(root, "quest_tab_container.plugin.kts").readText()
        assertTrue(plugin.contains("component = N.W.INFO_HIT) {\n    if (DeadmanTasksUi.isOpen(player)) DeadmanPointsUi.open(player)"))
        assertTrue(plugin.contains("component = DeadmanPointsUi.T.button(b)) { DeadmanPointsUi.click(player, b) }"))
        assertTrue(plugin.contains("component = DeadmanPointsUi.T.BOSS_BUTTON)"))
    }
}
