package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * TIERS-2612 (owner 2026-12-26: "wij moeten 2 soorten caskets hebben VOTE CASKETS ..."): the item a vote gives. Item 2748 is one of the
 * twenty-odd unused 2011 "Casket (hard)" copies (nothing gives, needs or reads it); it keeps its model and "Open" and becomes a
 * stackable "Vote casket". No new id, so nothing shifts.
 *
 * Usage: `VoteCasketTool` (plan, writes nothing) or `VoteCasketTool --apply`, both caches through one [CacheTransaction].
 */
object VoteCasketTool {
    const val ITEM = 2748
    const val OLD_NAME = "Casket (hard)"
    const val NAME = "Vote casket"
    private const val INDEX_ITEMS = 19
    private const val STACKABLE_OPCODE = 11

    /** The new definition; the opcodes of an item have no order, so the bare "stackable" opcode goes in front. */
    fun edit(source: ByteArray): ByteArray {
        val named = ItemDefCodec.cloneWithOverrides(source, mapOf(2 to NAME), removedOpcodes = setOf(STACKABLE_OPCODE))
        return byteArrayOf(STACKABLE_OPCODE.toByte()) + named
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val gameCache = RspsPaths.data("cache")
        val library = CacheLibrary(gameCache)
        val source =
            try {
                library.data(INDEX_ITEMS, ITEM ushr 8, ITEM and 0xFF) ?: error("item $ITEM missing")
            } finally {
                library.close()
            }
        val name = ItemDefCodec.readName(source)
        if (name == NAME) {
            println("NOTHING_TO_DO item $ITEM already is the $NAME")
            return
        }
        check(name == OLD_NAME) { "item $ITEM is '$name', not the unused '$OLD_NAME'" }
        val edited = edit(source)
        println("ITEM $ITEM $name -> ${ItemDefCodec.readName(edited)}: ${ItemDefCodec.describeOpcodes(edited).joinToString(" ")}")
        val mutation = CacheMutation(INDEX_ITEMS, ITEM ushr 8, ITEM and 0xFF, edited, "item $ITEM: $NAME, stackable", CacheItemProbeTool.sha1(source))
        val tx = CacheTransaction(listOf(gameCache, RspsPaths.root("file-server/cache")), listOf(mutation))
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
