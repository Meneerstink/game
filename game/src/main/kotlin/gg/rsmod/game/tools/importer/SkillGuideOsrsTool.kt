package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * STATS-DUNG-ITEMS-1812 + STATS-OSRS-IMPORT-1812 (owner 19-12: 'verneuk de huidige layout niet haal alleen dungeoneering weg' +
 * 'vul de osrs dingen aan'; his picks: keep the 667 guide, also show OSRS rows we do not have, Constitution -> Hitpoints).
 *
 * The 667 skill guide is all clientscripts (index 12): script 12 = per skill bit the name + number of tabs, script 13 -> the tab-name
 * script, script 14 -> the row script. Row script (tab, row): switch table 0 on the tab, per tab a switch on the row; a row case pushes
 * level, icon item, name and the level-up text and returns; the list stops at the first row without a case (icon -1 = default).
 *
 * What this does, per skill 1..24 (Dungeoneering's own guide, bit 25, is left alone):
 *  1. The 'Dungeoneering' tab goes: its case leaves the tab switch of the row script and of the tab-name script, the tabs behind it
 *     move one down, script 12's tab count -1. The old code stays in the script, unreachable.
 *  2. Rows in the other tabs that need or mention Dungeoneering/Daemonheim (gravite, chaotics, coal bag, ...) leave their row switch.
 *  3. 'Constitution' -> 'Hitpoints' and 'life points' -> 'hitpoints' in every string of the guide scripts.
 *  4. OSRS rows (dbtables 212/213 of OpenRS2 cache 2762, prepared in resources skillguide/osrs_rows.tsv: only rows our guide does not
 *     cover yet, already mapped to one of OUR tabs) are appended as new row blocks at the end of the script and slotted into the tab
 *     by level (behind the last row with a level <= theirs), so the existing rows keep their order.
 */
object SkillGuideOsrsTool {
    const val CLIENTSCRIPT_INDEX = 12
    const val SKILL_SCRIPT = 12
    const val TAB_SCRIPT_SWITCH = 13
    const val ROW_SCRIPT_SWITCH = 14
    const val DUNGEONEERING_SKILL = 25
    const val DUNGEONEERING = "Dungeoneering"
    private const val ILOAD = 33

    data class OsrsRow(
        val skill: Int,
        val tab: String,
        val level: Int,
        val icon: Int,
        val name: String,
        val members: Boolean,
    ) {
        val label: String get() = if (members) "Members: $name" else name
        val plain: String get() = name.replace(Regex("<[^>]+>"), " ").replace(Regex(" +"), " ").trim()
        val levelUpText: String get() = (if (members) "Members can now use: " else "You can now use: ") + "<col=000080>$plain</col>"
    }

    fun loadRows(): List<OsrsRow> {
        val text = requireNotNull(javaClass.getResourceAsStream("/skillguide/osrs_rows.tsv")) { "missing skillguide/osrs_rows.tsv" }
            .bufferedReader(Charsets.UTF_8).readText()
        return text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val p = line.split('\t')
            OsrsRow(p[0].toInt(), p[1], p[2].toInt(), p[3].toInt(), p[4], p[5] == "1")
        }.toList()
    }

    /** Strings shown to the player that say Constitution / life points. */
    fun rename(s: String): String =
        s.replace("Constitution", "Hitpoints").replace("constitution", "hitpoints")
            .replace("Life points", "Hitpoints").replace("life points", "hitpoints").replace("lifepoints", "hitpoints")

    private fun renameAll(script: ClientScriptEditor): Boolean {
        var changed = false
        script.code.replaceAll { ins ->
            val s = ins.string
            if (s != null && rename(s) != s) {
                changed = true
                Ins(ins.opcode, ins.int, rename(s), ins.long).also { script.retarget(ins, it) }
            } else {
                ins
            }
        }
        return changed
    }

    /** Table index of the switch that follows `iload [arg]` (0 = tab, 1 = row) at [at] in the code, or null. */
    private fun switchAfterLoad(script: ClientScriptEditor, at: Int, arg: Int): Int? {
        val code = script.code
        if (at + 1 >= code.size) return null
        if (code[at].opcode != ILOAD || code[at].int != arg || code[at + 1].opcode != ClientScriptEditor.SWITCH) return null
        return code[at + 1].int
    }

    /** The tab switch (`iload 0; switch`) of a tab-name or row script, or null for an if-chain script (Constitution). */
    fun tabTable(script: ClientScriptEditor): Int? = switchAfterLoad(script, 0, 0)

    /** Tab-name script: tab -> name (first string of its case). */
    fun tabNames(script: ClientScriptEditor): Map<Int, String> {
        val t = tabTable(script) ?: return emptyMap()
        return script.switchTables()[t].associate { (key, target) ->
            key to (script.code.drop(script.indexOf(target)).take(4).firstOrNull { it.string != null }?.string ?: "?")
        }
    }

    /** Removes tab [tab] from switch table [table]; the higher tabs move one down. */
    fun dropTab(script: ClientScriptEditor, table: Int, tab: Int) {
        val cases = script.switchTables()[table]
        check(cases.removeIf { it.first == tab }) { "tab $tab not in table $table" }
        cases.replaceAll { (k, t) -> (if (k > tab) k - 1 else k) to t }
        cases.sortBy { it.first }
    }

    /** Row table of tab [tab] in a row script: the case lands on `iload 1; switch n` (null for the spell/prayer tabs). */
    fun rowTable(script: ClientScriptEditor, tab: Int): Int? {
        val t = tabTable(script) ?: return null
        val target = script.switchTarget(t, tab) ?: return null
        return switchAfterLoad(script, script.indexOf(target), 1)
    }

    /**
     * Small tabs (Strength 'Areas', ...) pick the row with an if-chain instead of a switch: `iload 1; if_false; jump next` = row 0,
     * `iload 1; if_true; jump next` = row 1, `iload 1; push k; if_equals; jump next` = row k. Returns (row, first instruction of
     * its block) or empty when the tab case is not such a chain (spell tabs call another script).
     */
    fun ifChainRows(script: ClientScriptEditor, start: Ins): List<Pair<Int, Ins>> {
        val code = script.code
        val out = ArrayList<Pair<Int, Ins>>()
        var i = script.indexOf(start)
        while (i + 3 < code.size && code[i].opcode == ILOAD && code[i].int == 1) {
            val (key, jump) =
                when {
                    code[i + 1].opcode == 87 && code[i + 1].int == 1 && code[i + 2].opcode == ClientScriptEditor.BRANCH -> 0 to i + 2
                    code[i + 1].opcode == 86 && code[i + 1].int == 1 && code[i + 2].opcode == ClientScriptEditor.BRANCH -> 1 to i + 2
                    code[i + 1].opcode == ClientScriptEditor.PUSH_CONSTANT_INT && code[i + 2].opcode == 8 && code[i + 2].int == 1 &&
                        code[i + 3].opcode == ClientScriptEditor.BRANCH -> code[i + 1].int to i + 3
                    else -> break
                }
            if (out.any { it.first == key }) break
            out += key to code[jump + 1]
            i = script.indexOf(code[jump].target!!)
        }
        return out
    }

    /** Gives every tab of a row script a row switch: an if-chain tab gets `iload 1; switch n` + an empty-row default in front. */
    fun switchifyTabs(script: ClientScriptEditor): Int {
        val tabT = tabTable(script) ?: return 0
        var converted = 0
        for ((tab, target) in script.switchTables()[tabT].toList()) {
            if (rowTable(script, tab) != null) continue
            val rows = ifChainRows(script, target)
            if (rows.isEmpty()) continue
            val table = script.addSwitchTable()
            script.switchTables()[table].addAll(rows.sortedBy { it.first })
            val head = listOf(
                Ins(ILOAD, 1),
                Ins(ClientScriptEditor.SWITCH, table),
                Ins(ClientScriptEditor.PUSH_CONSTANT_INT, 0),
                Ins(ClientScriptEditor.PUSH_CONSTANT_INT, -1),
                Ins(ClientScriptEditor.STRING_CONSTANT, string = ""),
                Ins(ClientScriptEditor.STRING_CONSTANT, string = ""),
                Ins(ClientScriptEditor.RETURN, 0),
            )
            script.insert(script.indexOf(target), head)
            script.switchTables()[tabT].replaceAll { (k, t) -> k to if (k == tab) head.first() else t }
            converted++
        }
        return converted
    }

    /** All strings of a row case (until its RETURN). */
    fun rowStrings(script: ClientScriptEditor, target: Ins): List<String> {
        val out = ArrayList<String>()
        var i = script.indexOf(target)
        while (i < script.code.size && script.code[i].opcode != ClientScriptEditor.RETURN) {
            script.code[i].string?.let { out += it }
            i++
        }
        return out
    }

    fun rowLevel(script: ClientScriptEditor, target: Ins): Int =
        target.takeIf { it.opcode == ClientScriptEditor.PUSH_CONSTANT_INT }?.int ?: Int.MIN_VALUE

    fun mentionsDungeoneering(strings: List<String>): Boolean = strings.any { "Dungeoneering" in it || "Daemonheim" in it }

    data class SkillReport(val skill: Int, val name: String, var droppedTab: Int? = null, var droppedRows: Int = 0, var added: Int = 0)

    /**
     * Patches one row script: drops tab [dungTab] (if any), the Dungeoneering rows, renames, and adds [rows] to the tab named
     * [tabIndexByName]. Returns the new bytes (unchanged input when nothing changed).
     */
    fun patchRowScript(
        data: ByteArray,
        dungTab: Int?,
        tabIndexByName: Map<String, Int>,
        rows: List<OsrsRow>,
        report: SkillReport,
    ): ByteArray {
        val script = ClientScriptEditor.decode(data)
        var changed = renameAll(script)
        val tabT = tabTable(script) ?: return if (changed) script.encode() else data
        if (switchifyTabs(script) > 0) changed = true
        val tabs =script.switchTables()[tabT].map { it.first }
        // 2. Dungeoneering rows in the other tabs (before the tab numbers move).
        for (tab in tabs) {
            if (tab == dungTab) continue
            val rt = rowTable(script, tab) ?: continue
            val cases = script.switchTables()[rt]
            val keep = cases.sortedBy { it.first }.filterNot { mentionsDungeoneering(rowStrings(script, it.second)) }
            if (keep.size != cases.size) {
                report.droppedRows += cases.size - keep.size
                cases.clear()
                keep.forEachIndexed { i, (_, t) -> cases += i to t }
                changed = true
            }
        }
        // 4. OSRS rows, per tab, slotted in by level.
        for ((tabName, add) in rows.groupBy { it.tab }) {
            val tab = requireNotNull(tabIndexByName[tabName]) { "skill ${report.skill}: no tab '$tabName' (${tabIndexByName.keys})" }
            val rt = requireNotNull(rowTable(script, tab)) { "skill ${report.skill}: tab '$tabName' has no row switch" }
            val cases = script.switchTables()[rt]
            val order = cases.sortedBy { it.first }.map { it.second }.toMutableList()
            for (row in add.sortedBy { it.level }) {
                val block = listOf(
                    Ins(ClientScriptEditor.PUSH_CONSTANT_INT, row.level),
                    Ins(ClientScriptEditor.PUSH_CONSTANT_INT, row.icon),
                    Ins(ClientScriptEditor.STRING_CONSTANT, string = row.label),
                    Ins(ClientScriptEditor.STRING_CONSTANT, string = row.levelUpText),
                    Ins(ClientScriptEditor.RETURN, 0),
                )
                script.code.addAll(block)
                val at = order.indexOfLast { rowLevel(script, it) <= row.level } + 1
                order.add(at, block.first())
                report.added++
            }
            cases.clear()
            order.forEachIndexed { i, t -> cases += i to t }
            changed = true
        }
        // 1. The Dungeoneering tab.
        if (dungTab != null) {
            dropTab(script, tabT, dungTab)
            report.droppedTab = dungTab
            changed = true
        }
        return if (changed) script.encode() else data
    }

    fun patchTabScript(data: ByteArray, dungTab: Int?): ByteArray {
        val script = ClientScriptEditor.decode(data)
        var changed = renameAll(script)
        if (dungTab != null) {
            dropTab(script, requireNotNull(tabTable(script)), dungTab)
            changed = true
        }
        return if (changed) script.encode() else data
    }

    /** Script 12: tab count -1 for every skill in [dropped], and the Constitution -> Hitpoints name. */
    fun patchSkillScript(data: ByteArray, dropped: Set<Int>): ByteArray {
        val script = ClientScriptEditor.decode(data)
        var changed = renameAll(script)
        for (skill in dropped) {
            val at = script.indexOf(requireNotNull(script.switchTarget(0, skill)) { "script 12 has no skill $skill" })
            val count = script.code[at + 1]
            check(script.code[at].string != null && count.opcode == ClientScriptEditor.PUSH_CONSTANT_INT) { "skill $skill case: ${script.code.subList(at, at + 2)}" }
            count.int -= 1
            changed = true
        }
        return if (changed) script.encode() else data
    }

    /** script 13/14: skill -> the script id its case calls (last int operand before the RETURN: op 40 gosub). */
    fun gosubs(data: ByteArray): Map<Int, Int> {
        val script = ClientScriptEditor.decode(data)
        return script.switchTables()[0].associate { (skill, target) ->
            var i = script.indexOf(target)
            while (script.code[i].opcode != 40) i++
            skill to script.code[i].int
        }
    }

    /** Builds every mutation; [read] gives a clientscript's bytes. */
    fun plan(read: (Int) -> ByteArray, rows: List<OsrsRow>, log: (String) -> Unit = ::println): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        val tabScripts = gosubs(read(TAB_SCRIPT_SWITCH))
        val rowScripts = gosubs(read(ROW_SCRIPT_SWITCH))
        val dropped = HashSet<Int>()
        val skillNames = ClientScriptEditor.decode(read(SKILL_SCRIPT)).let { s ->
            s.switchTables()[0].associate { (k, t) -> k to (t.string ?: "?") }
        }
        for (skill in rowScripts.keys.sorted()) {
            if (skill == DUNGEONEERING_SKILL) continue
            val ts = requireNotNull(tabScripts[skill]) { "no tab script for skill $skill" }
            val tsData = read(ts)
            val names = tabNames(ClientScriptEditor.decode(tsData))
            val byName = if (names.isEmpty()) mapOf("Constitution" to 0, "Armour" to 1, "Milestones" to 2) else names.entries.associate { it.value to it.key }
            val dungTab = names.entries.singleOrNull { it.value == DUNGEONEERING }?.key
            val report = SkillReport(skill, skillNames[skill] ?: "?")
            val rs = rowScripts.getValue(skill)
            val newRows = patchRowScript(read(rs), dungTab, byName, rows.filter { it.skill == skill }, report)
            val newTabs = patchTabScript(tsData, dungTab)
            if (!newRows.contentEquals(read(rs))) out[rs] = newRows
            if (!newTabs.contentEquals(tsData)) out[ts] = newTabs
            if (dungTab != null) dropped += skill
            log("skill $skill ${report.name}: dungeoneering tab=${report.droppedTab} dung rows weg=${report.droppedRows} osrs erbij=${report.added}")
        }
        val s12 = read(SKILL_SCRIPT)
        val new12 = patchSkillScript(s12, dropped)
        if (!new12.contentEquals(s12)) out[SKILL_SCRIPT] = new12
        val missing = rows.map { it.skill }.toSet() - rowScripts.keys
        check(missing.isEmpty()) { "rows for unknown skills $missing" }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = args.firstOrNull { it.startsWith("--targets=") }?.substringAfter('=')?.split(';') ?: LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val originals = HashMap<Int, ByteArray>()
        val read = { id: Int -> originals.getOrPut(id) { requireNotNull(library.data(CLIENTSCRIPT_INDEX, id, 0)) { "missing clientscript $id" } } }
        val first = ClientScriptEditor.decode(read(TAB_SCRIPT_SWITCH))
        // Already done = no tab-name script has a Dungeoneering tab any more (bit 1 Attack is the canary).
        val attackTabs = tabNames(ClientScriptEditor.decode(read(gosubs(read(TAB_SCRIPT_SWITCH)).getValue(1))))
        if (DUNGEONEERING !in attackTabs.values) {
            library.close()
            println("ALREADY_DONE the skill guide has no Dungeoneering tabs")
            return
        }
        check(first.switchTables().isNotEmpty())
        val patched =
            try {
                plan(read, loadRows())
            } finally {
                library.close()
            }
        val mutations = patched.map { (id, bytes) ->
            CacheMutation(
                CLIENTSCRIPT_INDEX, id, 0, bytes,
                "clientscript $id: skill guide without Dungeoneering + OSRS rows (STATS-OSRS-IMPORT-1812)",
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
