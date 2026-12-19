package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * SETTINGS-KEYBIND-DROPDOWN-1812 (owner 18-12, photo: Settings > Controls, the keybind list): the dropdown's scrollbar sat at x 0 of the
 * panel, over the option texts. Rewrites only the dropdown clientscript ([AllSettingsData.DROPDOWN_SCRIPT]) with the current
 * [AllSettingsInterfaceImportTool.dropdownScript], which places the scrollbar at the panel's right edge as OSRS does. The rest of the
 * All Settings window stays as it is in the cache.
 *
 * Applied transactionally to both caches; `--apply` writes, without it only the preflight.
 */
object AllSettingsDropdownScriptTool {
    const val INDEX_SCRIPTS = 12

    @JvmStatic
    fun main(args: Array<String>) {
        val id = AllSettingsData.DROPDOWN_SCRIPT
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val current =
            try {
                requireNotNull(library.data(INDEX_SCRIPTS, id, 0)) { "Missing clientscript $id (All Settings not imported)" }
            } finally {
                library.close()
            }
        val wanted = AllSettingsInterfaceImportTool.dropdownScript()
        if (wanted.contentEquals(current)) {
            println("NOTHING TO DO")
            return
        }
        val mutation =
            CacheMutation(
                INDEX_SCRIPTS, id, 0, wanted, "clientscript $id: All Settings dropdown scrollbar at the right edge",
                expectedCurrentSha1 = CacheItemProbeTool.sha1(current),
            )
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = listOf(mutation))
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) {
            println("DRY RUN: pass --apply to write clientscript $id")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
