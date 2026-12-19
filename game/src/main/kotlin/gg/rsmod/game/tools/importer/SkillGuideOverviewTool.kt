package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * SKILLGIDS-OVERVIEW-1912 (owner 19-12 ~23:00, looking at OSRS next to ours: 'ja' to 'eerst die punten voor alle skills: Overview-tab
 * erbij, effigies weg'). Runs on the guide as SkillGuideOsrsTabTool left it, per skill 1..23 (24 = Summoning: OSRS has no such guide,
 * its skill 24 is Sailing; 25 = Dungeoneering is gone):
 *  1. Every row that names the ancient effigies (the 667 Dungeoneering-era lamps, 'Other' tab in 14 skills) goes; a tab left empty goes.
 *  2. A new first tab 'Overview' with the OSRS Overview text (resources skillguide/osrs_overview.tsv = dbtables 212/213 of OpenRS2
 *     cache 2762, dbrow order) as text rows (level -1, icon 7620 like every 667 text row); every other tab moves one up.
 *  3. Magic and Prayer: their spell/prayer tabs (0-2) get their rows from scripts 2787/2788, picked by script 1566 on the tab
 *     number - those tab switches move one up too, so the spell lists stay on their own tabs.
 */
object SkillGuideOverviewTool {
    const val OVERVIEW = "Overview"
    const val TEXT_ICON = 7620
    const val SPECIAL_TABS = 1566
    const val MAGIC_ROWS = 2787
    const val PRAYER_ROWS = 2788
    const val MAGIC = 4
    const val PRAYER = 7
    const val LAST_SKILL = 23
    val DROP = listOf("ancient effigies")
    private const val ILOAD = 33
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT
    private const val RET = ClientScriptEditor.RETURN

    fun loadOverview(): Map<Int, List<String>> {
        val text = requireNotNull(javaClass.getResourceAsStream("/skillguide/osrs_overview.tsv")) { "missing skillguide/osrs_overview.tsv" }
            .bufferedReader(Charsets.UTF_8).readText()
        return text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t', limit = 2).let { p -> p[0].toInt() to p[1] } }
            .groupBy({ it.first }, { it.second })
    }

    fun drops(strings: List<String>): Boolean = strings.any { s -> DROP.any { s.contains(it, ignoreCase = true) } }

    data class Result(val bytes: ByteArray, val droppedRows: Int, val droppedTabs: List<Int>)

    /** Row script: effigy rows out (empty tabs out, old numbering in [Result.droppedTabs]), then the Overview tab in front. */
    fun patchRowScript(data: ByteArray, texts: List<String>): Result {
        val script = ClientScriptEditor.decode(data)
        val tabT = requireNotNull(SkillGuideOsrsTool.tabTable(script)) { "row script without a tab switch" }
        var dropped = 0
        val emptyTabs = ArrayList<Int>()
        for (tab in script.switchTables()[tabT].map { it.first }.sorted()) {
            val rt = SkillGuideOsrsTool.rowTable(script, tab) ?: continue
            val cases = script.switchTables()[rt]
            val before = cases.sortedBy { it.first }.map { it.second }
            val kept = before.filterNot { drops(SkillGuideOsrsTool.rowStrings(script, it)) }
            if (kept.size == before.size) continue
            dropped += before.size - kept.size
            cases.clear()
            kept.forEachIndexed { i, t -> cases += i to t }
            if (kept.isEmpty()) emptyTabs += tab
        }
        emptyTabs.sortedDescending().forEach { SkillGuideOsrsTool.dropTab(script, tabT, it) }
        val rows = script.addSwitchTable()
        val head = listOf(Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, rows), Ins(PUSH, 0), Ins(PUSH, -1), Ins(STR, string = ""), Ins(STR, string = ""), Ins(RET, 0))
        script.code.addAll(head)
        texts.forEachIndexed { i, s ->
            val block = listOf(Ins(PUSH, -1), Ins(PUSH, TEXT_ICON), Ins(STR, string = s), Ins(STR, string = ""), Ins(RET, 0))
            script.code.addAll(block)
            script.switchTables()[rows] += i to block.first()
        }
        val tabCases = script.switchTables()[tabT]
        tabCases.replaceAll { (k, x) -> (k + 1) to x }
        tabCases += 0 to head.first()
        tabCases.sortBy { it.first }
        return Result(script.encode(), dropped, emptyTabs)
    }

    /** Every key of [tables] (all when null) one up: the tab numbers behind the new Overview tab. */
    fun shiftTabs(data: ByteArray, tables: (ClientScriptEditor) -> List<Int>): ByteArray {
        val script = ClientScriptEditor.decode(data)
        for (t in tables(script)) {
            script.switchTables()[t].replaceAll { (k, x) -> (k + 1) to x }
        }
        return script.encode()
    }

    fun tabNames(read: (Int) -> ByteArray, skill: Int): List<String> {
        val ts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(skill)
        return SkillGuideOsrsTabTool.tabNames(ClientScriptEditor.decode(read(ts)))
    }

    /** Already done = Attack starts with Overview. */
    fun done(read: (Int) -> ByteArray): Boolean = tabNames(read, 1).firstOrNull() == OVERVIEW

    fun plan(read: (Int) -> ByteArray, overview: Map<Int, List<String>> = loadOverview(), log: (String) -> Unit = ::println): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        fun put(id: Int, bytes: ByteArray) {
            if (!bytes.contentEquals(read(id))) out[id] = bytes
        }
        val tabScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
        val rowScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
        val delta = HashMap<Int, Int>()
        for (skill in 1..LAST_SKILL) {
            val texts = requireNotNull(overview[skill]) { "skill $skill: no OSRS overview text" }
            val ts = tabScripts.getValue(skill)
            val names = SkillGuideOsrsTabTool.tabNames(ClientScriptEditor.decode(read(ts)))
            check(OVERVIEW !in names) { "skill $skill already has $OVERVIEW: $names" }
            val rs = rowScripts.getValue(skill)
            val r = patchRowScript(read(rs), texts)
            if (skill == MAGIC || skill == PRAYER) check(r.droppedTabs.all { it >= 3 }) { "skill $skill: a spell/prayer tab would go ${r.droppedTabs}" }
            put(rs, r.bytes)
            val newNames = names.toMutableList()
            r.droppedTabs.sortedDescending().forEach { newNames.removeAt(it) }
            newNames.add(0, OVERVIEW)
            put(ts, SkillGuideOsrsTabTool.patchTabScript(read(ts), newNames))
            delta[skill] = newNames.size - names.size
            log("skill $skill: overview=${texts.size} effigies weg=${r.droppedRows} tabs weg=${r.droppedTabs.map { names[it] }} tabs=$newNames")
        }
        put(SkillGuideOsrsTool.SKILL_SCRIPT, SkillGuideOsrsTabTool.patchSkillScript(read(SkillGuideOsrsTool.SKILL_SCRIPT), delta))
        // 1566 = (skill, tab) -> rows from 2787/2788: both its tab switches (Prayer, Magic) and the tab switch of 2787/2788 one up.
        put(SPECIAL_TABS, shiftTabs(read(SPECIAL_TABS)) { s -> s.switchTables().indices.toList() })
        put(MAGIC_ROWS, shiftTabs(read(MAGIC_ROWS)) { s -> listOf(requireNotNull(SkillGuideOsrsTool.tabTable(s)) { "2787 tab switch" }) })
        put(PRAYER_ROWS, shiftTabs(read(PRAYER_ROWS)) { s -> listOf(requireNotNull(SkillGuideOsrsTool.tabTable(s)) { "2788 tab switch" }) })
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = args.firstOrNull { it.startsWith("--targets=") }?.substringAfter('=')?.split(';') ?: LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val originals = HashMap<Int, ByteArray>()
        val read = { id: Int -> originals.getOrPut(id) { requireNotNull(library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)) { "missing clientscript $id" } } }
        if (done(read)) {
            library.close()
            println("ALREADY_DONE Attack starts with $OVERVIEW")
            return
        }
        val patched =
            try {
                plan(read)
            } finally {
                library.close()
            }
        val mutations = patched.map { (id, bytes) ->
            CacheMutation(
                SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0, bytes,
                "clientscript $id: skill guide Overview tab + effigies out (SKILLGIDS-OVERVIEW-1912)",
                expectedCurrentSha1 = CacheItemProbeTool.sha1(originals.getValue(id)),
            )
        }
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} scripts=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write ${mutations.size} clientscripts")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
