package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * HERCONTROLE-COX 08 (nachtrun 01-12): the 667 client puts a component's `opbase` behind every option ("Withdraw-1 <item>")
 * (MiniMenu: op + MINISEPARATOR + opBase) and never the name of the item drawn in it. OSRS item grids set it from CS2
 * (`cc_setopbase("<col=ff9040>" + oc_name(obj))`). Server-side windows that draw items with setComponentItem (CoX storage
 * units 271/550, ...) had no way to set it - this adds ONE clientscript:
 *
 * [SCRIPT] (int component, string opbase): IF_SETOPBASE on that component. The options themselves stay as they are.
 *
 * Dry run: `OpBaseScriptImportTool`; write: `--apply` (CacheTransaction, both caches, journal).
 */
object OpBaseScriptImportTool {
    const val SCRIPT = 5442

    private const val RETURN = 21
    private const val PUSH_INT_LOCAL = 33
    private const val PUSH_STRING_LOCAL = 35
    private const val IF_SETOPBASE = 2305
    private const val INDEX_CLIENTSCRIPTS = 12

    /** The script bytes (same encoder layout as [HouseViewerInterfaceImportTool]'s scripts). */
    fun script(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun u16(v: Int) {
            out.write(v ushr 8 and 0xFF)
            out.write(v and 0xFF)
        }
        fun i32(v: Int) {
            u16(v ushr 16)
            u16(v and 0xFFFF)
        }
        out.write(0) // no name
        val ops = listOf(PUSH_STRING_LOCAL to 0, PUSH_INT_LOCAL to 0, IF_SETOPBASE to 0, RETURN to 0)
        for ((opcode, operand) in ops) {
            u16(opcode)
            if (opcode >= 150 || opcode == RETURN) out.write(operand and 0xFF) else i32(operand)
        }
        i32(ops.size)
        u16(1) // int locals
        u16(1) // string locals
        u16(0) // long locals
        u16(1) // int args
        u16(1) // string args
        u16(0) // long args
        out.write(0) // switch table count
        u16(1) // switch section length
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val check = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            require(check.index(INDEX_CLIENTSCRIPTS).archive(SCRIPT) == null) { "clientscript $SCRIPT already exists" }
        } finally {
            check.close()
        }
        val transaction =
            CacheTransaction(
                targets = OsrsItemImportTool.TARGETS,
                mutations = listOf(CacheMutation(INDEX_CLIENTSCRIPTS, SCRIPT, 0, script(), "clientscript $SCRIPT (if_setopbase)")),
            )
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write clientscript $SCRIPT")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
