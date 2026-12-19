package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * SKILLGIDS-RONDE2-1912 (owner 19-12 after walking the live guide: 'er moet een complete check gedaan worden'). Runs on the guide as
 * SkillGuideOsrsTool + HitpointsNameTool + SkillGuidePrayerTabsTool left it:
 *  1. Rows in resources skillguide/cleanup_rows.tsv (skill + exact first string) leave their tab: his picks 1-10 (duplicate ancient
 *     sceptres, Stealing Creation, Akrisae, corrupt dragon, Trickster/Battle-mage/Vanguard, Agile, Pernix/Virtus, sacred clay, bolas,
 *     Kayle's sling) and the check groups A (667 content this server does not have) + B (items RemovedItems/RemovedPotions took out).
 *     A tab left without rows goes (tab switch, tab-name script, script 12 count).
 *  2. Everyone is a member here: 'Members: X' -> 'X', 'Members can' -> 'You can', ' - Members Only' in the title -> '', ...
 *  3. The Void knight row gets the Void knight top icon (7620 is an empty icon); rows with an empty item icon get the skillcape.
 *  4. Every row tab is sorted by level (stable, so equal levels keep their order).
 *  5. Attack 'Special' (170 rows) splits: the OSRS rows (osrs_rows.tsv skill 1 tab Special) move to a new tab 'OSRS' right behind it.
 */
object SkillGuideCleanupTool {
    private const val ILOAD = 33
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT
    private const val RET = ClientScriptEditor.RETURN
    const val ATTACK = 1
    const val SPECIAL = "Special"
    const val OSRS_TAB = "OSRS"
    const val VOID_EMPTY_ICON = 7620
    const val VOID_TOP = 8839
    const val TITLE_SCRIPT = 23
    const val LEVEL_UP_SCRIPT = 973
    const val PRAYER_ROWS = 2788
    const val SPELL_ROWS = 2787
    const val LEVEL_UP_COMBAT = 976

    /**
     * Rows whose icon is an item without a model ('Null'/'null'): the 667 prayer rows in Defence/Strength (6657) and three OSRS rows
     * whose import id is empty here (Amethyst javelin tips, Ancient essence, Spiritual mages). They get the skillcape like the other
     * OSRS rows without an own item (Prayer cape 9759, Crafting 9780, Mining 9792, Slayer 9786).
     */
    val EMPTY_ICONS = mapOf(6657 to 9759, 22589 to 9780, 23023 to 9792, 24646 to 9786)

    /** skill name -> first strings of the rows that go. */
    fun loadRules(): Map<String, Set<String>> {
        val text = requireNotNull(javaClass.getResourceAsStream("/skillguide/cleanup_rows.tsv")) { "missing skillguide/cleanup_rows.tsv" }
            .bufferedReader(Charsets.UTF_8).readText()
        return text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
            .groupBy({ it[0] }, { it[2] }).mapValues { it.value.toSet() }
    }

    /** First strings of the OSRS rows SkillGuideOsrsTool put in Attack > Special. */
    fun attackOsrsLabels(): Set<String> =
        SkillGuideOsrsTool.loadRows().filter { it.skill == ATTACK && it.tab == SPECIAL }.map { it.label }.toSet()

    fun members(s: String): String =
        s.replace(" - Members Only", "").replace("Members: ", "")
            .replace("Members who are versed", "Players who are versed").replace("Members versed", "Players versed")
            .replace("Members can ", "You can ").replace("Members now have", "You now have").replace("Members will now", "You will now")
            .replace("(They also need", "(You also need").replace(" (members)", "")
            .replace("Members using the Lunar or Dungeoneering spellbook", "Players using the Lunar spellbook")
            .replace("Members using", "Players using").replace("Member: ", "")

    fun renameAll(script: ClientScriptEditor): Boolean {
        var changed = false
        script.code.replaceAll { ins ->
            val s = ins.string
            if (s != null && members(s) != s) {
                changed = true
                Ins(ins.opcode, ins.int, members(s), ins.long).also { script.retarget(ins, it) }
            } else {
                ins
            }
        }
        return changed
    }

    data class Report(val skill: String, var removed: Int = 0, var resorted: Int = 0, val droppedTabs: MutableList<Int> = ArrayList(), var osrsTab: Int? = null)

    private fun firstString(script: ClientScriptEditor, target: Ins): String? = SkillGuideOsrsTool.rowStrings(script, target).firstOrNull()

    private fun levelOf(script: ClientScriptEditor, target: Ins): Int? = target.takeIf { it.opcode == PUSH }?.int

    /** Stable sort by level; rows without a pushed level keep the tab as it is. */
    private fun sortedByLevel(script: ClientScriptEditor, order: List<Ins>): List<Ins> =
        if (order.all { levelOf(script, it) != null }) order.sortedBy { levelOf(script, it)!! } else order

    /**
     * Patches one row script. Returns the new bytes; [report] says which tabs were dropped (old numbers) and where the OSRS tab went
     * (number after the drops), so the tab-name script and script 12 follow.
     */
    fun patchRowScript(data: ByteArray, drop: Set<String>, osrsLabels: Set<String>, specialTab: Int?, report: Report): ByteArray {
        val script = ClientScriptEditor.decode(data)
        val tabT = SkillGuideOsrsTool.tabTable(script)
        if (tabT != null) {
            val tabs = script.switchTables()[tabT].map { it.first }.sorted()
            val empty = ArrayList<Int>()
            for (tab in tabs) {
                val rt = SkillGuideOsrsTool.rowTable(script, tab) ?: continue
                val cases = script.switchTables()[rt]
                val before = cases.sortedBy { it.first }.map { it.second }
                // Match with and without 'Members: ' (some OSRS rows carry it in the cache, the list has the plain text).
                val kept = before.filterNot { t -> firstString(script, t)?.let { it in drop || members(it) in drop } == true }
                report.removed += before.size - kept.size
                kept.forEach { t ->
                    val icon = script.code[script.indexOf(t) + 1]
                    if (firstString(script, t)?.contains("Void knight equipment requires") == true && icon.opcode == PUSH && icon.int == VOID_EMPTY_ICON) {
                        icon.int = VOID_TOP
                    }
                    if (icon.opcode == PUSH) EMPTY_ICONS[icon.int]?.let { icon.int = it }
                }
                val sorted = sortedByLevel(script, kept)
                if (sorted != kept) report.resorted++
                cases.clear()
                sorted.forEachIndexed { i, t -> cases += i to t }
                if (sorted.isEmpty()) empty += tab
            }
            // Attack > Special: the OSRS rows get their own tab right behind it.
            if (specialTab != null) {
                val rt = requireNotNull(SkillGuideOsrsTool.rowTable(script, specialTab)) { "Special has no row switch" }
                val cases = script.switchTables()[rt]
                val all = cases.sortedBy { it.first }.map { it.second }
                val (osrs, own) = all.partition { firstString(script, it) in osrsLabels }
                check(osrs.isNotEmpty() && own.isNotEmpty()) { "Special: ${osrs.size} OSRS rows, ${own.size} own rows" }
                cases.clear()
                own.forEachIndexed { i, t -> cases += i to t }
                val table = script.addSwitchTable()
                osrs.forEachIndexed { i, t -> script.switchTables()[table] += i to t }
                val head = listOf(
                    Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, table),
                    Ins(PUSH, 0), Ins(PUSH, -1), Ins(STR, string = ""), Ins(STR, string = ""), Ins(RET, 0),
                )
                script.code.addAll(head)
                val tabCases = script.switchTables()[tabT]
                tabCases.replaceAll { (k, t) -> (if (k > specialTab) k + 1 else k) to t }
                tabCases += specialTab + 1 to head.first()
                tabCases.sortBy { it.first }
                empty.replaceAll { if (it > specialTab) it + 1 else it }
            }
            for (tab in empty.sortedDescending()) {
                SkillGuideOsrsTool.dropTab(script, tabT, tab)
                report.droppedTabs += tab
            }
            if (specialTab != null) report.osrsTab = specialTab + 1 - empty.count { it <= specialTab }
        }
        renameAll(script)
        return script.encode()
    }

    /** Tab-name script: the OSRS tab after Special (same case shape), then the dropped tabs (numbers as patchRowScript saw them). */
    fun patchTabScript(data: ByteArray, specialTab: Int?, droppedTabs: List<Int>): ByteArray {
        val script = ClientScriptEditor.decode(data)
        val tabT = SkillGuideOsrsTool.tabTable(script)
        if (tabT != null) {
            val cases = script.switchTables()[tabT]
            if (specialTab != null) {
                val at = script.indexOf(requireNotNull(script.switchTarget(tabT, specialTab)))
                val shape = script.code.subList(at, at + 3).toList()
                check(shape[0].string == SPECIAL && shape[1].opcode == PUSH && shape[2].opcode == RET) { "Special tab case: $shape" }
                val block = listOf(Ins(STR, string = OSRS_TAB), Ins(PUSH, shape[1].int), Ins(RET, 0))
                script.code.addAll(block)
                cases.replaceAll { (k, t) -> (if (k > specialTab) k + 1 else k) to t }
                cases += specialTab + 1 to block.first()
                cases.sortBy { it.first }
            }
            droppedTabs.sortedDescending().forEach { SkillGuideOsrsTool.dropTab(script, tabT, it) }
        } else {
            check(droppedTabs.isEmpty() && specialTab == null) { "if-chain tab script cannot drop tabs $droppedTabs" }
        }
        renameAll(script)
        return script.encode()
    }

    fun patchSkillScript(data: ByteArray, delta: Map<Int, Int>): ByteArray {
        val script = ClientScriptEditor.decode(data)
        for ((skill, d) in delta) {
            if (d == 0) continue
            val at = script.indexOf(requireNotNull(script.switchTarget(0, skill)) { "script 12 has no skill $skill" })
            val count = script.code[at + 1]
            check(script.code[at].string != null && count.opcode == PUSH) { "skill $skill case: ${script.code.subList(at, at + 2)}" }
            count.int += d
        }
        renameAll(script)
        return script.encode()
    }

    fun renamed(data: ByteArray): ByteArray {
        val script = ClientScriptEditor.decode(data)
        return if (renameAll(script)) script.encode() else data
    }

    /** Already done = Attack has the OSRS tab. */
    fun done(read: (Int) -> ByteArray): Boolean {
        val ts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(ATTACK)
        return OSRS_TAB in SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(ts))).values
    }

    fun plan(read: (Int) -> ByteArray, rules: Map<String, Set<String>>, osrsLabels: Set<String>, log: (String) -> Unit = ::println): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        fun put(id: Int, bytes: ByteArray) {
            if (!bytes.contentEquals(read(id))) out[id] = bytes
        }
        val tabScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
        val rowScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
        val skillNames = ClientScriptEditor.decode(read(SkillGuideOsrsTool.SKILL_SCRIPT)).let { s ->
            s.switchTables()[0].associate { (k, t) -> k to (t.string ?: "?") }
        }
        check(rules.keys.all { it in skillNames.values }) { "rules for unknown skills ${rules.keys - skillNames.values.toSet()}" }
        val delta = HashMap<Int, Int>()
        var removed = 0
        for (skill in rowScripts.keys.sorted()) {
            val name = skillNames[skill] ?: "?"
            val ts = requireNotNull(tabScripts[skill])
            val names = SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(ts)))
            val specialTab = if (skill == ATTACK) names.entries.single { it.value == SPECIAL }.key else null
            val report = Report(name)
            val rs = rowScripts.getValue(skill)
            put(rs, patchRowScript(read(rs), rules[name].orEmpty(), osrsLabels, specialTab, report))
            put(ts, patchTabScript(read(ts), specialTab, report.droppedTabs))
            delta[skill] = (if (specialTab != null) 1 else 0) - report.droppedTabs.size
            removed += report.removed
            log("skill $skill $name: weg=${report.removed} gesorteerd=${report.resorted} tabs weg=${report.droppedTabs.map { names[if (specialTab != null && it > specialTab) it - 1 else it] }} osrs-tab=${report.osrsTab}")
        }
        val wanted = rules.values.sumOf { it.size }
        log("regels weg: $removed (regels in de lijst: $wanted)")
        put(SkillGuideOsrsTool.SKILL_SCRIPT, patchSkillScript(read(SkillGuideOsrsTool.SKILL_SCRIPT), delta))
        for (id in listOf(TITLE_SCRIPT, LEVEL_UP_SCRIPT, LEVEL_UP_COMBAT, SPELL_ROWS, PRAYER_ROWS)) put(id, renamed(read(id)))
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
            println("ALREADY_DONE Attack has the OSRS tab")
            return
        }
        val patched =
            try {
                plan(read, loadRules(), attackOsrsLabels())
            } finally {
                library.close()
            }
        val mutations = patched.map { (id, bytes) ->
            CacheMutation(
                SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0, bytes,
                "clientscript $id: skill guide cleanup round 2 (SKILLGIDS-RONDE2-1912)",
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
