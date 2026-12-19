package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLGIDS-INDELING-SYSTEEM-1912: one OSRS tab per skill on top of the cleaned guide (owner 19-12 evening). */
class SkillGuideOsrsTabToolTests {
    private val state: Pair<Map<Int, ByteArray>, Map<Int, ByteArray>> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            (tabSw.values + rowSw.values + SkillGuideOsrsTool.SKILL_SCRIPT).forEach { read(it) }
            check(SkillGuideCleanupTool.done(read)) { "the cleanup must be in the cache first" }
            val before = HashMap(cache)
            if (!SkillGuideOsrsTabTool.done(read)) cache.putAll(SkillGuideOsrsTabTool.plan(read) { println(it) })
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

    /** tab -> first strings of its rows, in order. */
    private fun rows(skill: Int, after: Boolean = true): Map<Int, List<Pair<Int, String>>> {
        val s = script(rowScripts().getValue(skill), after)
        val tabT = SkillGuideOsrsTool.tabTable(s) ?: return emptyMap()
        return s.switchTables()[tabT].map { it.first }.sorted().associateWith { tab ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab) ?: return@associateWith emptyList()
            s.switchTables()[rt].sortedBy { it.first }.map { (_, t) -> t.int to SkillGuideOsrsTool.rowStrings(s, t).first() }
        }
    }

    @Test
    fun `every skill with OSRS rows has one OSRS tab in front of Milestones and the counts agree`() {
        val labels = SkillGuideOsrsTabTool.osrsLabels()
        for (skill in 1..24) {
            val names = tabNames(skill)
            assertEquals(tabCount(skill), names.size, "skill $skill tab count vs $names")
            assertEquals(names.size, names.toSet().size, "skill $skill duplicate tab names $names")
            if (labels[skill].isNullOrEmpty()) continue
            val osrs = names.indexOf(SkillGuideOsrsTabTool.OSRS_TAB)
            assertTrue(osrs >= 0, "skill $skill has no OSRS tab: $names")
            if (skill != 1) assertEquals(names.indexOf(SkillGuideOsrsTabTool.MILESTONES) - 1, osrs, "skill $skill: $names")
            val outside = rows(skill).filterKeys { it != osrs && names[it] != SkillGuideOsrsTabTool.MILESTONES }
                .values.flatten().map { it.second }.filter { it in labels.getValue(skill) }
            assertTrue(outside.isEmpty(), "skill $skill OSRS rows outside the OSRS tab: ${outside.take(10)}")
            assertTrue(rows(skill).getValue(osrs).isNotEmpty(), "skill $skill empty OSRS tab")
        }
        assertEquals(listOf("Hitpoints", "Armour", "OSRS", "Milestones"), tabNames(6))
    }

    /** tab -> all strings of each row. */
    private fun allStrings(skill: Int, after: Boolean = true): List<List<String>> {
        val s = script(rowScripts().getValue(skill), after)
        val tabT = SkillGuideOsrsTool.tabTable(s) ?: return emptyList()
        return s.switchTables()[tabT].flatMap { (tab, _) ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab) ?: return@flatMap emptyList()
            s.switchTables()[rt].map { (_, t) -> SkillGuideOsrsTool.rowStrings(s, t) }
        }
    }

    @Test
    fun `no row is lost, steadfast, beacons, in pyre need and the attack duplicates are gone`() {
        var dropped = 0
        for (skill in 1..24) {
            val before = allStrings(skill, after = false)
            val after = allStrings(skill).map { it.first() }.toSet()
            for (row in before) {
                if (row.first() in after) continue
                assertTrue(SkillGuideOsrsTabTool.drops(skill, row), "skill $skill lost '${row.first()}'")
                dropped++
            }
            for (row in allStrings(skill)) assertTrue(!SkillGuideOsrsTabTool.drops(skill, row), "skill $skill still has '${row.first()}'")
        }
        // Steadfast 2 (Attack, Defence), Attack groups 3, beacons 1, In Pyre Need 5 (Slayer, Summoning x4).
        assertEquals(11, dropped)
        val firemaking = tabNames(17)
        assertTrue("Beacons" !in firemaking, "$firemaking")
    }

    @Test
    fun `max capes per skill start with the Max cape then the related ones and all 16 are there`() {
        for (skill in 1..24) {
            val names = tabNames(skill)
            val ms = rows(skill).getValue(names.indexOf(SkillGuideOsrsTabTool.MILESTONES))
            val capes = ms.mapNotNull { SkillGuideOsrsTabTool.maxCapeName(it.second) }
            assertEquals(SkillGuideOsrsTabTool.maxCapeOrder(skill), capes, "skill $skill")
            assertEquals(ms.map { it.first }, ms.map { it.first }.sorted(), "skill $skill Milestones not on level")
        }
        val ranged = SkillGuideOsrsTabTool.maxCapeOrder(3)
        assertEquals(listOf("Max cape", "Dizana's max cape"), ranged.take(2))
    }

    @Test
    fun `OSRS tab is sorted by level or by kind`() {
        val s = rows(2)
        val names = tabNames(2)
        val levels = s.getValue(names.indexOf("OSRS")).map { it.first }
        assertEquals(levels.sorted(), levels, "Strength OSRS tab not on level")
    }
}
