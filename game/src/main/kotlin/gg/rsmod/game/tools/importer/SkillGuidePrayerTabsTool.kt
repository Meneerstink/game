package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins

/**
 * STATS-OSRS-IMPORT-1812 round 2 (owner 19-12: 'ruinous prayers bij prayer ancient curses'; his pick: Prayer gets the tabs
 * 'Ancient Curses' and 'Ruinous Powers'). Runs AFTER [SkillGuideOsrsTool] (Prayer's tabs are then Prayers, Equipment, Milestones).
 *
 * How the 667 guide draws prayers: script 1566(skill, tab) = 1 means 'sprite mode' (rows come from 1567(skill, tab, row), which for
 * Prayer (skill 7) asks 2788(tab, row) for level, sprite, name and level-up text; the sprite is param 735 of the prayer's struct).
 * 1566 said that only for Prayer tab 0, and 2788 ignored the tab: the 20 curses (structs 888-907) sat mixed into the normal list.
 *
 *  - 1003 (tab names): 'Ancient Curses' and 'Ruinous Powers' become tab 1 and 2 (members tabs), Equipment/Milestones move to 3/4.
 *  - 1004 (rows): its tab keys 1, 2 -> 3, 4.  12: Prayer's tab count +2.  1566: Prayer tabs 0, 1, 2 are sprite mode.
 *  - 2788: a tab switch in front: tab 1 = the curse rows (moved out of the normal list, same blocks), tab 2 = 24 new Ruinous rows
 *    (level + struct [RuinousPowersCacheTool.STRUCT_BASE] + slot, the same block shape as the curses). The normal list gains
 *    Deadeye 62 / Mystic Vigour 63 ([PrayerUpgradeCacheTool] structs), and Rapid Renewal / Rigour / Augury lose their Dungeoneering
 *    requirement for what this server asks (N98: Prayer level, Rigour/Augury + 70 Defence and their scroll).
 */
object SkillGuidePrayerTabsTool {
    const val PRAYER_SKILL = 7
    const val TAB_NAMES = 1003
    const val ROWS = 1004
    const val SPRITE_MODE = 1566
    const val PRAYER_ROWS = 2788
    const val CURSES = "Ancient Curses"
    const val RUINOUS = "Ruinous Powers"
    val CURSE_STRUCTS = 888..907
    private const val ILOAD = 33
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT
    private const val RET = ClientScriptEditor.RETURN
    private const val STRUCT_PARAM = 4500
    private const val JOIN = 37
    private const val SPRITE_PARAM = 735

    /** The Ruinous Powers book in slot order (= RuinousPrayer in the plugins module, which this module cannot see). */
    val RUINOUS_PRAYERS: List<Pair<String, Int>> = listOf(
        "Rejuvenation" to 60, "Ancient Strength" to 61, "Ancient Sight" to 62, "Ancient Will" to 63, "Protect Item" to 65,
        "Ruinous Grace" to 66, "Dampen Magic" to 67, "Dampen Ranged" to 69, "Dampen Melee" to 71, "Trinitas" to 72,
        "Berserker" to 74, "Purge" to 75, "Metabolise" to 77, "Rebuke" to 78, "Vindication" to 80, "Decimate" to 82,
        "Annihilate" to 84, "Vaporise" to 86, "Fumus' Vow" to 87, "Umbra's Vow" to 88, "Cruor's Vow" to 89, "Glacies' Vow" to 90,
        "Wrath" to 91, "Intensify" to 92,
    )

    /** Rows whose Dungeoneering part becomes this server's requirement: name -> (second line or null, level-up text tail). */
    private val REQUIREMENTS = mapOf(
        "Rapid Renewal" to (null to " prayer."),
        "Rigour" to (" (with 70 Defence)" to " prayer (after reading a Dexterous prayer scroll). (They also need level 70 Defence.)"),
        "Augury" to (" (with 70 Defence)" to " prayer (after reading an Arcane prayer scroll). (They also need level 70 Defence.)"),
    )

    /** Deadeye / Mystic Vigour: name, level, struct, scroll. */
    private val UPGRADES = listOf(
        Triple("Deadeye", 62, PrayerUpgradeCacheTool.STRUCT_BASE) to "Deadeye",
        Triple("Mystic Vigour", 63, PrayerUpgradeCacheTool.STRUCT_BASE + 1) to "Mystic vigour",
    )

    private fun prayerBlock(level: Int, struct: Int, name: String, secondLine: String?, tail: String): List<Ins> {
        val out = ArrayList<Ins>()
        out += Ins(PUSH, level)
        out += Ins(PUSH, struct)
        out += Ins(PUSH, SPRITE_PARAM)
        out += Ins(STRUCT_PARAM, 0)
        out += Ins(STR, string = "Members: $name")
        if (secondLine != null) {
            out += Ins(STR, string = "<br>")
            out += Ins(STR, string = secondLine)
            out += Ins(JOIN, 3)
        }
        out += Ins(STR, string = "Members can now use the ")
        out += Ins(STR, string = "<col=000080>")
        out += Ins(STR, string = name)
        out += Ins(STR, string = "</col>")
        out += Ins(STR, string = tail)
        out += Ins(JOIN, 5)
        out += Ins(RET, 0)
        return out
    }

    /** The struct a sprite-mode row pushes (second instruction of its block), or null. */
    fun rowStruct(script: ClientScriptEditor, target: Ins): Int? {
        val at = script.indexOf(target)
        val code = script.code
        return if (at + 3 < code.size && code[at + 1].opcode == PUSH && code[at + 3].opcode == STRUCT_PARAM) code[at + 1].int else null
    }

    fun rowName(script: ClientScriptEditor, target: Ins): String? = SkillGuideOsrsTool.rowStrings(script, target).firstOrNull()

    fun patchTabNames(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        val t = requireNotNull(SkillGuideOsrsTool.tabTable(s)) { "1003 has no tab switch" }
        val names = SkillGuideOsrsTool.tabNames(s)
        check(names == mapOf(0 to "Prayers", 1 to "Equipment", 2 to "Milestones")) { "1003 tabs are $names (run SkillGuideOsrsTool first)" }
        val cases = s.switchTables()[t]
        cases.replaceAll { (k, i) -> (if (k >= 1) k + 2 else k) to i }
        listOf(1 to CURSES, 2 to RUINOUS).forEach { (tab, name) ->
            val block = listOf(Ins(STR, string = name), Ins(PUSH, 1), Ins(RET, 0))
            s.code.addAll(block)
            cases += tab to block.first()
        }
        cases.sortBy { it.first }
        return s.encode()
    }

    fun patchRows(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        val t = requireNotNull(SkillGuideOsrsTool.tabTable(s)) { "1004 has no tab switch" }
        val cases = s.switchTables()[t]
        check(cases.map { it.first }.sorted() == listOf(1, 2)) { "1004 tab keys ${cases.map { it.first }} (expected 1, 2)" }
        cases.replaceAll { (k, i) -> k + 2 to i }
        return s.encode()
    }

    fun patchSkillCount(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        val at = s.indexOf(requireNotNull(s.switchTarget(0, PRAYER_SKILL)))
        check(s.code[at].string == "Prayer" && s.code[at + 1].opcode == PUSH && s.code[at + 1].int == 3) {
            "script 12 Prayer case: ${s.code.subList(at, at + 2)} (expected 3 tabs after SkillGuideOsrsTool)"
        }
        s.code[at + 1].int = 5
        return s.encode()
    }

    /** 1566: `iload 0; push 7; if_equals; jump; iload 1; if_false -> push 1` -> the if_false becomes a switch on tabs 0, 1, 2. */
    fun patchSpriteMode(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        val at = s.find(ILOAD to 0, PUSH to PRAYER_SKILL, 8 to null, ClientScriptEditor.BRANCH to null, ILOAD to 1, 87 to null).single()
        val ifFalse = s.code[at + 5]
        val yes = requireNotNull(ifFalse.target)
        check(yes.opcode == PUSH && yes.int == 1) { "1566 tab-0 branch lands on $yes" }
        val table = s.addSwitchTable()
        s.switchTables()[table].addAll(listOf(0 to yes, 1 to yes, 2 to yes))
        ifFalse.opcode = ClientScriptEditor.SWITCH
        ifFalse.int = table
        ifFalse.target = null
        return s.encode()
    }

    fun patchPrayerRows(data: ByteArray): ByteArray {
        val s = ClientScriptEditor.decode(data)
        check(s.code[0].opcode == ILOAD && s.code[0].int == 1 && s.code[1].opcode == ClientScriptEditor.SWITCH && s.code[1].int == 0) {
            "2788 does not start with iload 1; switch 0"
        }
        val normal = s.switchTables()[0]
        val sorted = normal.sortedBy { it.first }
        val (curses, rest) = sorted.partition { rowStruct(s, it.second) in CURSE_STRUCTS }
        check(curses.size == CURSE_STRUCTS.count()) { "found ${curses.size} curse rows" }
        // Dungeoneering requirements -> this server's.
        for ((_, target) in rest) {
            val name = rowName(s, target) ?: continue
            val req = REQUIREMENTS[name.removePrefix("Members: ")] ?: continue
            var i = s.indexOf(target)
            while (s.code[i].opcode != RET) {
                val str = s.code[i].string
                if (str != null && "Dungeoneering" in str) {
                    if (str.startsWith(" (with")) {
                        if (req.first == null) {
                            // `"<br>"; " (with ..)"; join 3` -> nothing: the name stands alone.
                            check(s.code[i - 1].string == "<br>" && s.code[i + 1].opcode == JOIN && s.code[i + 1].int == 3)
                            s.code.subList(i - 1, i + 2).clear()
                            i -= 1
                            continue
                        }
                        s.code[i] = Ins(STR, string = req.first)
                    } else {
                        s.code[i] = Ins(STR, string = req.second)
                    }
                }
                i++
            }
        }
        // Normal list: without the curses, plus Deadeye / Mystic Vigour by level.
        val order = rest.map { it.second }.toMutableList()
        for ((u, scroll) in UPGRADES) {
            val block = prayerBlock(u.second, u.third, u.first, null, " prayer (after reading a $scroll prayer scroll).")
            s.code.addAll(block)
            order.add(order.indexOfLast { SkillGuideOsrsTool.rowLevel(s, it) <= u.second } + 1, block.first())
        }
        normal.clear()
        order.forEachIndexed { i, t -> normal += i to t }
        // Curses tab: the same blocks.
        val curseTable = s.addSwitchTable()
        curses.forEachIndexed { i, (_, t) -> s.switchTables()[curseTable] += i to t }
        // Ruinous tab: new blocks.
        val ruinousTable = s.addSwitchTable()
        RUINOUS_PRAYERS.forEachIndexed { slot, (name, level) ->
            val block = prayerBlock(level, RuinousPowersCacheTool.STRUCT_BASE + slot, name, null, " prayer.")
            s.code.addAll(block)
            s.switchTables()[ruinousTable] += slot to block.first()
        }
        // Tab switch in front; tab 0 (and anything else) falls through to the old `iload 1; switch 0`.
        val curseHead = listOf(Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, curseTable), Ins(ClientScriptEditor.BRANCH))
        val ruinousHead = listOf(Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, ruinousTable), Ins(ClientScriptEditor.BRANCH))
        val empty = listOf(Ins(PUSH, 0), Ins(PUSH, -1), Ins(STR, string = ""), Ins(STR, string = ""), Ins(RET, 0))
        curseHead[2].target = empty.first()
        ruinousHead[2].target = empty.first()
        val tabTable = s.addSwitchTable()
        s.switchTables()[tabTable].addAll(listOf(1 to curseHead.first(), 2 to ruinousHead.first()))
        val oldStart = s.code[0]
        val jumpOld = Ins(ClientScriptEditor.BRANCH).also { it.target = oldStart }
        s.insert(0, listOf(Ins(ILOAD, 0), Ins(ClientScriptEditor.SWITCH, tabTable), jumpOld) + curseHead + ruinousHead + empty)
        return s.encode()
    }

    /** Already done = tab-name script 1003 has the Ruinous Powers tab. */
    fun done(tabNames: ByteArray): Boolean = RUINOUS in SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(tabNames)).values

    fun plan(read: (Int) -> ByteArray): Map<Int, ByteArray> = linkedMapOf(
        TAB_NAMES to patchTabNames(read(TAB_NAMES)),
        ROWS to patchRows(read(ROWS)),
        SkillGuideOsrsTool.SKILL_SCRIPT to patchSkillCount(read(SkillGuideOsrsTool.SKILL_SCRIPT)),
        SPRITE_MODE to patchSpriteMode(read(SPRITE_MODE)),
        PRAYER_ROWS to patchPrayerRows(read(PRAYER_ROWS)),
    )

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = args.firstOrNull { it.startsWith("--targets=") }?.substringAfter('=')?.split(';') ?: LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val originals = HashMap<Int, ByteArray>()
        val read = { id: Int -> originals.getOrPut(id) { requireNotNull(library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)) { "missing clientscript $id" } } }
        if (done(read(TAB_NAMES))) {
            library.close()
            println("ALREADY_DONE Prayer has the Ruinous Powers tab")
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
                "clientscript $id: skill guide Prayer tabs Ancient Curses + Ruinous Powers (STATS-OSRS-IMPORT-1812)",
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
