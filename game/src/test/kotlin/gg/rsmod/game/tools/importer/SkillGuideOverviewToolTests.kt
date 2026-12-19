package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLGIDS-OVERVIEW-1912: every skill guide 1..23 starts with the OSRS Overview tab, the ancient effigies rows are gone. */
class SkillGuideOverviewToolTests {
    private val state: Pair<Map<Int, ByteArray>, Map<Int, ByteArray>> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            assumeTrue("SKILLGIDS-ECHT-OSRS-1912: the guide is the exact OSRS one now", !SkillGuideExactOsrsTool.done(read))
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            (tabSw.values + rowSw.values + listOf(SkillGuideOsrsTool.SKILL_SCRIPT, SkillGuideOverviewTool.SPECIAL_TABS,
                SkillGuideOverviewTool.MAGIC_ROWS, SkillGuideOverviewTool.PRAYER_ROWS)).forEach { read(it) }
            val before = HashMap(cache)
            assumeTrue("cache already has the Overview tab", !SkillGuideOverviewTool.done(read))
            cache.putAll(SkillGuideOverviewTool.plan(read) { println(it) })
            before to cache
        } finally {
            library.close()
        }
    }

    private fun script(id: Int, after: Boolean = true) = ClientScriptEditor.decode((if (after) state.second else state.first).getValue(id))
    private fun rowScripts() = SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
    private fun tabScripts() = SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
    private fun tabNames(skill: Int, after: Boolean = true) = SkillGuideOsrsTabTool.tabNames(script(tabScripts().getValue(skill), after))

    private fun tabCount(skill: Int): Int {
        val s = script(SkillGuideOsrsTool.SKILL_SCRIPT)
        return s.code[s.indexOf(s.switchTarget(0, skill)!!) + 1].int
    }

    private fun rows(skill: Int, after: Boolean = true): Map<Int, List<Pair<Int, List<String>>>> {
        val s = script(rowScripts().getValue(skill), after)
        val tabT = SkillGuideOsrsTool.tabTable(s) ?: return emptyMap()
        return s.switchTables()[tabT].map { it.first }.sorted().associateWith { tab ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab) ?: return@associateWith emptyList()
            s.switchTables()[rt].sortedBy { it.first }.map { (_, t) -> t.int to SkillGuideOsrsTool.rowStrings(s, t) }
        }
    }

    @Test
    fun `every skill starts with the OSRS Overview text and keeps its other tabs behind it`() {
        val overview = SkillGuideOverviewTool.loadOverview()
        for (skill in 1..SkillGuideOverviewTool.LAST_SKILL) {
            val names = tabNames(skill)
            assertEquals(SkillGuideOverviewTool.OVERVIEW, names.first(), "skill $skill: $names")
            assertEquals(tabCount(skill), names.size, "skill $skill tab count vs $names")
            val r = rows(skill)
            assertEquals(overview.getValue(skill), r.getValue(0).map { it.second.first() }, "skill $skill overview rows")
            assertTrue(r.getValue(0).all { it.first == -1 }, "skill $skill overview rows are text rows")
            assertTrue(r.values.flatten().none { SkillGuideOverviewTool.drops(it.second) }, "skill $skill still has effigies")
            // The other tabs: same names and rows in the same order, minus the effigies (and a tab only they filled).
            val oldRows = rows(skill, after = false)
            val oldNames = tabNames(skill, after = false)
            for ((newTab, name) in names.withIndex().drop(1)) {
                val oldTab = oldNames.indexOf(name)
                assertTrue(oldTab >= 0, "skill $skill new tab $name")
                val expect = oldRows[oldTab].orEmpty().filterNot { SkillGuideOverviewTool.drops(it.second) }
                assertEquals(expect, r[newTab].orEmpty(), "skill $skill tab $name rows")
            }
        }
        assertEquals(listOf("Overview", "Normal Spells", "Ancient Magicks", "Lunar Spells"), tabNames(4).take(4))
        assertEquals(listOf("Overview", "Prayers", "Ancient Curses", "Ruinous Powers"), tabNames(7).take(4))
    }

    @Test
    fun `the 14 effigies rows of each kind are gone`() {
        val before = (1..SkillGuideOverviewTool.LAST_SKILL).sumOf { s -> rows(s, after = false).values.flatten().count { SkillGuideOverviewTool.drops(it.second) } }
        assertTrue(before >= 56, "expected the effigies rows before, found $before")
    }

    @Test
    fun `magic and prayer spell lists move along to tabs 1-3`() {
        val special = script(SkillGuideOverviewTool.SPECIAL_TABS)
        special.switchTables().forEach { assertEquals(listOf(1, 2, 3), it.map { c -> c.first }.sorted()) }
        val magic = script(SkillGuideOverviewTool.MAGIC_ROWS)
        assertEquals(listOf(1, 2, 3), magic.switchTables()[SkillGuideOsrsTool.tabTable(magic)!!].map { it.first }.sorted())
        val prayer = script(SkillGuideOverviewTool.PRAYER_ROWS)
        assertEquals(listOf(2, 3), prayer.switchTables()[SkillGuideOsrsTool.tabTable(prayer)!!].map { it.first }.sorted())
        // Summoning (24) is untouched.
        assertEquals(tabNames(24, after = false), tabNames(24))
    }
}
