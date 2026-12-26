package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * TIERS-2612 (owner 2026-12-26: "wij moeten 2 soorten caskets hebben VOTE CASKETS ...", "custom mystery packs custom caskets"): the caskets
 * of a vote and of the website store. Items 2744, 2746 and 2748 are three of the twenty-odd unused 2011 "Casket (hard)" copies (nothing
 * gives, needs or reads them); they keep their model and "Open" and become stackable, the two store ones in their own colours. No new id,
 * so nothing shifts.
 *
 * Usage: `VoteCasketTool` (plan, writes nothing) or `VoteCasketTool --apply`, both caches through one [CacheTransaction].
 */
object VoteCasketTool {
    class Casket(
        val item: Int,
        val name: String,
        /** Model colour -> new colour (hue 0-63, saturation 0-7, light 0-127 packed as the cache does). */
        val colours: Map<Int, Int> = emptyMap(),
    )

    private const val WOOD = 7062
    private const val LOCK = 13248
    private const val BANDS = 43059

    private fun colour(
        hue: Int,
        saturation: Int,
        light: Int,
    ) = (hue shl 10) or (saturation shl 7) or light

    val VOTE = Casket(2748, "Vote casket")
    val MYSTERY = Casket(2746, "Mystery casket", mapOf(WOOD to colour(39, 5, 26), BANDS to colour(7, 6, 62), LOCK to colour(7, 6, 84)))
    val ROYAL = Casket(2744, "Royal casket", mapOf(WOOD to colour(49, 5, 24), BANDS to colour(7, 6, 66), LOCK to colour(0, 6, 50)))
    val CASKETS = listOf(VOTE, MYSTERY, ROYAL)

    const val OLD_NAME = "Casket (hard)"
    private const val INDEX_ITEMS = 19
    private const val STACKABLE_OPCODE = 11
    private const val RECOLOUR_OPCODE = 40

    /** The new definition; the opcodes of an item have no order, so the bare "stackable" opcode and the colours go in front. */
    fun edit(
        source: ByteArray,
        casket: Casket,
    ): ByteArray {
        val named = ItemDefCodec.cloneWithOverrides(source, mapOf(2 to casket.name), removedOpcodes = setOf(STACKABLE_OPCODE, RECOLOUR_OPCODE))
        val front = java.io.ByteArrayOutputStream()
        front.write(STACKABLE_OPCODE)
        if (casket.colours.isNotEmpty()) {
            front.write(RECOLOUR_OPCODE)
            front.write(casket.colours.size)
            casket.colours.forEach { (from, to) -> listOf(from ushr 8, from, to ushr 8, to).forEach(front::write) }
        }
        return front.toByteArray() + named
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val gameCache = RspsPaths.data("cache")
        val library = CacheLibrary(gameCache)
        val sources =
            try {
                CASKETS.associateWith { library.data(INDEX_ITEMS, it.item ushr 8, it.item and 0xFF) ?: error("item ${it.item} missing") }
            } finally {
                library.close()
            }
        val mutations =
            sources.mapNotNull { (casket, source) ->
                val name = ItemDefCodec.readName(source)
                check(name == OLD_NAME || name == casket.name) { "item ${casket.item} is '$name', not the unused '$OLD_NAME'" }
                val edited = edit(source, casket)
                if (edited.contentEquals(source)) return@mapNotNull null
                println("ITEM ${casket.item} $name -> ${ItemDefCodec.readName(edited)}: ${ItemDefCodec.describeOpcodes(edited).joinToString(" ")}")
                CacheMutation(INDEX_ITEMS, casket.item ushr 8, casket.item and 0xFF, edited, "item ${casket.item}: ${casket.name}, stackable", CacheItemProbeTool.sha1(source))
            }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO the caskets are in the cache")
            return
        }
        val tx = CacheTransaction(listOf(gameCache, RspsPaths.root("file-server/cache")), mutations)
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
