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
 *  - SPELER-20261226-9 "missen wij onze custom pets goblin pet sheep en barrows": our own pets ([ownPets]) open the 'Pets' tab.
 *
 * Verbs: `dump` prints every tab and row; no verb plans, `--apply` writes (CacheTransaction, both caches); `--pets=<map>` = another data/cfg/pets. A second run changes nothing.
 */
object SkillGuideSummoningTool {
    const val SUMMONING = 24
    const val OTHER = "Other"
    const val TRINKETS_TAB = "Trinkets"
    private const val PUSH = ClientScriptEditor.PUSH_CONSTANT_INT
    private const val STR = ClientScriptEditor.STRING_CONSTANT

    /** An icon and the row's two lines: the name and what it does. */
    data class Entry(val item: Int, val name: String, val line: String) {
        val text get() = "$name<br>$line"
    }

    /** One line of the guide holds about 40 letters. The slots are those of BurdenTrinkets.Tier (SkillGuideTrinketRowsTests in plugins compares them). */
    val TRINKETS =
        listOf(
            Entry(24232, "Kalphite burden trinket", "Bind it to your pet: it carries 6 items"),
            Entry(24233, "Bull ant burden trinket", "Bind it to your pet: it carries 7 items"),
            Entry(24234, "Terrorbird burden trinket", "Bind it to your pet: it carries 10 items"),
            Entry(24235, "Tortoise burden trinket", "Bind it to your pet: it carries 14 items"),
            Entry(24236, "Pack yak burden trinket", "Bind it to your pet: it carries 20 items"),
            Entry(23824, "Trinket of undead", "Summons a thrall that fights for you"),
            Entry(24972, "Trinket of vengeance", "Casts Vengeance, no level or runes"),
            Entry(23823, "Trinket of avarice", "Picks up your loot, noted if you like"),
            Entry(23822, "Trinket of fairies", "Fairy rings, spirit trees, leprechauns"),
            Entry(25012, "Trinket of fortuity", "Charged: +100% drop rate at bosses"),
            Entry(24974, "Trinket of advanced weaponry", "Open it for 1 of 8 corrupted weapons"),
        )

    /** The pets of 78 Member (Membership.MEMBER_PETS). */
    val MEMBER_PETS = setOf("Pet goblin", "Pet sheep")

    /** Our own pets, item of pets_667.tsv: the fighting pets of pet_access.tsv in that order, then the two of 78 Member. */
    fun ownPets(root: File = File(RspsPaths.data("cfg/pets"))): List<Entry> {
        fun rows(name: String) = File(root, name).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t').map(String::trim) }
        val items = rows("pets_667.tsv").associate { it[0] to it[1].toInt() }
        val fighting = rows("pet_access.tsv").map { (name, access) ->
            val line = when (access) {
                "LEGENDARY" -> "Fighting pet of 78 Legendary"
                "MEMBER" -> "Fighting pet of 78 Member"
                else -> "Fighting pet"
            }
            Entry(items.getValue(name), name, line)
        }
        return fighting + MEMBER_PETS.map { Entry(items.getValue(it), it, "Pet of 78 Member") }
    }

    private fun block(entry: Entry) =
        listOf(Ins(PUSH, 1), Ins(PUSH, entry.item), Ins(STR, string = entry.text), Ins(STR, string = ""), Ins(ClientScriptEditor.RETURN, 0))

    /** The row script: [tab] holds only [entries]. */
    fun replaceRows(script: ClientScriptEditor, tab: Int, entries: List<Entry>) = setRows(script, tab, entries, emptyList())

    /** The row script: [entries] come first in [tab], a row that already shows one of those items goes. */
    fun putInFront(script: ClientScriptEditor, tab: Int, entries: List<Entry>) {
        val items = entries.map { it.item }.toSet()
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

    fun plan(read: (Int) -> ByteArray, pets: List<Entry> = ownPets()): Map<Int, ByteArray> {
        val out = LinkedHashMap<Int, ByteArray>()
        val tabScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(SUMMONING)
        val rowScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(SUMMONING)
        val names = SkillGuideOverviewTool.tabNames(read, SUMMONING)
        val petsTab = names.indexOf(SkillGuideSummoningPetsTool.PETS_TAB)
        val trinketTab = names.indexOfFirst { it == OTHER || it == TRINKETS_TAB }
        check(petsTab >= 0 && trinketTab >= 0) { "Summoning guide tabs: $names" }
        if (names[trinketTab] == OTHER) {
            val script = ClientScriptEditor.decode(read(tabScript))
            val old = script.code.single { it.opcode == STR && it.string == OTHER }
            val new = Ins(STR, string = TRINKETS_TAB)
            script.retarget(old, new)
            script.code[script.indexOf(old)] = new
            out[tabScript] = script.encode()
        }
        val texts = { tab: Int -> rows(read(rowScript), tab).map { it.second to it.third } }
        val wanted = { entries: List<Entry> -> entries.map { it.item to it.text } }
        if (texts(trinketTab) != wanted(TRINKETS) || texts(petsTab).take(pets.size) != wanted(pets)) {
            val script = ClientScriptEditor.decode(read(rowScript))
            replaceRows(script, trinketTab, TRINKETS)
            putInFront(script, petsTab, pets)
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
                if (pets == null) plan(read) else plan(read, ownPets(pets))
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
