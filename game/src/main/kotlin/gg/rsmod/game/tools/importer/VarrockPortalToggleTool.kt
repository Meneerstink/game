package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream

/**
 * SPELER-20261220-7 (owner 20-12: the POH Varrock Portal has no Grand Exchange option). OSRS Wiki 'Varrock Portal': the portal
 * has a right-click "Toggle" that switches its destination (and the Varrock Teleport's) between Varrock Square and the Grand
 * Exchange once the medium Varrock Diary is done. The rev-667 marble Varrock portal (loc 13629, PohObjectOptionTool left only
 * "Enter") gets op 2 "Toggle" (LocType opcode 31); the server binds option 2 (player_house.plugin.kts -> PohPortals.toggleVarrock).
 *
 * Usage (zetlive klaar-regel 'cache: VarrockPortalToggleTool'): no argument = plan, `--apply` = CacheTransaction on both caches.
 * Running it again after the apply is a no-op (the option is already there).
 */
object VarrockPortalToggleTool {
    const val LOC_INDEX = 16
    const val LOC_ID = 13629
    const val OPTION = "Toggle"

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = args.any { it == "--apply" || it == "apply" }
        val group = LOC_ID ushr 8
        val file = LOC_ID and 0xFF
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        val current =
            try {
                library.data(LOC_INDEX, group, file) ?: error("loc $LOC_ID absent from ${FeroxImportTool.GAME_CACHE}")
            } finally {
                library.close()
            }
        val currentSha1 = CacheItemProbeTool.sha1(current)
        val before = Rev667LocType.decode(LOC_ID, current)
        println("CURRENT bytes=${current.size} sha1=$currentSha1 name='${before.name}' options=${before.options.toList()}")
        if (before.options[1] == OPTION) {
            println("ALREADY loc $LOC_ID has op2 '$OPTION' - nothing to do")
            return
        }
        check(before.options[0] == "Enter" && before.options[1] == null) { "loc $LOC_ID options ${before.options.toList()} - expected [Enter, null, ...]; refusing" }
        check(current.last() == 0.toByte()) { "loc $LOC_ID does not end with the opcode-0 terminator" }
        val updated =
            ByteArrayOutputStream().use { out ->
                out.write(current, 0, current.size - 1)
                out.write(31)
                OPTION.forEach { out.write(it.code) }
                out.write(0)
                out.write(0)
                out.toByteArray()
            }
        val after = Rev667LocType.decode(LOC_ID, updated)
        check(after.options.toList() == listOf("Enter", OPTION, null, null, null) && after.allModels == before.allModels && after.name == before.name) {
            "re-decode mismatch: ${after.options.toList()}"
        }
        println("INTENDED bytes=${updated.size} sha1=${CacheItemProbeTool.sha1(updated)} options=${after.options.toList()}")
        val mutation = CacheMutation(LOC_INDEX, group, file, updated, "POH Varrock portal loc $LOC_ID + op2 '$OPTION' (SPELER-20261220-7)", currentSha1)
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), listOf(mutation))
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) {
            println("PLAN_ONLY transaction=${tx.id} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
    }
}
