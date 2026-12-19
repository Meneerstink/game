package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * SKILLGIDS-INDELING-SYSTEEM-1912 (owner 19-12 evening: 'voor elke skillgids aparte kopje OSRS waarin alles van osrs in staat' +
 * 'per skillgids ga je me vragen hoe t gaan sorteren'). Runs on the guide as the cleanup (SkillGuideCleanupTool) left it:
 *  1. Owner 19-12 ~22:00: 'de osrs kopje hoeft niet bij elke skill guide he alleen bij attack skillguide' -> only the skills in
 *     [OSRS_TAB_SKILLS] (Attack): every row SkillGuideOsrsTool added there (resources skillguide/osrs_rows.tsv, all tabs but
 *     Milestones) joins its OSRS tab, which moves to right in front of Milestones, sorted on level ([SORT]). In every other skill
 *     the OSRS rows stay in their own tabs (as live). A tab left without rows goes.
 *  2. Rows that go everywhere: Steadfast (SKILLGIDS-STEADFAST-WEG-1912); Attack: the duplicate group rows [DROP_EXACT].
 *  3. Milestones: per skill only the Max cape + the variants that belong to that skill ([RELATED_MAX_CAPES]); the OSRS max capes we
 *     do not have as an item get the Max cape icon ([MISSING_MAX_CAPES]).
 */
object SkillGuideOsrsTabTool {
    private const val ILOAD = 33
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT
    private const val RET = ClientScriptEditor.RETURN
    const val OSRS_TAB = "OSRS"
    const val MILESTONES = "Milestones"
    const val MAX_TABS = 16
    const val MAX_CAPE_ICON = 20767

    enum class Sort { LEVEL, KIND }

    /** Skills with an OSRS tab (owner 19-12 ~22:00: only Attack). */
    val OSRS_TAB_SKILLS = setOf(1)

    /** Owner picks 19-12 evening (photos ronde6): every OSRS tab on level, only Ranged on kind (bows, thrown, crossbows, armour, rest). */
    val SORT: Map<Int, Sort> = (1..24).associateWith { if (it == 3) Sort.KIND else Sort.LEVEL }

    /**
     * A string of the row contains one of these -> the row goes (every skill). Steadfast: SKILLGIDS-STEADFAST-WEG-1912. The
     * beacons and Phoenix lair went in the cleanup (owner's pick A 19-12: 'fire beacons', 'Phoenix lair'); what is left of them:
     * the Firemaking 'Beacons' explanation row (its tab then goes) and the In Pyre Need rows (phoenix, pouch, scroll, egglings).
     */
    val DROP_ANY = listOf(
        "Steadfast", "To use the beacons", "In Pyre Need",
        // Owner 19-12 ~22:30: 'ragefire boots waar komen die vandaan' - the 2011 Glacor boots, out of the drops since 2026-10-24 (N271).
        "Ragefire boots", "Glaiven boots",
        // 'blue moon en frost moon robes wat is t verschil': Frostmoon robes = the Blue moon armour again (same icon 23095).
        "Frostmoon robes",
    )

    /** skill -> exact first strings that go (Attack: owner 19-12 '1+2 weg' = the group rows next to the single ones). */
    val DROP_EXACT: Map<Int, Set<String>> = mapOf(
        1 to setOf("Battlestaves", "Crystal weaponry", "Variants of Keris partisan"),
        // Owner 19-12 ~22:50: 'eclipse set zie ik alleen de helm' -> helm, chestplate and tassets as their own rows (ADD), like Blood moon.
        3 to setOf("Eclipse set"), 5 to setOf("Eclipse set"),
    )

    /**
     * Owner 19-12 ~22:55 (klikvraag, 'Weg'): the OSRS rows for things that are not in our game go. SkillGuideOsrsTool gave them the
     * skill's own cape as icon (no item): an OSRS row (osrs_rows.tsv) with that icon goes, the skillcape rows themselves stay.
     */
    val CAPE_ICON: Map<Int, Int> = mapOf(
        1 to 9747, 2 to 9750, 3 to 9756, 4 to 9762, 5 to 9753, 6 to 9768, 7 to 9759, 8 to 9771, 9 to 9774, 10 to 9777, 11 to 9780,
        12 to 9765, 13 to 9792, 14 to 9795, 15 to 9798, 16 to 9801, 17 to 9804, 18 to 9807, 19 to 9783, 20 to 9786, 21 to 9810,
        22 to 9789, 23 to 9948,
    )

    /** Rows whose item we do have: the right icon instead of the cape. */
    val ICON_FIX: Map<Int, Map<String, Int>> = mapOf(11 to mapOf("Amethyst javelin tips" to 22590), 13 to mapOf("Ancient essence" to 23026))

    fun placeholder(skill: Int, first: String?, icon: Int, osrs: Set<String>): Boolean =
        first != null && first in osrs && icon == CAPE_ICON[skill] && !first.contains("cape", ignoreCase = true) &&
            first !in ICON_FIX[skill].orEmpty()

    /** skill -> first string -> tab it moves to (owner 19-12 ~22:40: 'onder other bij ranged zie ik nog geen quiver assembler masori assembler'). */
    val MOVE: Map<Int, Map<String, String>> = mapOf(
        3 to listOf("Ava's Assembler", "Masori assembler<br>(with 35 Defence)", "Dizana's Quiver<br>Storage: Bolts or Arrows", "Blessed Dizana's quiver")
            .associateWith { "Other" },
    )

    /** skill -> tabs that go with all their rows (owner 19-12 ~21:50: 'areas haal je weg bij ranged skill guide'). */
    val DROP_TABS: Map<Int, Set<String>> = mapOf(3 to setOf("Areas"))

    /** Texts (also inside a longer string) that get a new text (owner 19-12 ~22:10: 'heavy ballista verkeerd geschreven onder fletching'). */
    val RENAME: Map<String, String> = mapOf(
        "Light ballistae" to "Light ballista", "Heavy ballistae" to "Heavy ballista",
        "Frostmoon Spear" to "Blue moon spear", "You can now use: <col=000080>Frostmoon Spear</col>" to "You can now use: <col=000080>Blue moon spear</col>",
        // Dungeoneering is gone (owner 19-12): the Hitpoints hitsplat row no longer names Daemonheim.
        " show hitpoints restored through healing (while in Daemonheim)." to " show hitpoints restored through healing.",
    )

    /** Swaps the string constants in [RENAME] (never one that a branch or switch lands on); returns how many. */
    fun rename(script: ClientScriptEditor): Int {
        val targets = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Ins, Boolean>())
        script.code.forEach { it.target?.let(targets::add) }
        script.switchTables().forEach { table -> table.forEach { targets += it.second } }
        var n = 0
        script.code.forEachIndexed { i, x ->
            val from = x.string ?: return@forEachIndexed
            val to = RENAME.entries.fold(from) { t, (old, new) -> t.replace(old, new) }.takeIf { it != from } ?: return@forEachIndexed
            if (x in targets) return@forEachIndexed
            script.code[i] = Ins(x.opcode, x.int, to, x.long)
            n++
        }
        return n
    }

    /** New row: right after the row with string [after], in the shape (strings, ints) of the row with string [shape]. */
    data class AddRow(val skill: Int, val after: String, val shape: String, val strings: List<String>, val level: Int? = null, val icon: Int? = null)

    /**
     * Owner 19-12 ~22:15: 'we hebben ook nog geen krystilia onder slayer guide' + 'onder hitpoints zie ik geen venom of burn'.
     * Krystilia = the Wilderness slayer master in Edgeville (Slayer.Krystilia), level 1 like OSRS, after the other level-1 masters.
     * Venom/burn: next to the hitsplat colours (OSRS: venom dark green, 6 rising by 2 up to 20, anti-venom cures; burn orange).
     */
    val ADD: List<AddRow> = listOf(
        // Inserted right after 'after': listed backwards so they read chestplate, tassets, helm.
        AddRow(3, after = "Eclipse set", shape = "Eclipse set", level = 75, icon = 23092, strings = listOf(
            "Eclipse moon helm<br>(with 50 Defence)", "You can now use: <col=000080>Eclipse moon helm (with 50 Defence)</col>")),
        AddRow(3, after = "Eclipse set", shape = "Eclipse set", level = 75, icon = 23094, strings = listOf(
            "Eclipse moon tassets<br>(with 50 Defence)", "You can now use: <col=000080>Eclipse moon tassets (with 50 Defence)</col>")),
        AddRow(3, after = "Eclipse set", shape = "Eclipse set", level = 75, icon = 23093, strings = listOf(
            "Eclipse moon chestplate<br>(with 50 Defence)", "You can now use: <col=000080>Eclipse moon chestplate (with 50 Defence)</col>")),
        AddRow(5, after = "Eclipse set", shape = "Eclipse set", level = 50, icon = 23092, strings = listOf(
            "Eclipse moon helm<br>(with 75 Ranged)", "You can now use: <col=000080>Eclipse moon helm (with 75 Ranged)</col>")),
        AddRow(5, after = "Eclipse set", shape = "Eclipse set", level = 50, icon = 23094, strings = listOf(
            "Eclipse moon tassets<br>(with 75 Ranged)", "You can now use: <col=000080>Eclipse moon tassets (with 75 Ranged)</col>")),
        AddRow(5, after = "Eclipse set", shape = "Eclipse set", level = 50, icon = 23093, strings = listOf(
            "Eclipse moon chestplate<br>(with 75 Ranged)", "You can now use: <col=000080>Eclipse moon chestplate (with 75 Ranged)</col>")),
        AddRow(3, after = "Ava's Assembler", shape = "Ava's Assembler", level = 70, icon = 23068, strings = listOf(
            "Masori assembler<br>(with 35 Defence)", "You can now use: <col=000080>Masori assembler (with 35 Defence)</col>")),
        AddRow(20, after = "Zanaris", shape = "Burthorpe", strings = listOf(
            "Edgeville (Krystilia)", "<br>", " (Wilderness tasks)", "You can now receive ", "<col=000080>", "Wilderness slayer assignments",
            "</col>", " from ", "<col=000080>", "Krystilia in Edgeville", "</col>", ". Her tasks are always in the Wilderness.")),
        AddRow(6, after = "Green hitsplats", shape = "Blue hitsplats", strings = listOf(
            "<col=800000>", "Dark green hitsplats", "</col>", " are venom damage: 6 at first, 2 more every hit up to 20. Anti-venom cures it.", "")),
        AddRow(6, after = "Yellow hitsplats", shape = "Blue hitsplats", strings = listOf(
            "<col=800000>", "Orange hitsplats", "</col>", " are burn damage: fire that keeps hurting you for a few seconds.", "")),
    )

    fun drops(skill: Int, strings: List<String>): Boolean =
        strings.firstOrNull() in DROP_EXACT[skill].orEmpty() || strings.any { s -> DROP_ANY.any { it in s } }

    /** Max cape variants in OSRS order (after the plain Max cape). */
    val MAX_CAPE_ORDER = listOf(
        "Fire max cape", "Infernal max cape", "Accumulator max cape", "Assembler max cape", "Masori assembler max cape", "Dizana's max cape",
        "Saradomin max cape", "Zamorak max cape", "Guthix max cape", "Imbued Saradomin max cape", "Imbued Zamorak max cape",
        "Imbued Guthix max cape", "Imbued ancient max cape", "Ardougne max cape", "Mythical max cape",
    )

    /** OSRS max capes this cache has no item for: shown with the Max cape icon. */
    val MISSING_MAX_CAPES = setOf("Saradomin max cape", "Zamorak max cape", "Guthix max cape", "Ardougne max cape", "Mythical max cape")

    private val MELEE = listOf("Infernal max cape", "Fire max cape")
    /** Owner 19-12 ~22:25: per god together (plain, then imbued); the ancient one only exists imbued, last. */
    private val GODS = listOf(
        "Saradomin max cape", "Imbued Saradomin max cape", "Zamorak max cape", "Imbued Zamorak max cape",
        "Guthix max cape", "Imbued Guthix max cape", "Imbued ancient max cape",
    )

    /** skill -> the variants that belong to it (they come right after the Max cape). */
    val RELATED_MAX_CAPES: Map<Int, List<String>> = mapOf(
        1 to MELEE, 2 to MELEE, 5 to MELEE, 6 to MELEE,
        3 to listOf("Dizana's max cape", "Masori assembler max cape", "Assembler max cape", "Accumulator max cape"),
        4 to GODS, 7 to GODS,
        8 to listOf("Ardougne max cape"), 10 to listOf("Ardougne max cape"),
    )

    /**
     * Owner 19-12 ~21:45: 'voor elke skill alleen de capes die ermee te maken hebben' (Ranged: Max cape, Dizana, assembler, ...):
     * the Max cape + the variants of that skill; the other max cape rows leave that Milestones tab.
     */
    fun maxCapeOrder(skill: Int): List<String> = listOf("Max cape") + RELATED_MAX_CAPES[skill].orEmpty()

    private val MAX_CAPE_LABEL = Regex("^(.*max cape)<br>\\(with 99 in every skill\\)$", RegexOption.IGNORE_CASE)

    fun maxCapeName(first: String?): String? = first?.let { MAX_CAPE_LABEL.find(it)?.groupValues?.get(1) }

    /** skill -> first strings of the rows SkillGuideOsrsTool added outside Milestones (as the cache has them after the cleanup). */
    fun osrsLabels(): Map<Int, Set<String>> =
        SkillGuideOsrsTool.loadRows().filter { it.tab != MILESTONES }.groupBy { it.skill }
            .mapValues { (_, rows) -> rows.flatMap { listOf(it.label, SkillGuideCleanupTool.members(it.label)) }.toSet() }

    private fun first(script: ClientScriptEditor, t: Ins): String? = SkillGuideOsrsTool.rowStrings(script, t).firstOrNull()

    private fun level(script: ClientScriptEditor, t: Ins): Int = t.takeIf { it.opcode == PUSH }?.int ?: Int.MIN_VALUE

    /** Tab names of a tab-name script, switch or if-chain (Hitpoints 993: `iload 0; if_false|if_true|push k; if_eq; jump; push name`). */
    fun tabNames(script: ClientScriptEditor): List<String> {
        SkillGuideOsrsTool.tabTable(script)?.let { t ->
            val names = SkillGuideOsrsTool.tabNames(script)
            return (0 until (names.keys.maxOrNull() ?: -1) + 1).map { names[it] ?: "?" }.also { check(names.size == it.size) { "tab gap: $names" } }
        }
        val out = ArrayList<String>()
        val code = script.code
        var i = 0
        while (i + 3 < code.size && code[i].opcode == ILOAD && code[i].int == 0) {
            val at = when {
                (code[i + 1].opcode == 86 || code[i + 1].opcode == 87) && code[i + 2].opcode == ClientScriptEditor.BRANCH -> i + 3
                code[i + 1].opcode == PUSH && code[i + 2].opcode == 8 && code[i + 3].opcode == ClientScriptEditor.BRANCH -> i + 4
                else -> break
            }
            out += requireNotNull(code[at].string) { "if-chain tab name at $at: ${code[at]}" }
            i = at + 3
        }
        return out
    }

    data class Report(val skill: Int, val name: String, var moved: Int = 0, var dropped: Int = 0, var capes: Int = 0,
                      var osrsTab: Int? = null, var renamed: Int = 0, var newTab: Boolean = false, var movedTab: Boolean = false, val droppedTabs: MutableList<Int> = ArrayList())

    /** Row script; [tabNames] = the tab names before. Fills [report] (osrsTab/droppedTabs in the numbering after the change). */
    fun patchRowScript(data: ByteArray, skill: Int, tabNames: List<String>, labels: Set<String>, report: Report, osrs: Set<String> = emptySet()): ByteArray {
        val script = ClientScriptEditor.decode(data)
        report.renamed = rename(script)
        val tabT = SkillGuideOsrsTool.tabTable(script) ?: return script.encode()
        val tabs = script.switchTables()[tabT].map { it.first }.sorted()
        for (add in ADD.filter { it.skill == skill }) addRow(script, tabs, add)
        fun icon(t: Ins): Int = script.code[script.indexOf(t) + 1].let { if (it.opcode == PUSH) it.int else Int.MIN_VALUE }
        val moving = ArrayList<Pair<String, Ins>>() // (target tab name, row)
        val existing = tabNames.indexOf(OSRS_TAB).takeIf { it >= 0 }
        val milestones = tabNames.indexOf(MILESTONES).takeIf { it >= 0 }
        val moved = ArrayList<Triple<Int, Int, Ins>>() // (source tab, order, row)
        val empty = ArrayList<Int>()
        for (tab in tabs) {
            val rt = SkillGuideOsrsTool.rowTable(script, tab) ?: continue
            val cases = script.switchTables()[rt]
            val before = cases.sortedBy { it.first }.map { it.second }
            val dropTab = tabNames.getOrNull(tab) in DROP_TABS[skill].orEmpty()
            var kept = if (dropTab) emptyList() else before.filterNot { t ->
                drops(skill, SkillGuideOsrsTool.rowStrings(script, t)) || (tab != milestones && placeholder(skill, first(script, t), icon(t), osrs))
            }
            report.dropped += before.size - kept.size
            for (t in kept) ICON_FIX[skill]?.get(first(script, t))?.let { script.code[script.indexOf(t) + 1].int = it }
            MOVE[skill]?.let { mv ->
                val (go, stay) = kept.partition { t -> mv[first(script, t)].let { it != null && it != tabNames.getOrNull(tab) } }
                go.forEach { moving += mv.getValue(first(script, it)!!) to it }
                kept = stay
            }
            if (tab != existing && tab != milestones) {
                val (osrs, own) = kept.partition { first(script, it) in labels }
                osrs.forEach { moved += Triple(tab, moved.size, it) }
                kept = own
            }
            if (tab == milestones) kept = rebuildMaxCapes(script, skill, kept, report)
            cases.clear()
            kept.forEachIndexed { i, t -> cases += i to t }
            if (kept.isEmpty() && tab != existing) empty += tab
        }
        report.moved = moved.size
        var osrsTab = existing
        if (moved.isNotEmpty()) {
            val table = if (existing != null) {
                requireNotNull(SkillGuideOsrsTool.rowTable(script, existing))
            } else {
                val t = script.addSwitchTable()
                val head = listOf(Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, t), Ins(PUSH, 0), Ins(PUSH, -1), Ins(STR, string = ""), Ins(STR, string = ""), Ins(RET, 0))
                script.code.addAll(head)
                val at = milestones ?: (tabs.maxOrNull()!! + 1)
                val tabCases = script.switchTables()[tabT]
                tabCases.replaceAll { (k, x) -> (if (k >= at) k + 1 else k) to x }
                tabCases += at to head.first()
                tabCases.sortBy { it.first }
                empty.replaceAll { if (it >= at) it + 1 else it }
                report.newTab = true
                osrsTab = at
                t
            }
            val cases = script.switchTables()[table]
            val all = cases.sortedBy { it.first }.map { Triple(-1, it.first, it.second) } + moved
            val sorted = when (SORT[skill] ?: Sort.LEVEL) {
                Sort.LEVEL -> all.sortedWith(compareBy({ level(script, it.third) }, { it.first }, { it.second }))
                Sort.KIND -> all.sortedWith(compareBy({ it.first }, { level(script, it.third) }, { it.second }))
            }
            cases.clear()
            sorted.forEachIndexed { i, r -> cases += i to r.third }
        }
        // Owner 19-12 'gelijk trekken': an existing OSRS tab (Attack, in front of Salamanders) moves to right in front of Milestones.
        // Moved rows join their tab; then every tab is on level (owner 19-12 'perfecte sortering'), explanation rows (-1) on top.
        for ((name, t) in moving) {
            val rt = requireNotNull(SkillGuideOsrsTool.rowTable(script, tabNames.indexOf(name))) { "skill $skill: no tab $name" }
            val cases = script.switchTables()[rt]
            cases += cases.size to t
        }
        for (tab in tabs) {
            val rt = SkillGuideOsrsTool.rowTable(script, tab) ?: continue
            val cases = script.switchTables()[rt]
            val sorted = cases.sortedBy { it.first }.map { it.second }.sortedBy { level(script, it) }
            cases.clear()
            sorted.forEachIndexed { i, t -> cases += i to t }
        }
        if (existing != null && milestones != null && existing < milestones - 1) {
            val last = milestones - 1
            script.switchTables()[tabT].replaceAll { (k, x) -> (if (k == existing) last else if (k in existing + 1..last) k - 1 else k) to x }
            script.switchTables()[tabT].sortBy { it.first }
            empty.replaceAll { if (it in existing + 1..last) it - 1 else it }
            osrsTab = last
            report.movedTab = true
        }
        for (tab in empty.sortedDescending()) {
            SkillGuideOsrsTool.dropTab(script, tabT, tab)
            report.droppedTabs += tab
        }
        report.osrsTab = osrsTab?.let { o -> o - empty.count { it < o } }
        val count = script.switchTables()[tabT].size
        check(count <= MAX_TABS) { "skill $skill: $count tabs (max $MAX_TABS)" }
        return script.encode()
    }

    private fun addRow(script: ClientScriptEditor, tabs: List<Int>, add: AddRow) {
        fun find(key: String): Pair<Int, Ins> = tabs.mapNotNull { tab ->
            SkillGuideOsrsTool.rowTable(script, tab)?.let { rt -> script.switchTables()[rt].firstOrNull { (_, t) -> key in SkillGuideOsrsTool.rowStrings(script, t) }?.let { rt to it.second } }
        }.singleOrNull() ?: error("skill ${add.skill}: no single row with '$key'")
        val key = add.strings.first { it != "<col=800000>" && it != "<br>" }
        if (tabs.any { tab -> SkillGuideOsrsTool.rowTable(script, tab)?.let { rt -> script.switchTables()[rt].any { (_, t) -> key in SkillGuideOsrsTool.rowStrings(script, t) } } == true }) return
        val (rt, anchor) = find(add.after)
        val shape = find(add.shape).second
        var i = script.indexOf(shape)
        val block = ArrayList<Ins>()
        val want = SkillGuideOsrsTool.rowStrings(script, shape).size
        check(want == add.strings.size) { "skill ${add.skill}: shape '${add.shape}' has $want strings ${SkillGuideOsrsTool.rowStrings(script, shape)}, given ${add.strings.size}" }
        val strings = add.strings.iterator()
        while (true) {
            val x = script.code[i++]
            check(x.target == null) { "skill ${add.skill}: branch inside the row shape" }
            block += when {
                x.string != null -> Ins(x.opcode, x.int, strings.next(), x.long)
                block.isEmpty() && add.level != null -> Ins(x.opcode, add.level)
                block.size == 1 && add.icon != null && x.opcode == PUSH -> Ins(x.opcode, add.icon)
                else -> Ins(x.opcode, x.int, null, x.long)
            }
            if (x.opcode == RET) break
        }
        check(!strings.hasNext()) { "skill ${add.skill}: the shape of '${add.shape}' has fewer strings than ${add.strings}" }
        script.code.addAll(block)
        val cases = script.switchTables()[rt]
        val order = cases.sortedBy { it.first }.map { it.second }.toMutableList()
        order.add(order.indexOfFirst { it === anchor } + 1, block.first())
        cases.clear()
        order.forEachIndexed { n, t -> cases += n to t }
    }

    /** Milestones rows: every max cape row out, then all of them back in [maxCapeOrder] right behind the last row up to level 99. */
    private fun rebuildMaxCapes(script: ClientScriptEditor, skill: Int, rows: List<Ins>, report: Report): List<Ins> {
        val capes = rows.filter { maxCapeName(first(script, it)) != null }
        if (capes.isEmpty()) return rows
        val byName = capes.associateBy { maxCapeName(first(script, it))!!.lowercase() }
        val template = requireNotNull(byName["max cape"]) { "skill $skill: no Max cape row in Milestones" }
        val tStrings = SkillGuideOsrsTool.rowStrings(script, template)
        val rest = rows.filterNot { it in capes }
        val out = ArrayList<Ins>()
        for (name in maxCapeOrder(skill)) {
            val row = byName[name.lowercase()] ?: run {
                check(name in MISSING_MAX_CAPES) { "skill $skill: no row for $name" }
                val block = listOf(
                    Ins(PUSH, 99), Ins(PUSH, MAX_CAPE_ICON),
                    Ins(STR, string = tStrings[0].replace("Max cape", name)),
                    Ins(STR, string = tStrings[1].replace("Max cape", name)),
                    Ins(RET, 0),
                )
                script.code.addAll(block)
                block.first()
            }
            out += row
        }
        report.capes = out.size
        val at = rest.indexOfLast { level(script, it) <= 99 } + 1
        return rest.subList(0, at) + out + rest.subList(at, rest.size)
    }

    /** Tab-name script: [names] become the tabs (the existing cases are reused, OSRS copies the Milestones case shape). */
    fun patchTabScript(data: ByteArray, names: List<String>): ByteArray {
        val script = ClientScriptEditor.decode(data)
        val tabT = SkillGuideOsrsTool.tabTable(script)
        if (tabT == null) {
            // If-chain (Hitpoints): becomes a switch.
            script.code.clear()
            val t = script.addSwitchTable()
            script.code.addAll(listOf(Ins(ILOAD, 0), Ins(ClientScriptEditor.SWITCH, t), Ins(STR, string = ""), Ins(PUSH, -1), Ins(RET, 0)))
            names.forEachIndexed { i, n ->
                val block = listOf(Ins(STR, string = n), Ins(PUSH, 0), Ins(RET, 0))
                script.code.addAll(block)
                script.switchTables()[t] += i to block.first()
            }
            return script.encode()
        }
        val cases = script.switchTables()[tabT]
        val byName = cases.associate { (_, x) -> requireNotNull(x.string) { "tab case $x" } to x }
        cases.clear()
        names.forEachIndexed { i, n ->
            val target = byName[n] ?: run {
                val shape = byName[MILESTONES] ?: byName.values.first()
                val flag = script.code[script.indexOf(shape) + 1]
                check(flag.opcode == PUSH) { "tab case shape $shape $flag" }
                val block = listOf(Ins(STR, string = n), Ins(PUSH, flag.int), Ins(RET, 0))
                script.code.addAll(block)
                block.first()
            }
            cases += i to target
        }
        return script.encode()
    }

    fun patchSkillScript(data: ByteArray, delta: Map<Int, Int>): ByteArray = SkillGuideCleanupTool.patchSkillScript(data, delta)

    /** Already done = Attack's OSRS tab is right in front of Milestones (before: in front of Salamanders). */
    fun done(read: (Int) -> ByteArray): Boolean {
        val ts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(1)
        val names = tabNames(ClientScriptEditor.decode(read(ts)))
        return names.indexOf(OSRS_TAB).let { it >= 0 && it == names.indexOf(MILESTONES) - 1 }
    }

    fun plan(read: (Int) -> ByteArray, labels: Map<Int, Set<String>> = osrsLabels(), log: (String) -> Unit = ::println): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        fun put(id: Int, bytes: ByteArray) {
            if (!bytes.contentEquals(read(id))) out[id] = bytes
        }
        val tabScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH))
        val rowScripts = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH))
        val skillNames = ClientScriptEditor.decode(read(SkillGuideOsrsTool.SKILL_SCRIPT)).let { s ->
            s.switchTables()[0].associate { (k, t) -> k to (t.string ?: "?") }
        }
        val delta = HashMap<Int, Int>()
        for (skill in rowScripts.keys.sorted()) {
            if (skill == SkillGuideOsrsTool.DUNGEONEERING_SKILL) continue
            val ts = requireNotNull(tabScripts[skill])
            val names = tabNames(ClientScriptEditor.decode(read(ts)))
            val report = Report(skill, skillNames[skill] ?: "?")
            val rs = rowScripts.getValue(skill)
            val own = if (skill in OSRS_TAB_SKILLS) labels[skill].orEmpty() else emptySet()
            put(rs, patchRowScript(read(rs), skill, names, own, report, labels[skill].orEmpty()))
            val newNames = names.toMutableList()
            if (report.newTab) newNames.add(names.indexOf(MILESTONES).takeIf { it >= 0 } ?: names.size, OSRS_TAB)
            if (report.movedTab) {
                newNames.remove(OSRS_TAB)
                newNames.add(newNames.indexOf(MILESTONES), OSRS_TAB)
            }
            // droppedTabs are numbered after the OSRS tab went in.
            report.droppedTabs.sortedDescending().forEach { newNames.removeAt(it) }
            if (newNames != names) put(ts, patchTabScript(read(ts), newNames))
            delta[skill] = newNames.size - names.size
            log("skill $skill ${report.name}: naar OSRS=${report.moved} weg=${report.dropped} max capes=${report.capes} hernoemd=${report.renamed} " +
                "tabs weg=${report.droppedTabs} osrs-tab=${report.osrsTab} tabs=${newNames.size} ${if (report.newTab) "(nieuw)" else ""}${if (report.movedTab) "(verplaatst)" else ""}")
        }
        put(SkillGuideOsrsTool.SKILL_SCRIPT, patchSkillScript(read(SkillGuideOsrsTool.SKILL_SCRIPT), delta))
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
            println("ALREADY_DONE Attack's OSRS tab is in front of Milestones")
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
                "clientscript $id: skill guide OSRS tab per skill (SKILLGIDS-INDELING-SYSTEEM-1912)",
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
