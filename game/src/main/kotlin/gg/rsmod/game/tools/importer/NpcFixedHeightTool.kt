package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * BALANCE-ELEMENTAL-BALK (owner 2027-01-01: "balance elemental hp bar is veel te laag ij de voeten"): the Balance Elemental (npcs 8281-8283 and
 * 8546) has a fixed height of 350 in its definition (NPCType opcode 123), its model is over four times as tall. Without that opcode the client
 * takes the height of the model, as for every other npc. Usage: `NpcFixedHeightTool [--apply]`, both caches, one transaction.
 */
object NpcFixedHeightTool {
    val NPCS = listOf(8281, 8282, 8283, 8546)

    /** Opcode 123 with 350, and the opcode 134 behind it that proves it is no payload. */
    private val FIXED = byteArrayOf(123, 1, 94)
    private val NEXT = 134.toByte()

    fun withoutFixedHeight(current: ByteArray): ByteArray {
        val at = (0..current.size - 4).filter { i -> FIXED.indices.all { current[i + it] == FIXED[it] } && current[i + 3] == NEXT }
        if (at.isEmpty()) return current
        val start = at.single()
        return current.copyOfRange(0, start) + current.copyOfRange(start + FIXED.size, current.size)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                NPCS.mapNotNull { npc ->
                    val current = library.data(OsrsNpcImportTool.INDEX_NPC, npc ushr 7, npc and 0x7F) ?: error("npc $npc missing")
                    val updated = withoutFixedHeight(current)
                    println("NPC $npc bytes ${current.size} -> ${updated.size}")
                    if (updated.size == current.size) null
                    else CacheMutation(OsrsNpcImportTool.INDEX_NPC, npc ushr 7, npc and 0x7F, updated, "npc $npc takes the height of its model", CacheItemProbeTool.sha1(current))
                }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) return println("DRY_RUN mutations=${mutations.size}")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} VERIFY_OK")
    }
}
