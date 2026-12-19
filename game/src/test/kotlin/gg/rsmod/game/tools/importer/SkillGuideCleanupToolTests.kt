package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import org.junit.Assume.assumeTrue
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLGIDS-RONDE2-1912: the cleanup on top of SkillGuideOsrsTool + SkillGuidePrayerTabsTool (owner 19-12 'complete check'). */
class SkillGuideCleanupToolTests {
    private val log = ArrayList<String>()

    /** Scripts before (as the three earlier tools leave them) and after the cleanup. */
    private val state: Pair<Map<Int, ByteArray>, Map<Int, ByteArray>> by lazy {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val cache = HashMap<Int, ByteArray>()
            val read = { id: Int -> cache.getOrPut(id) { library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)!! } }
            assumeTrue("SKILLGIDS-ECHT-OSRS-1912: the guide is the exact OSRS one now", !SkillGuideExactOsrsTool.done(read))
            val tabSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
            val rowSw = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
            val extra = listOf(SkillGuideOsrsTool.SKILL_SCRIPT, 1566, 1567, 23, 973, 976, 2787, 2788)
            (tabSw.values + rowSw.values + extra).forEach { read(it) }
            val osrsDone = SkillGuideOsrsTool.DUNGEONEERING !in SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(tabSw.getValue(1)))).values
            if (!osrsDone) cache.putAll(SkillGuideOsrsTool.plan(read, SkillGuideOsrsTool.loadRows()) {})
            if (!SkillGuidePrayerTabsTool.done(read(SkillGuidePrayerTabsTool.TAB_NAMES))) cache.putAll(SkillGuidePrayerTabsTool.plan(read))
            cache.replaceAll { _, b -> HitpointsNameTool.rename(b) }
            // Live since 19-12 19:45 (release 20261219-194250): on a cleaned cache there is nothing left to test.
            assumeTrue("cache already cleaned", !SkillGuideCleanupTool.done(read))
            val before = HashMap(cache)
            cache.putAll(SkillGuideCleanupTool.plan(read, SkillGuideCleanupTool.loadRules(), SkillGuideCleanupTool.attackOsrsLabels()) { log += it; println(it) })
            before to cache
        } finally {
            library.close()
        }
    }

    private fun script(id: Int, after: Boolean = true) = ClientScriptEditor.decode((if (after) state.second else state.first).getValue(id))

    private fun skills(after: Boolean = true): Map<Int, String> =
        script(SkillGuideOsrsTool.SKILL_SCRIPT, after).let { s -> s.switchTables()[0].associate { (k, t) -> k to (t.string ?: "?") } }

    private fun rowScripts() = SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
    private fun tabScripts() = SkillGuideOsrsTool.gosubs(state.second.getValue(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))

    /** tab -> rows (in case order) of a row script; each row = (level or null, strings). */
    private fun rows(id: Int, after: Boolean = true): Map<Int, List<Pair<Int?, List<String>>>> {
        val s = script(id, after)
        val tabT = SkillGuideOsrsTool.tabTable(s) ?: return emptyMap()
        return s.switchTables()[tabT].map { it.first }.sorted().associateWith { tab ->
            val rt = SkillGuideOsrsTool.rowTable(s, tab) ?: return@associateWith emptyList()
            s.switchTables()[rt].sortedBy { it.first }.map { (_, t) ->
                t.takeIf { it.opcode == ClientScriptEditor.PUSH_CONSTANT_INT }?.int to SkillGuideOsrsTool.rowStrings(s, t)
            }
        }
    }

    @Test
    fun `every listed row is gone and every rule matched a row`() {
        val rules = SkillGuideCleanupTool.loadRules()
        val names = skills(after = false)
        val unmatched = ArrayList<String>()
        for ((skill, id) in rowScripts()) {
            val drop = rules[names[skill]].orEmpty()
            val before = rows(id, after = false).values.flatten().mapNotNull { it.second.firstOrNull() }.flatMap { listOf(it, SkillGuideCleanupTool.members(it)) }.toSet()
            drop.filter { it !in before }.forEach { unmatched += "${names[skill]}: $it" }
            val left = rows(id).values.flatten().mapNotNull { it.second.firstOrNull() }.filter { it in drop || SkillGuideCleanupTool.members(it) in drop.map(SkillGuideCleanupTool::members) }
            assertTrue(left.isEmpty(), "${names[skill]} still has $left")
            val banned = rows(id).values.flatten().flatMap { it.second }.filter { "Stealing Creation" in it || "Sacred clay" in it || "Akrisae" in it }
            assertTrue(banned.isEmpty(), "${names[skill]} still has $banned")
        }
        println("rules without a row: ${unmatched.size}")
        unmatched.forEach { println("  $it") }
        assertTrue(unmatched.isEmpty(), "rules without a row: $unmatched")
    }

    @Test
    fun `no Members text is left in the guide`() {
        val ids = rowScripts().values + tabScripts().values + listOf(SkillGuideOsrsTool.SKILL_SCRIPT, 23, 973, 976, 2787, 2788)
        val left = ids.flatMap { id -> script(id).code.mapNotNull { it.string }.filter { Regex("\\bMembers?\\b").containsMatchIn(it) }.map { "$id: $it" } }
        assertTrue(left.isEmpty(), "Members left: ${left.take(20)}")
    }

    @Test
    fun `Attack has Special then OSRS and tab counts match script 12`() {
        val attack = SkillGuideOsrsTool.tabNames(script(tabScripts().getValue(SkillGuideCleanupTool.ATTACK)))
        val special = attack.entries.single { it.value == SkillGuideCleanupTool.SPECIAL }.key
        println("Attack tabs: $attack")
        assertEquals(SkillGuideCleanupTool.OSRS_TAB, attack[special + 1])
        val osrs = rows(rowScripts().getValue(SkillGuideCleanupTool.ATTACK)).getValue(special + 1)
        val own = rows(rowScripts().getValue(SkillGuideCleanupTool.ATTACK)).getValue(special)
        assertTrue(osrs.size > 20 && own.size > 20, "OSRS ${osrs.size} own ${own.size}")
        val labels = SkillGuideCleanupTool.attackOsrsLabels()
        assertTrue(own.none { it.second.firstOrNull() in labels })
        val s12 = script(SkillGuideOsrsTool.SKILL_SCRIPT)
        for ((skill, ts) in tabScripts()) {
            val count = s12.code[s12.indexOf(s12.switchTarget(0, skill)!!) + 1].int
            val tabNames = SkillGuideOsrsTool.tabNames(script(ts))
            val rowTabs = rows(rowScripts().getValue(skill)).keys
            if (tabNames.isNotEmpty()) {
                assertEquals((0 until count).toList(), tabNames.keys.sorted(), "skill $skill tab names")
                // Prayer tabs 0-2 (and Magic's spell tabs) are drawn from 2787/2788, not from the row script.
                assertTrue(tabNames.keys.containsAll(rowTabs), "skill $skill row tabs $rowTabs vs names ${tabNames.keys}")
                if (skill != SkillGuidePrayerTabsTool.PRAYER_SKILL && skill != 4) assertEquals(tabNames.keys.sorted(), rowTabs.sorted(), "skill $skill row tabs vs names")
            } else {
                assertEquals((0 until count).toList(), rowTabs.sorted(), "skill $skill (if-chain names) row tabs")
            }
        }
    }

    @Test
    fun `every tab is sorted by level and has rows`() {
        val names = skills()
        for ((skill, id) in rowScripts()) {
            for ((tab, list) in rows(id)) {
                val levels = list.map { it.first }
                if (levels.all { it != null }) assertEquals(levels.sortedBy { it }, levels, "${names[skill]} tab $tab not sorted")
                val s = script(id)
                if (SkillGuideOsrsTool.rowTable(s, tab) != null) assertTrue(list.isNotEmpty(), "${names[skill]} tab $tab empty")
            }
        }
        val void = rowScripts().values.flatMap { id -> script(id).let { s -> s.code.withIndex().filter { it.value.string?.contains("Void knight equipment requires") == true }.map { s.code[it.index - 1] } } }
        assertTrue(void.none { it.int == SkillGuideCleanupTool.VOID_EMPTY_ICON }, "void row still has the empty icon")
        // Row icons (second push of each row) are never an empty item any more; Dungeoneering (25) is not shown.
        val empty = rowScripts().filterKeys { it != 25 }.flatMap { (skill, id) ->
            val s = script(id)
            val tabT = SkillGuideOsrsTool.tabTable(s) ?: return@flatMap emptyList()
            s.switchTables()[tabT].mapNotNull { SkillGuideOsrsTool.rowTable(s, it.first) }.flatMap { rt ->
                s.switchTables()[rt].map { s.code[s.indexOf(it.second) + 1] }
                    .filter { it.opcode == ClientScriptEditor.PUSH_CONSTANT_INT && it.int in SkillGuideCleanupTool.EMPTY_ICONS }.map { "$skill:${it.int}" }
            }
        }
        assertTrue(empty.isEmpty(), "empty icons left: $empty")
        println(log.last())
    }
}
