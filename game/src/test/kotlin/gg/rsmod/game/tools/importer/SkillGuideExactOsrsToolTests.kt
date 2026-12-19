package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLGIDS-ECHT-OSRS-1912: skill guides 1..23 are the OSRS guide (tabs, rows, Requires line), spell/prayer tabs kept on 1..3. */
class SkillGuideExactOsrsToolTests {
    private val guide = SkillGuideExactOsrsTool.load()

    private val state: Pair<Map<Int, ByteArray>, Map<Int, ByteArray>> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            (tabSw.values + rowSw.values + SkillGuideOsrsTool.SKILL_SCRIPT).forEach { read(it) }
            val before = HashMap(cache)
            if (!SkillGuideExactOsrsTool.done(read)) cache.putAll(SkillGuideExactOsrsTool.plan(read) { println(it) })
            before to cache
        } finally {
            library.close()
        }
    }

    private fun script(id: Int) = ClientScriptEditor.decode(state.second.getValue(id))
    private fun tabNames(skill: Int) =
        SkillGuideOsrsTabTool.tabNames(script(SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(skill)))

    private fun tabCount(skill: Int): Int {
        val s = script(SkillGuideOsrsTool.SKILL_SCRIPT)
        return s.code[s.indexOf(s.switchTarget(0, skill)!!) + 1].int
    }

    /** tab -> rows (level, icon, text, level-up text) as the client reads them. */
    private fun rows(skill: Int): Map<Int, List<SkillGuideExactOsrsTool.Row>> {
        val s = script(SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(skill))
        val tabT = SkillGuideOsrsTool.tabTable(s)!!
        return s.switchTables()[tabT].associate { (tab, _) ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab)!!
            tab to s.switchTables()[rt].sortedBy { it.first }.map { (_, t) ->
                val i = s.indexOf(t)
                SkillGuideExactOsrsTool.Row(s.code[i].int, s.code[i + 1].int, s.code[i + 2].string!!, s.code[i + 3].string!!)
            }
        }
    }

    @Test
    fun `the data has every skill, at most 16 tabs, OSRS order with Introduction first`() {
        assertEquals((1..SkillGuideExactOsrsTool.LAST_SKILL).toList(), guide.keys.sorted())
        for ((skill, tabs) in guide) {
            assertTrue(tabs.size <= 16, "skill $skill: ${tabs.size} tabs")
            assertEquals(SkillGuideExactOsrsTool.INTRO, tabs.first().name, "skill $skill")
            assertTrue(tabs.none { it.name == "Milestones" || it.name == "OSRS" || it.name == "Overview" }, "skill $skill: ${tabs.map { it.name }}")
            assertTrue(tabs.all { it.keep || it.rows.isNotEmpty() }, "skill $skill: empty tab")
            assertTrue(tabs.flatMap { it.rows }.all { it.icon >= 0 }, "skill $skill: a row without icon ends the list")
        }
        assertEquals(listOf("Introduction", "Weapons", "Armour"), guide.getValue(1).map { it.name })
        assertEquals(listOf("Introduction", "Armour", "Penance", "Prayers", "Shields", "Other"), guide.getValue(5).map { it.name })
        assertEquals(listOf(1, 2, 3), guide.getValue(4).withIndex().filter { it.value.keep }.map { it.index })
        assertEquals(listOf(1, 2, 3), guide.getValue(7).withIndex().filter { it.value.keep }.map { it.index })
    }

    @Test
    fun `the cache guide is exactly the data - tabs, counts and rows`() {
        for (skill in 1..SkillGuideExactOsrsTool.LAST_SKILL) {
            val tabs = guide.getValue(skill)
            assertEquals(tabs.map { it.name }, tabNames(skill), "skill $skill tab names")
            assertEquals(tabs.size, tabCount(skill), "skill $skill tab count (script 12)")
            val r = rows(skill)
            tabs.forEachIndexed { i, tab ->
                if (tab.keep) assertTrue(i !in r, "skill $skill tab $i: spells come from 1566, not the row script")
                else assertEquals(tab.rows, r[i], "skill $skill tab $i '${tab.name}'")
            }
        }
    }

    @Test
    fun `rows are sorted on level and carry the OSRS Requires line`() {
        val weapons = guide.getValue(1)[1].rows
        assertEquals(weapons.map { it.level }.sorted(), weapons.map { it.level })
        assertTrue(weapons.any { it.text == "Adamant weapons" }, "Attack: one row per metal like OSRS")
        val voidRow = guide.getValue(3).flatMap { it.rows }.first { it.text.startsWith("Void Knight equipment") }
        assertTrue("<br>Requires: <col=000080>Level 22 Prayer" in voidRow.text, voidRow.text)
        assertTrue(guide.values.flatten().flatMap { it.rows }.none { "<br>(" in it.text }, "667 '(with ..)' lines are Requires lines now")
    }

    @Test
    fun `the More Info bar is hidden and nothing else in the component changes`() {
        val library = CacheLibrary(RspsPaths.data("cache"))
        val bar = try { library.data(SkillGuideExactOsrsTool.INTERFACE_INDEX, SkillGuideExactOsrsTool.GUIDE, SkillGuideExactOsrsTool.MORE_INFO)!! } finally { library.close() }
        val hidden = SkillGuideExactOsrsTool.hideComponent(bar)
        val at = InterfaceGeometryTool.geometryOffset(bar) + 14
        assertEquals(1, hidden[at].toInt() and 1)
        assertEquals(bar.size, hidden.size)
        assertEquals(bar.indices.filter { bar[it] != hidden[it] }.all { it == at }, true)
    }
}
