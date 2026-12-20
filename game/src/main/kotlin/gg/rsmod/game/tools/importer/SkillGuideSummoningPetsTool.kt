package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.tools.importer.ClientScriptEditor.Ins
import java.io.File

/**
 * SKILLGIDS-PETS-SUMMONING-1912 (owner 19-12 ~20:00: 'veel osrs geimporteerde pets hangen niet in de skillgids onder summoning').
 * The Summoning guide (skill 24, the 667 guide: OSRS has no Summoning) has a 'Pets' tab with only the 667 pets. This adds one row per
 * OSRS pet of data/cfg/pets/pets.tsv (the first variant: its item is the icon), at level 1 (an OSRS pet needs no Summoning level),
 * alphabetical, in front of the 667 rows (the tab is sorted on level). A pet the tab already shows under the same name (TzRek Jad) is
 * skipped. Same row shape as SkillGuideOsrsTool: level, icon, name, level-up text, return.
 */
object SkillGuideSummoningPetsTool {
    const val SUMMONING = 24
    const val PETS_TAB = "Pets"
    const val LEVEL = 1

    data class Pet(val name: String, val item: Int)

    fun key(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

    /** pets.tsv: pet, variant, item, npc, osrs_item, osrs_npc; one pet per first row, the variant name ('Gull (pet)' -> 'Gull'). */
    fun loadPets(file: File = File(RspsPaths.data("cfg/pets/pets.tsv"))): List<Pet> {
        val seen = LinkedHashMap<String, Pet>()
        file.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            val p = line.split('\t')
            if (p[0] !in seen) seen[p[0]] = Pet(p[1].trim(), p[2].toInt())
        }
        return seen.values.toList()
    }

    /** The row script and the 'Pets' tab number of the Summoning guide. */
    fun petsTab(read: (Int) -> ByteArray): Pair<Int, Int> {
        val tabScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.TAB_SCRIPT_SWITCH)).getValue(SUMMONING)
        val rowScript = SkillGuideOsrsTool.gosubs(read(SkillGuideOsrsTool.ROW_SCRIPT_SWITCH)).getValue(SUMMONING)
        val names = SkillGuideOsrsTool.tabNames(ClientScriptEditor.decode(read(tabScript)))
        val tab = requireNotNull(names.entries.singleOrNull { it.value == PETS_TAB }?.key) { "Summoning guide has no '$PETS_TAB' tab: $names" }
        return rowScript to tab
    }

    /** (level, icon, name) of every row of [tab] in row script [data], in list order. */
    fun rows(data: ByteArray, tab: Int): List<Triple<Int, Int, String>> {
        val s = ClientScriptEditor.decode(data)
        val rt = requireNotNull(SkillGuideOsrsTool.rowTable(s, tab)) { "tab $tab has no row switch" }
        return s.switchTables()[rt].sortedBy { it.first }.map { (_, t) ->
            val i = s.indexOf(t)
            Triple(s.code[i].int, s.code[i + 1].int, s.code[i + 2].string ?: "")
        }
    }

    /** The patched row script, or null when every pet is already in the tab. */
    fun patch(data: ByteArray, tab: Int, pets: List<Pet>, log: (String) -> Unit = ::println): ByteArray? {
        val script = ClientScriptEditor.decode(data)
        val rt = requireNotNull(SkillGuideOsrsTool.rowTable(script, tab)) { "tab $tab has no row switch" }
        val cases = script.switchTables()[rt]
        val order = cases.sortedBy { it.first }.map { it.second }.toMutableList()
        val present = order.map { key(script.code[script.indexOf(it) + 2].string ?: "") }.toSet()
        val presentIcons = order.map { script.code[script.indexOf(it) + 1].int }.toSet()
        val add = pets.filter { key(it.name) !in present && it.item !in presentIcons }.sortedBy { it.name.lowercase() }
        pets.filterNot { it in add }.forEach { log("al in de gids: ${it.name} (${it.item})") }
        if (add.isEmpty()) return null
        var at = order.indexOfLast { SkillGuideOsrsTool.rowLevel(script, it) <= LEVEL } + 1
        for (pet in add) {
            val block = listOf(
                Ins(ClientScriptEditor.PUSH_CONSTANT_INT, LEVEL),
                Ins(ClientScriptEditor.PUSH_CONSTANT_INT, pet.item),
                Ins(ClientScriptEditor.STRING_CONSTANT, string = pet.name),
                Ins(ClientScriptEditor.STRING_CONSTANT, string = "You can now keep: <col=000080>${pet.name}</col>"),
                Ins(ClientScriptEditor.RETURN, 0),
            )
            script.code.addAll(block)
            order.add(at++, block.first())
        }
        cases.clear()
        order.forEachIndexed { i, t -> cases += i to t }
        log("Summoning 'Pets': ${add.size} OSRS pets erbij, ${order.size} rijen")
        return script.encode()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = args.firstOrNull { it.startsWith("--targets=") }?.substringAfter('=')?.split(';') ?: LootKeyInterfaceImportTool.TARGETS
        val library = CacheLibrary(targets[0])
        val originals = HashMap<Int, ByteArray>()
        val read = { id: Int ->
            originals.getOrPut(id) { requireNotNull(library.data(SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, id, 0)) { "missing clientscript $id" } }
        }
        val (rowScript, tab) = petsTab(read)
        val patched =
            try {
                patch(read(rowScript), tab, loadPets())
            } finally {
                library.close()
            }
        if (patched == null) {
            println("ALREADY_DONE every OSRS pet is in the Summoning guide")
            return
        }
        val mutation = CacheMutation(
            SkillGuideOsrsTool.CLIENTSCRIPT_INDEX, rowScript, 0, patched,
            "clientscript $rowScript: OSRS pets in the Summoning guide 'Pets' tab (SKILLGIDS-PETS-SUMMONING-1912)",
            expectedCurrentSha1 = CacheItemProbeTool.sha1(originals.getValue(rowScript)),
        )
        val transaction = CacheTransaction(targets = targets, mutations = listOf(mutation))
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write clientscript $rowScript")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
