package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import org.junit.Assume.assumeTrue
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** STATS-DUNG-ITEMS-1812 + STATS-OSRS-IMPORT-1812: skill guide without Dungeoneering, Hitpoints, OSRS rows added by level. */
class SkillGuideOsrsToolTests {
    /** The guide scripts as they are after the tool (patched in memory when the cache does not have it yet). */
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
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            (tabSw.values + rowSw.values + SkillGuideOsrsTool.SKILL_SCRIPT).forEach { read(it) }
            val done = SkillGuideOsrsTool.DUNGEONEERING !in SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(tabSw.getValue(1)))).values
            if (!done) cache.putAll(SkillGuideOsrsTool.plan(read, SkillGuideOsrsTool.loadRows()) {})
            cache
        } finally {
            library.close()
        }
    }

    private fun gosubs(id: Int) = SkillGuideOsrsTool.gosubs(scripts.getValue(id))

    private fun rows(skill: Int, tabName: String): List<Pair<Int, List<String>>> {
        val tabs = SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(scripts.getValue(gosubs(13).getValue(skill))))
        val tab = tabs.entries.single { it.value == tabName }.key
        val rs = ClientScriptEditor.decode(scripts.getValue(gosubs(14).getValue(skill)))
        val table = SkillGuideOsrsTool.rowTable(rs, tab)!!
        val cases = rs.switchTables()[table].sortedBy { it.first }
        assertEquals(cases.indices.toList(), cases.map { it.first }, "rows of $tabName are numbered 0..n-1")
        return cases.map { (_, t) -> SkillGuideOsrsTool.rowLevel(rs, t) to SkillGuideOsrsTool.rowStrings(rs, t) }
    }

    @Test
    fun `no skill guide has a Dungeoneering tab and the tab counts match`() {
        val s12 = ClientScriptEditor.decode(scripts.getValue(SkillGuideOsrsTool.SKILL_SCRIPT))
        for ((skill, ts) in gosubs(13)) {
            if (skill == SkillGuideOsrsTool.DUNGEONEERING_SKILL) continue
            val names = SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(scripts.getValue(ts)))
            assertFalse(SkillGuideOsrsTool.DUNGEONEERING in names.values, "skill $skill still has a Dungeoneering tab")
            val case = s12.indexOf(s12.switchTarget(0, skill)!!)
            if (names.isNotEmpty()) {
                assertEquals(names.keys.sorted(), (0 until names.size).toList(), "skill $skill tabs numbered 0..n-1")
                assertEquals(names.size, s12.code[case + 1].int, "skill $skill tab count")
            }
        }
    }

    @Test
    fun `no row mentions Dungeoneering and Constitution is Hitpoints`() {
        val s12 = ClientScriptEditor.decode(scripts.getValue(SkillGuideOsrsTool.SKILL_SCRIPT))
        assertEquals("Hitpoints", s12.switchTarget(0, 6)!!.string)
        for ((skill, rsId) in gosubs(14)) {
            if (skill == SkillGuideOsrsTool.DUNGEONEERING_SKILL) continue
            val rs = ClientScriptEditor.decode(scripts.getValue(rsId))
            val tabT = SkillGuideOsrsTool.tabTable(rs) ?: continue
            for ((tab, _) in rs.switchTables()[tabT]) {
                val rt = SkillGuideOsrsTool.rowTable(rs, tab) ?: continue
                for ((_, t) in rs.switchTables()[rt]) {
                    val s = SkillGuideOsrsTool.rowStrings(rs, t)
                    assertFalse(SkillGuideOsrsTool.mentionsDungeoneering(s), "skill $skill tab $tab: $s")
                    assertFalse(s.any { "Constitution" in it || "life points" in it }, "skill $skill tab $tab: $s")
                }
            }
        }
    }

    @Test
    fun `old rows keep their order and OSRS rows are in, by level`() {
        assumeTrue("guide already cleaned (SkillGuideCleanupTool)", !cleaned)
        val special = rows(1, "Special")
        // Bludgeon (OSRS, 70) sits behind the last 667 row of level <= 70 and in front of the first one above.
        val names = special.map { it.second.first() }
        val bludgeon = names.indexOfFirst { it.endsWith("Abyssal bludgeon") }
        assertTrue(bludgeon > 0, "Abyssal bludgeon row added: $names")
        assertTrue(special.take(bludgeon).all { it.first <= 70 } || special[bludgeon - 1].first <= 70)
        // Woodcutting Trees: Redwood (90) from OSRS.
        assertTrue(rows(18, "Trees").any { it.second.first().contains("Redwood") })
        // Old 667 rows still there in their order (Bronze tab of Attack is untouched).
        val bronze = rows(1, "Bronze").map { it.second.first() }
        assertEquals("Bronze dagger", bronze.first())
        assertEquals(13, bronze.size)
    }

    @Test
    fun `every row has an icon`() {
        for ((skill, rsId) in gosubs(14)) {
            val rs = ClientScriptEditor.decode(scripts.getValue(rsId))
            val tabT = SkillGuideOsrsTool.tabTable(rs) ?: continue
            for ((tab, _) in rs.switchTables()[tabT]) {
                val rt = SkillGuideOsrsTool.rowTable(rs, tab) ?: continue
                for ((_, t) in rs.switchTables()[rt]) {
                    val icon = rs.code[rs.indexOf(t) + 1]
                    assertTrue(icon.opcode != 0 || icon.int >= 0, "skill $skill tab $tab: icon -1 would end the list")
                }
            }
        }
    }
}
