package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * TIERS-2612 (owner 2026-12-26 "ja": 800 bank spaces for 78 Member and 78 Legendary, 516 for everyone else, the bank window stays as it is).
 *
 * The 2011 bank is inventory 95 with 516 slots, and four clientscripts know that number:
 *  - inventory 95: size 516 -> 800. The window draws only the slots that hold something, so a smaller bank looks the same as before.
 *  - 1467 (first and last slot of a tab) and 706 (size of a tab): the main tab ends at 516 -> 800.
 *  - 1465 (762:29-32) and 1665 (the same counter beside the equipment screen): "used / total" uses 516 and 438 (= 516 - 78 free-to-play
 *    slots). Both now read the player's own bank size from [SIZE_VARC], which the server sends (Bank.applySize).
 *
 * Every change replaces an instruction of the same length, so all branches stay valid. Plan without arguments, `--apply` writes.
 */
object BankSizeCacheTool {
    const val SIZE_VARC = 1054
    const val OLD_SIZE = 516
    const val NEW_SIZE = 800
    const val INV_ID = 95
    private const val INDEX_CONFIG = 2
    private const val INV_GROUP = 5
    private const val INDEX_SCRIPTS = 12
    private const val PUSH_INT = 0
    private const val PUSH_VARC = 42

    /** (opcode, operand) before and after. */
    data class Change(val old: Pair<Int, Int>, val new: Pair<Int, Int>)

    private val size = Change(PUSH_INT to OLD_SIZE, PUSH_INT to NEW_SIZE)
    private val total = Change(PUSH_INT to OLD_SIZE, PUSH_VARC to SIZE_VARC)

    /** "439, 1, subtract" (= the 438 member slots) becomes "bank size, 78, subtract". */
    private val members = Change(PUSH_INT to 439, PUSH_VARC to SIZE_VARC)
    private val freeSlots = Change(PUSH_INT to 1, PUSH_INT to 78)

    val SCRIPTS: Map<Int, Map<Int, Change>> =
        mapOf(
            706 to mapOf(12 to size),
            1465 to mapOf(34 to total, 47 to total, 66 to members, 67 to freeSlots, 85 to members, 86 to freeSlots),
            1467 to mapOf(26 to size),
            1665 to mapOf(13 to total, 26 to total, 45 to members, 46 to freeSlots, 58 to members, 59 to freeSlots),
        )

    /** The script with its [SCRIPTS] changes; the same bytes when it already has them. */
    fun patch(
        script: Int,
        current: ByteArray,
    ): ByteArray {
        val decoded = ProductionTabClientScriptPatchTool.decode(current)
        val changes = SCRIPTS.getValue(script)
        if (changes.all { (i, c) -> decoded[i].opcode to decoded[i].intOperand == c.new }) return current
        val out = current.copyOf()
        changes.forEach { (i, c) ->
            val at = decoded[i]
            check(at.opcode to at.intOperand == c.old) { "clientscript $script instruction $i is ${at.opcode} ${at.intOperand}, expected ${c.old}" }
            val (opcode, operand) = c.new
            out[at.start] = (opcode ushr 8).toByte()
            out[at.start + 1] = opcode.toByte()
            for (b in 0 until 4) out[at.start + 2 + b] = (operand ushr (24 - 8 * b)).toByte()
        }
        return out
    }

    /** Inventory config: opcode 2 (size, unsigned short), end. */
    fun inventory(size: Int): ByteArray = byteArrayOf(2, (size ushr 8).toByte(), size.toByte(), 0)

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val library = CacheLibrary(LootKeyInterfaceImportTool.TARGETS[0])
        val mutations =
            try {
                val inv = requireNotNull(library.data(INDEX_CONFIG, INV_GROUP, INV_ID)) { "inventory $INV_ID missing" }
                check(inv.contentEquals(inventory(OLD_SIZE)) || inv.contentEquals(inventory(NEW_SIZE))) { "inventory $INV_ID is not the 516-slot bank" }
                val config = CacheMutation(INDEX_CONFIG, INV_GROUP, INV_ID, inventory(NEW_SIZE), "bank inventory $INV_ID: $NEW_SIZE slots", CacheItemProbeTool.sha1(inv))
                SCRIPTS.keys.map { id ->
                    val current = requireNotNull(library.data(INDEX_SCRIPTS, id, 0)) { "clientscript $id missing" }
                    CacheMutation(INDEX_SCRIPTS, id, 0, patch(id, current), "clientscript $id: bank size $NEW_SIZE", CacheItemProbeTool.sha1(current))
                } + config
            } finally {
                library.close()
            }
        val transaction = CacheTransaction(targets = LootKeyInterfaceImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        plan.forEach { println("PREFLIGHT $it") }
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("PLAN_ONLY transaction=${transaction.id} (nothing written)")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
