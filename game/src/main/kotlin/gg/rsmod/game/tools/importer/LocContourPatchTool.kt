package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * Adds rev-667 loc opcode 21 (contoured ground: the model follows the ground under it) to an existing loc type, on its SAME id,
 * in both caches through [CacheTransaction]. BREACHES-VOLLEDIG/08 (owner 03-12 21:09 + 21:15 "de rode cirkel verdwijnt overal
 * voor de helft"): the Breach loc 62747 (model 3993) is a flat disc; on ground that is not level, half of it sinks under the
 * terrain in the 667 depth-buffered client (OSRS draws locs after the ground with its painter's order, so a flat disc stays whole).
 *
 * The caller checks the loc's opcode list first (tools/cache667 locops): the tool refuses a definition that does not end with the
 * 0 terminator; [CacheTransaction] refuses bytes other than the ones read here (expected sha1).
 *
 * Usage: java with the installDist jars (game/build/install/game/lib) on the class path, main class
 * gg.rsmod.game.tools.importer.LocContourPatchTool, arguments `<locId>... [--apply]`.
 */
object LocContourPatchTool {
    private const val CONTOURED_GROUND = 21

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val ids = args.filter { it != "--apply" }.map { it.toInt() }
        require(ids.isNotEmpty()) { "Usage: LocContourPatchTool <locId>... [--apply]" }
        val lib = CacheLibrary(FeroxImportTool.GAME_CACHE)
        val mutations =
            try {
                ids.map { id ->
                    val current = lib.data(FeroxImportTool.LOC_INDEX, id ushr 8, id and 0xFF) ?: error("loc $id missing")
                    check(current.isNotEmpty() && current.last() == 0.toByte()) { "loc $id does not end with the 0 terminator" }
                    val patched = current.copyOf(current.size + 1)
                    patched[current.size - 1] = CONTOURED_GROUND.toByte()
                    patched[current.size] = 0
                    println("LOC $id: ${current.size} -> ${patched.size} bytes (+ opcode $CONTOURED_GROUND contoured ground)")
                    CacheMutation(FeroxImportTool.LOC_INDEX, id ushr 8, id and 0xFF, patched, "loc $id + opcode 21 contoured ground", expectedCurrentSha1 = CacheItemProbeTool.sha1(current))
                }
            } finally {
                lib.close()
            }
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        println("PREFLIGHT transaction=${tx.id} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) {
            println("DRY_RUN transaction=${tx.id} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK")
    }
}
