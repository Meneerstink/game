package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import org.junit.Assume.assumeTrue
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** STATS-OSRS-IMPORT-1812 round 2: Prayer guide tabs Ancient Curses + Ruinous Powers (after SkillGuideOsrsTool). */
class SkillGuidePrayerTabsToolTests {
    /** The cleanup (live 19-12 19:45) and the OSRS tab per skill moved rows these older checks look at. */
    private val cleaned: Boolean by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            SkillGuideCleanupTool.done { id -> library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! }
        } finally {
            library.close()
        }
    }

    private val scripts: Map<Int, ByteArray> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            assumeTrue("SKILLGIDS-ECHT-OSRS-1912: the guide is the exact OSRS one now", !SkillGuideExactOsrsTool.done(read))
            assumeTrue("SKILLGIDS-OVERVIEW-1912: test predates the Overview tab", !SkillGuideOverviewTool.done(read))
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            (tabSw.values + rowSw.values + listOf(SkillGuideOsrsTool.SKILL_SCRIPT, 1566, 1567, 2788)).forEach { read(it) }
            val osrsDone = SkillGuideOsrsTool.DUNGEONEERING !in SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(tabSw.getValue(1)))).values
            if (!osrsDone) cache.putAll(SkillGuideOsrsTool.plan(read, SkillGuideOsrsTool.loadRows()) {})
            if (!SkillGuidePrayerTabsTool.done(read(SkillGuidePrayerTabsTool.TAB_NAMES))) cache.putAll(SkillGuidePrayerTabsTool.plan(read))
            cache
        } finally {
            library.close()
        }
    }

    private fun script(id: Int) = ClientScriptEditor.decode(scripts.getValue(id))

    /** Runs the decoded 2788 for (tab, row) the simple way: follow switches and jumps to the row block, return its strings + struct. */
    private fun prayerRow(tab: Int, row: Int): Pair<Int?, List<String>>? {
        val s = script(SkillGuidePrayerTabsTool.PRAYER_ROWS)
        var i = 0
        val args = intArrayOf(tab, row)
        var loaded = 0
        repeat(40) {
            val ins = s.code[i]
            when (ins.opcode) {
                33 -> { loaded = args[ins.int]; i++ }
                ClientScriptEditor.SWITCH -> {
                    val t = s.switchTables()[ins.int].firstOrNull { it.first == loaded }?.second
                    i = if (t != null) s.indexOf(t) else i + 1
                }
                ClientScriptEditor.BRANCH -> i = s.indexOf(ins.target!!)
                else -> {
                    val level = SkillGuideOsrsTool.rowLevel(s, ins)
                    if (level == 0 && s.code[i + 1].int == -1) return null
                    return SkillGuidePrayerTabsTool.rowStruct(s, ins) to SkillGuideOsrsTool.rowStrings(s, ins)
                }
            }
        }
        error("no row for $tab/$row")
    }

    private fun tabRows(tab: Int) = generateSequence(0) { it + 1 }.map { prayerRow(tab, it) }.takeWhile { it != null }.map { it!! }.toList()

    @Test
    fun `Prayer has five tabs in order`() {
        val names = SkillGuideOsrsTool.tabNames(script(SkillGuidePrayerTabsTool.TAB_NAMES))
        assertEquals(mapOf(0 to "Prayers", 1 to "Ancient Curses", 2 to "Ruinous Powers", 3 to "Equipment", 4 to "Milestones"), names)
        val s12 = script(SkillGuideOsrsTool.SKILL_SCRIPT)
        assertEquals(5, s12.code[s12.indexOf(s12.switchTarget(0, 7)!!) + 1].int)
        val rows = script(SkillGuidePrayerTabsTool.ROWS)
        assertEquals(listOf(3, 4), rows.switchTables()[SkillGuideOsrsTool.tabTable(rows)!!].map { it.first }.sorted())
        val sprite = script(SkillGuidePrayerTabsTool.SPRITE_MODE)
        assertTrue(sprite.switchTables().any { t -> t.map { it.first } == listOf(0, 1, 2) && t.all { it.second.int == 1 } })
    }

    @Test
    fun `curses and Ruinous have their own tab and the normal list has no curse`() {
        assumeTrue("guide already cleaned (SkillGuideCleanupTool)", !cleaned)
        val normal = tabRows(0)
        assertFalse(normal.any { it.first in SkillGuidePrayerTabsTool.CURSE_STRUCTS }, "curse in the normal list")
        assertTrue(normal.any { it.second.first() == "Members: Deadeye" } && normal.any { it.second.first() == "Members: Mystic Vigour" })
        assertFalse(normal.any { r -> r.second.any { "Dungeoneering" in it || "Daemonheim" in it } }, "Dungeoneering left in prayers")
        assertTrue(normal.single { it.second.first() == "Members: Rigour" }.second.contains(" (with 70 Defence)"))
        assertEquals("Members: Rapid Renewal", normal.single { it.second.first().endsWith("Rapid Renewal") }.second.first())
        val curses = tabRows(1)
        assertEquals(SkillGuidePrayerTabsTool.CURSE_STRUCTS.toList(), curses.map { it.first })
        val ruinous = tabRows(2)
        assertEquals(24, ruinous.size)
        assertEquals((0 until 24).map { RuinousPowersCacheTool.STRUCT_BASE + it }, ruinous.map { it.first })
        assertEquals("Members: Intensify", ruinous.last().second.first())
        assertEquals(null, prayerRow(1, 20))
    }
}
