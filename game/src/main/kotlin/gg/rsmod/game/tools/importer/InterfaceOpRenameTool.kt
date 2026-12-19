package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * NPC-CONTACT-POPPETJES-1812: renames the FIRST right-click op of an existing rev-667 interface component, e.g. NPC Contact (429)
 * where the server reuses Advisor Ghrim's, Murphy's and Cyrisus'/Larry's places for Krystilia, the Dark mage and Watson but the
 * mouse-over text still named the old contact. Same byte handling as [InterfaceOpAddTool]: the op list (`<count> <op1>\0 ...`) is
 * found once in the component, only op 1 is replaced, the result must decode to the same list with the new first op; both caches
 * in one [CacheTransaction] pinned on the current bytes (journal + CacheRollbackTool).
 *
 * Usage: `InterfaceOpRenameTool [npc-contact] [<interface>:<component>=<op text> ...] [--apply]` (without --apply only the preflight;
 * zetlive: 'cache: InterfaceOpRenameTool npc-contact').
 */
object InterfaceOpRenameTool {
    private const val INTERFACE_INDEX = 3

    /** NPC Contact: head + name box of the three reused places. */
    val NPC_CONTACT = listOf("429:12=Krystilia", "429:40=Krystilia", "429:30=Dark mage", "429:47=Dark mage", "429:31=Watson", "429:49=Watson")

    /** [current] with its first op replaced by [text]; the other ops and every other byte stay. */
    fun rename(current: ByteArray, text: String): ByteArray {
        val ops = InterfaceHookProbeTool.componentOps(current)
        check(ops.isNotEmpty() && ops.size < 15 && ops.none { it == null }) { "ops=$ops: only a plain non-empty op list is supported" }
        val oldSection = byteArrayOf(ops.size.toByte()) + ops.joinToString("") { "$it\u0000" }.toByteArray(Charsets.ISO_8859_1)
        val newOps = listOf(text) + ops.drop(1)
        val newSection = byteArrayOf(ops.size.toByte()) + newOps.joinToString("") { "$it\u0000" }.toByteArray(Charsets.ISO_8859_1)
        val hits = (0..current.size - oldSection.size).filter { i -> oldSection.indices.all { current[i + it] == oldSection[it] } }
        check(hits.size == 1) { "op list found ${hits.size} times" }
        val at = hits[0]
        val next = current.copyOfRange(0, at) + newSection + current.copyOfRange(at + oldSection.size, current.size)
        check(InterfaceHookProbeTool.componentOps(next) == newOps) { "decodes to ${InterfaceHookProbeTool.componentOps(next)} after the edit" }
        return next
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val jobs = args.filter { it != "--apply" }.flatMap { if (it == "npc-contact") NPC_CONTACT else listOf(it) }
        require(jobs.isNotEmpty()) { "nothing to rename" }
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        val mutations = ArrayList<CacheMutation>()
        try {
            for (job in jobs) {
                val (key, text) = job.split('=', limit = 2)
                val (inter, comp) = key.split(':').map { it.toInt() }
                val current = library.data(INTERFACE_INDEX, inter, comp) ?: error("component $inter:$comp missing")
                val ops = InterfaceHookProbeTool.componentOps(current)
                if (ops.firstOrNull() == text) { println("SKIP $inter:$comp op 1 is already '$text'"); continue }
                val next = rename(current, text)
                println("COMPONENT $inter:$comp ops=$ops -> ${InterfaceHookProbeTool.componentOps(next)}")
                mutations += CacheMutation(INTERFACE_INDEX, inter, comp, next, "if $inter:$comp op 1 '$text' (InterfaceOpRenameTool)", CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) { println("NOTHING TO DO"); return }
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        println("PREFLIGHT transaction=${tx.id} mutations=${mutations.size} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) { println("DRY RUN: pass --apply to write"); return }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK transaction=${tx.id}")
    }
}
