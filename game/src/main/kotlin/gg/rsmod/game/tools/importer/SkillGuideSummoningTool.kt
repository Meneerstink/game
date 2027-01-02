package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins
import java.io.File

/**
 * The Summoning guide (skill 24) after three reports of the owner on 26-12-2026:
 *  - SPELER-20261226-8 "verwijder kopje other met de effigies": the tab 'Other' held only the four ancient effigies, they go.
 *  - SPELER-20261226-10 "aparte kopje zien met trinkets en wat ze doen": the same tab is now 'Trinkets', one row per trinket with
 *    what it does ([TRINKETS]).
 *  - SPELER-20261226-9 "missen wij onze custom pets goblin pet sheep en barrows": our own pets open the 'Pets' tab.
 * Owner 2027-01-02 (SPELER-20270102-14/-15, his approval of the picture): the trinkets that have nothing to do with a pet are out of 'Trinkets', and our
 * fighting pets have a tab of their own, 'Battle Pets', under 'Familiars'; a row there is only the name.
 *
 * Verbs: `dump` prints every tab and row; no verb plans, `--apply` writes (CacheTransaction, both caches); `--pets=<map>` = another data/cfg/pets. A second run changes nothing.
 */
object SkillGuideSummoningTool {
    const val SUMMONING = 24
    const val OTHER = "Other"
    const val TRINKETS_TAB = "Trinkets"
    const val FAMILIARS_TAB = "Familiars"
    const val BATTLE_TAB = "Battle Pets"
    private const val ILOAD = 33
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT

    /** An icon and the row's two lines: the name and what it does. */
    data class Entry(val item: Int, val name: String, val line: String = "", val level: Int = 1) {
        val text get() = if (line.isEmpty()) name else "$name<br>$line"
    }

    /** One line of the guide holds about 40 letters. The slots are those of BurdenTrinkets.Tier (SkillGuideTrinketRowsTests in plugins compares them). */
    val TRINKETS =
        listOf(
            Entry(24232, "Kalphite burden trinket", "Bind it to your pet: it carries 6 items", 25),
            Entry(24233, "Bull ant burden trinket", "Bind it to your pet: it carries 7 items", 40),
            Entry(24234, "Terrorbird burden trinket", "Bind it to your pet: it carries 10 items", 52),
            Entry(24235, "Tortoise burden trinket", "Bind it to your pet: it carries 14 items", 67),
            Entry(24236, "Pack yak burden trinket", "Bind it to your pet: it carries 20 items", 80),
        )

    /** The pets of 78 Member (Membership.MEMBER_PETS). */
    val MEMBER_PETS = setOf("Pet goblin", "Pet sheep")

    private fun rows(root: File, name: String) =
        File(root, name).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t').map(String::trim) }

    private fun items(root: File) = rows(root, "pets_667.tsv").associate { it[0] to it[1].toInt() }

    /** The fighting pets of pet_levels.tsv (lowest Summoning level first), with their item of pets_667.tsv. */
    fun battlePets(root: File = File(RspsPaths.data("cfg/pets"))): List<Entry> {
        val items = items(root)
        return rows(root, "pet_levels.tsv").map { Entry(items.getValue(it[0]), it[0], level = it[1].toInt()) }
    }

    /** The two pets of 78 Member, first in 'Pets'. */
    fun memberPets(root: File = File(RspsPaths.data("cfg/pets"))): List<Entry> {
        val items = items(root)
        return MEMBER_PETS.map { Entry(items.getValue(it), it, "Pet of 78 Member") }
    }

    private fun block(entry: Entry) =
        listOf(Ins(PUSH, entry.level), Ins(PUSH, entry.item), Ins(STR, string = entry.text), Ins(STR, string = ""), Ins(ClientScriptEditor.RETURN, 0))

    /** The row script: [tab] holds only [entries]. */
    fun replaceRows(script: ClientScriptEditor, tab: Int, entries: List<Entry>) = setRows(script, tab, entries, emptyList())

    /** The row script: [entries] come first in [tab], a row that already shows one of those items goes. */
    fun putInFront(script: ClientScriptEditor, tab: Int, entries: List<Entry>, out: Set<Int> = emptySet()) {
        val items = entries.map { it.item }.toSet() + out
        val keep = cases(script, tab).filter { script.code[script.indexOf(it) + 1].int !in items }
        setRows(script, tab, entries, keep)
    }

    private fun cases(script: ClientScriptEditor, tab: Int): List<Ins> =
        script.switchTables()[requireNotNull(SkillGuideOsrsTool.rowTable(script, tab)) { "tab $tab has no row switch" }].sortedBy { it.first }.map { it.second }

    private fun setRows(script: ClientScriptEditor, tab: Int, entries: List<Entry>, keep: List<Ins>) {
        val table = requireNotNull(SkillGuideOsrsTool.rowTable(script, tab)) { "tab $tab has no row switch" }
        val blocks = entries.map(::block)
        blocks.forEach { script.code.addAll(it) }
        val cases = script.switchTables()[table]
        cases.clear()
        (blocks.map { it.first() } + keep).forEachIndexed { i, target -> cases += i to target }
    }

    fun rows(data: ByteArray, tab: Int): List<Triple<Int, Int, String>> {
        val script = ClientScriptEditor.decode(data)
        return cases(script, tab).map { t -> script.indexOf(t).let { Triple(script.code[it].int, script.code[it + 1].int, script.code[it + 2].string ?: "") } }
    }

    /** A new, still empty tab at place [at]; the tabs behind it move one up. */
    private fun addTab(script: ClientScriptEditor, at: Int) {
        val rows = script.addSwitchTable()
        val head = listOf(Ins(ILOAD, 1), Ins(ClientScriptEditor.SWITCH, rows), Ins(PUSH, 0), Ins(PUSH, -1), Ins(STR, string = ""), Ins(STR, string = ""), Ins(ClientScriptEditor.RETURN, 0))
        script.code.addAll(head)
        val tabs = script.switchTables()[requireNotNull(SkillGuideOsrsTool.tabTable(script)) { "row script without a tab switch" }]
        tabs.replaceAll { (tab, target) -> (if (tab >= at) tab + 1 else tab) to target }
        tabs += at to head.first()
        tabs.sortBy { it.first }
    }

    fun plan(
        read: (Int) -> ByteArray,
        battle: List<Entry> = battlePets(),
        member: List<Entry> = memberPets(),
    ): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        val tabScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(SUMMONING)
        val rowScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(SUMMONING)
        val old = SkillGuideOverviewTool.tabNames(read, SUMMONING)
        val names = old.map { if (it == OTHER) TRINKETS_TAB else it }.toMutableList()
        check(FAMILIARS_TAB in names && SkillGuideSummoningPetsTool.PETS_TAB in names && TRINKETS_TAB in names) { "Summoning guide tabs: $names" }
        val script = ClientScriptEditor.decode(read(rowScript))
        if (BATTLE_TAB !in names) {
            val at = names.indexOf(FAMILIARS_TAB) + 1
            names.add(at, BATTLE_TAB)
            addTab(script, at)
            out[SkillGuideOsrsTool.SKILL_SCRIPT] = SkillGuideOsrsTabTool.patchSkillScript(read(SkillGuideOsrsTool.SKILL_SCRIPT), mapOf(SUMMONING to 1))
        }
        if (names != old) out[tabScript] = SkillGuideOsrsTabTool.patchTabScript(read(tabScript), names)

        val wanted = { entries: List<Entry> -> entries.map { Triple(it.level, it.item, it.text) } }
        val now = { tab: Int -> cases(script, tab).map { t -> script.indexOf(t).let { Triple(script.code[it].int, script.code[it + 1].int, script.code[it + 2].string ?: "") } } }
        val battleTab = names.indexOf(BATTLE_TAB)
        val petsTab = names.indexOf(SkillGuideSummoningPetsTool.PETS_TAB)
        val trinketTab = names.indexOf(TRINKETS_TAB)
        val fighting = battle.map { it.item }.toSet()
        val pets = now(petsTab)
        val done = names == old && now(battleTab) == wanted(battle) && now(trinketTab) == wanted(TRINKETS) &&
            pets.take(member.size) == wanted(member) && pets.none { it.second in fighting }
        if (!done) {
            replaceRows(script, battleTab, battle)
            replaceRows(script, trinketTab, TRINKETS)
            putInFront(script, petsTab, member, out = fighting)
            out[rowScript] = script.encode()
        }
        return out
    }

    private fun dump(read: (Int) -> ByteArray) {
        val rowScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(SUMMONING)
        SkillGuideOverviewTool.tabNames(read, SUMMONING).forEachIndexed { tab, name ->
            println("TAB $tab '$name'")
            rows(read(rowScript), tab).forEach { (level, item, text) -> println("ROW\t$tab\t$level\t$item\t$text") }
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val targets = LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val originals = HashMap<Int, ByteArray>()
        val read = { id: Int ->
            originals.getOrPut(id) { requireNotNull(library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)) { "missing clientscript $id" } }
        }
        val planned =
            try {
                if (args.firstOrNull() == "dump") return dump(read)
                val pets = args.firstOrNull { it.startsWith("--pets=") }?.substringAfter('=')?.let(::File)
                if (pets == null) plan(read) else plan(read, battlePets(pets), memberPets(pets))
            } finally {
                library.close()
            }
        if (planned.isEmpty()) return println("ALREADY_DONE the Summoning guide has our pets and the trinkets")
        val transaction =
            CacheTransaction(
                targets = targets,
                mutations = planned.map { (id, bytes) ->
                    CacheMutation(
                        SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0, bytes, "clientscript $id: Summoning guide, our pets and the trinkets",
                        expectedCurrentSha1 = CacheItemProbeTool.sha1(originals.getValue(id)),
                    )
                },
            )
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) return println("DRY RUN: pass --apply to write clientscripts ${planned.keys}")
        val applied = transaction.apply(preflight)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
