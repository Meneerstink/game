package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLGIDS-INDELING-SYSTEEM-1912: only Attack has an OSRS tab (owner 19-12 ~22:00), the rest keeps its OSRS rows in its own tabs. */
class SkillGuideOsrsTabToolTests {
    private val state: Pair<Map<Int, ByteArray>, Map<Int, ByteArray>> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            assumeTrue("SKILLGIDS-ECHT-OSRS-1912: the guide is the exact OSRS one now", !SkillGuideExactOsrsTool.done(read))
            assumeTrue("SKILLGIDS-OVERVIEW-1912: test predates the Overview tab", !SkillGuideOverviewTool.done(read))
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
    fun `only Attack has an OSRS tab in front of Milestones, the other skills keep their OSRS rows in their own tabs`() {
        val labels = SkillGuideOsrsTabTool.osrsLabels()
        for (skill in 1..24) {
            val names = tabNames(skill)
            assertEquals(tabCount(skill), names.size, "skill $skill tab count vs $names")
            assertEquals(names.size, names.toSet().size, "skill $skill duplicate tab names $names")
            val osrs = names.indexOf(SkillGuideOsrsTabTool.OSRS_TAB)
            if (skill !in SkillGuideOsrsTabTool.OSRS_TAB_SKILLS) {
                assertTrue(osrs < 0, "skill $skill has an OSRS tab: $names")
                continue
            }
            assertTrue(osrs >= 0, "skill $skill has no OSRS tab: $names")
            assertEquals(names.indexOf(SkillGuideOsrsTabTool.MILESTONES) - 1, osrs, "skill $skill: $names")
            val outside = rows(skill).filterKeys { it != osrs && names[it] != SkillGuideOsrsTabTool.MILESTONES }
                .values.flatten().map { it.second }.filter { it in labels.getValue(skill) }
            assertTrue(outside.isEmpty(), "skill $skill OSRS rows outside the OSRS tab: ${outside.take(10)}")
            assertTrue(rows(skill).getValue(osrs).isNotEmpty(), "skill $skill empty OSRS tab")
        }
        assertEquals(listOf("Special", "Salamanders", "OSRS", "Milestones"), tabNames(1).takeLast(4))
        assertEquals(tabNames(6, after = false), tabNames(6))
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
            val names = tabNames(skill, after = false)
            val goneTabs = rows(skill, after = false).filterKeys { names[it] in SkillGuideOsrsTabTool.DROP_TABS[skill].orEmpty() }
                .values.flatten().map { it.second }.toSet()
            val before = allStrings(skill, after = false).filterNot { it.first() in goneTabs }
            val after = allStrings(skill).map { it.first() }.toSet()
            for (row in before) {
                if (row.first() in after || SkillGuideOsrsTabTool.RENAME[row.first()] in after) continue
                // Max capes that do not belong to this skill leave its Milestones (owner 19-12 ~21:45).
                // OSRS rows for things not in our game (cape placeholder icon) go (owner 19-12 klikvraag 'Weg').
                if (row.first() in SkillGuideOsrsTabTool.osrsLabels()[skill].orEmpty()) continue
                val cape = SkillGuideOsrsTabTool.maxCapeName(row.first())
                if (cape != null && cape !in SkillGuideOsrsTabTool.maxCapeOrder(skill)) continue
                assertTrue(SkillGuideOsrsTabTool.drops(skill, row), "skill $skill lost '${row.first()}'")
                dropped++
            }
            for (row in allStrings(skill)) assertTrue(!SkillGuideOsrsTabTool.drops(skill, row), "skill $skill still has '${row.first()}'")
        }
        // Steadfast 2 (Attack, Defence), Attack groups 3, beacons 1, In Pyre Need 5 (Slayer, Summoning x4).
        assertTrue(dropped >= 11, "dropped $dropped")
        assertTrue("Areas" !in tabNames(3), "${tabNames(3)}")
        assertTrue(allStrings(3).none { "Armadyl's Eyrie" in it.first() }, "Ranged Areas row still there")
        val firemaking = tabNames(17)
        assertTrue("Beacons" !in firemaking, "$firemaking")
    }

    @Test
    fun `max capes per skill are the Max cape and only the ones of that skill`() {
        for (skill in 1..24) {
            val names = tabNames(skill)
            val ms = rows(skill).getValue(names.indexOf(SkillGuideOsrsTabTool.MILESTONES))
            val capes = ms.mapNotNull { SkillGuideOsrsTabTool.maxCapeName(it.second) }
            assertEquals(SkillGuideOsrsTabTool.maxCapeOrder(skill), capes, "skill $skill")
            assertEquals(ms.map { it.first }, ms.map { it.first }.sorted(), "skill $skill Milestones not on level")
        }
        assertEquals(listOf("Max cape", "Dizana's max cape", "Masori assembler max cape", "Assembler max cape", "Accumulator max cape"),
            SkillGuideOsrsTabTool.maxCapeOrder(3))
        assertEquals(listOf("Max cape"), SkillGuideOsrsTabTool.maxCapeOrder(16))
    }

    @Test
    fun `Attack OSRS tab is sorted on level`() {
        for (skill in SkillGuideOsrsTabTool.OSRS_TAB_SKILLS) {
            val names = tabNames(skill)
            val osrs = names.indexOf("OSRS")
            val levels = rows(skill).getValue(osrs).map { it.first }
            assertEquals(levels.sorted(), levels, "skill $skill OSRS tab not on level")
        }
    }

    @Test
    fun `Fletching says ballista, not ballistae`() {
        val all = (1..24).flatMap { allStrings(it) }.flatten()
        assertTrue(all.none { "ballistae" in it || "Frostmoon" in it || "Ragefire" in it || "Glaiven" in it || "Daemonheim" in it }, "old names still there")
        val fletching = allStrings(19).map { it.first() }
        assertTrue("Light ballista" in fletching && "Heavy ballista" in fletching, "$fletching")
    }

    @Test
    fun `Slayer has Krystilia and Hitpoints explains venom and burn`() {
        val slayer = allStrings(20)
        val masters = slayer.map { it.first() }
        assertTrue("Edgeville (Krystilia)" in masters, "$masters")
        assertEquals(masters.indexOf("Zanaris") + 1, masters.indexOf("Edgeville (Krystilia)"))
        val hp = allStrings(6).flatten()
        assertTrue("Dark green hitsplats" in hp && "Orange hitsplats" in hp, "venom/burn missing")
        assertEquals(1, hp.count { it == "Dark green hitsplats" })
    }

    private fun icons(skill: Int): List<Pair<Int, String>> {
        val s = script(rowScripts().getValue(skill))
        val tabT = SkillGuideOsrsTool.tabTable(s) ?: return emptyList()
        return s.switchTables()[tabT].flatMap { (tab, _) ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab) ?: return@flatMap emptyList()
            s.switchTables()[rt].map { (_, t) -> s.code[s.indexOf(t) + 1].int to SkillGuideOsrsTool.rowStrings(s, t).first() }
        }
    }

    @Test
    fun `no OSRS row with the cape placeholder icon, every tab on level, Eclipse in three, Ranged Other has the assemblers and quivers`() {
        val labels = SkillGuideOsrsTabTool.osrsLabels()
        for (skill in 1..24) {
            val left = icons(skill).filter { (icon, first) -> SkillGuideOsrsTabTool.placeholder(skill, first, icon, labels[skill].orEmpty()) }
            assertTrue(left.isEmpty(), "skill $skill placeholder rows left: ${left.take(5)}")
            for ((tab, r) in rows(skill)) {
                val levels = r.map { it.first }
                assertEquals(levels.sorted(), levels, "skill $skill tab ${tabNames(skill)[tab]} not on level")
                assertTrue(r.isNotEmpty() || tabNames(skill)[tab] == "OSRS", "skill $skill empty tab ${tabNames(skill)[tab]}")
            }
        }
        for (skill in listOf(3, 5)) {
            val all = allStrings(skill).map { it.first() }
            assertTrue("Eclipse set" !in all, "skill $skill")
            assertEquals(3, all.count { it.startsWith("Eclipse moon ") }, "skill $skill $all")
        }
        val names = tabNames(3)
        val other = rows(3).getValue(names.indexOf("Other")).map { it.second }
        for (n in listOf("Ava's Assembler", "Masori assembler<br>(with 35 Defence)", "Dizana's Quiver<br>Storage: Bolts or Arrows", "Blessed Dizana's quiver"))
            assertTrue(n in other, "Ranged Other misses $n: $other")
        assertEquals(22590, icons(11).first { it.second == "Amethyst javelin tips" }.first)
    }
}
