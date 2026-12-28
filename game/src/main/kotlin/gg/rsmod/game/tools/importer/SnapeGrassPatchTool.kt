package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ObjectDef
import io.netty.buffer.Unpooled
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

/**
 * AUDIT-KEUZES-2612/5 (owner 28-12 "Volg alle 8 adviezen"): snape grass grows in the allotments. OSRS put its stages in the unused
 * states of the table the rev-667 allotments already have (OSRS 8550 against ours), so only those states change: each becomes the
 * local copy of the OSRS stage ([OsrsLocImportTool] batch `snape-grass`, run that first). The local ids are above 65535, so the
 * table is rewritten with the wide opcode 242 (client LocType and server ObjectDef both read it).
 *
 * Usage: no argument = plan, `--apply` = CacheTransaction on both caches. Running it again after the apply is a no-op.
 */
object SnapeGrassPatchTool {
    /** Falador, Catherby, Ardougne and Morytania (two each) and the two of Hosidius: every allotment of farming/data/Patch.kt. */
    val PATCHES = (8550..8557) + listOf(69091, 69092)
    private const val OSRS_ALLOTMENT = 8550
    private const val LOC_INDEX = 16

    /** The states of the OSRS allotment that show one of [stages] (OSRS loc ids), as state -> OSRS loc. */
    fun states(osrs: IntArray, stages: Set<Int>): Map<Int, Int> = osrs.indices.filter { osrs[it] in stages }.associateWith { osrs[it] }

    /** [bytes] with its opcode 77 / 92 multiloc table replaced by a wide one (242) over [table] (last entry = the fallback). */
    fun withTable(id: Int, bytes: ByteArray, table: IntArray): ByteArray {
        val def = def(id, bytes)
        val old = def.transforms!!
        val at = (0..bytes.size - 8).filter { i ->
            val op = bytes[i].toInt() and 255
            (op == 77 || op == 92) && u16(bytes, i + 1) == (def.varbit and 0xFFFF) && u16(bytes, i + 3) == (def.varp and 0xFFFF) &&
                (bytes[i + if (op == 92) 7 else 5].toInt() and 255) == old.size - 2
        }
        check(at.size == 1) { "loc $id: ${at.size} multiloc tables" }
        val start = at[0]
        val end = start + (if (bytes[start].toInt() and 255 == 92) 8 else 6) + (old.size - 1) * 2
        val out = ByteArrayOutputStream()
        out.write(bytes, 0, start)
        DataOutputStream(out).run {
            writeByte(242)
            writeShort(def.varbit)
            writeShort(def.varp)
            writeInt(table.last())
            writeByte(table.size - 2)
            table.dropLast(1).forEach { writeInt(it) }
        }
        out.write(bytes, end, bytes.size - end)
        return out.toByteArray()
    }

    private fun u16(b: ByteArray, at: Int) = ((b[at].toInt() and 255) shl 8) or (b[at + 1].toInt() and 255)

    private fun def(id: Int, bytes: ByteArray) = ObjectDef(id).also { it.decode(Unpooled.wrappedBuffer(bytes)) }

    @JvmStatic
    fun main(args: Array<String>) {
        val stages = OsrsLocImportTool.BATCHES.getValue("snape-grass").toSet()
        val local =
            OsrsFxImportTool.existingFx(File(OsrsItemImportTool.ASSET_MAP)).filterKeys { it.startsWith("osrs_loc_loc:") }
                .mapKeys { it.key.substringAfter(':').toInt() }.filterKeys { it in stages }
        check(local.keys == stages) { "run OsrsLocImportTool snape-grass --apply first; missing ${stages - local.keys}" }
        val osrs =
            ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { modern ->
                val table = ModernObjectDef.decode(OSRS_ALLOTMENT, modern.files(ModernCacheReader.INDEX_CONFIG, 6).getValue(OSRS_ALLOTMENT)).transforms
                table!!.toList().toIntArray()
            }
        val states = states(osrs, stages)
        check(states.values.toSet() == stages) { "OSRS allotment does not show ${stages - states.values.toSet()}" }
        println("STATES $states")

        val libraries = OsrsItemImportTool.TARGETS.map { CacheLibrary(it) }
        val mutations = mutableListOf<CacheMutation>()
        try {
            for (id in PATCHES) {
                val bytes = libraries[0].data(LOC_INDEX, id ushr 8, id and 255) ?: error("loc $id absent")
                libraries.drop(1).forEach { check(it.data(LOC_INDEX, id ushr 8, id and 255)?.contentEquals(bytes) == true) { "loc $id differs between the two caches; refusing" } }
                val before = def(id, bytes)
                val table = before.transforms!!.toIntArray()
                val weeded = table[4]
                if (states.all { (state, stage) -> table[state] == local[stage] }) {
                    println("ALREADY loc $id grows snape grass")
                    continue
                }
                states.forEach { (state, stage) ->
                    check(table[state] == weeded || table[state] == 8576) { "loc $id state $state is in use (${table[state]})" }
                    table[state] = local.getValue(stage)
                }
                val changed = withTable(id, bytes, table)
                val after = def(id, changed)
                check(after.varbit == before.varbit && after.varp == before.varp && after.transforms!!.toList() == table.toList()) { "loc $id re-decode mismatch" }
                check(after.width == before.width && after.length == before.length && after.name == before.name && after.options.contentEquals(before.options)) { "loc $id lost a field" }
                mutations += CacheMutation(LOC_INDEX, id ushr 8, id and 255, changed, "loc $id: snape grass in ${states.size} states", CacheItemProbeTool.sha1(bytes))
                println("INTENDED loc $id varbit=${after.varbit} states=${states.size}")
            }
            if (mutations.isEmpty()) return println("ALREADY every allotment grows snape grass - nothing to do")
            val tx = CacheTransaction(OsrsItemImportTool.TARGETS, mutations)
            val preflight = tx.preflight()
            val blocking = tx.blockingErrors(preflight)
            blocking.forEach { println("BLOCKING: $it") }
            if ("--apply" !in args) return println("PLAN_ONLY transaction=${tx.id} mutations=${mutations.size} (nothing written)")
            check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
            val result = tx.apply(preflight)
            println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
            val verify = tx.verify()
            verify.forEach { println("VERIFY_ERROR: $it") }
            if (verify.isNotEmpty()) { tx.rollback(); error("verify failed and rolled back; journal ${tx.journalDir}") }
            println("VERIFY_OK both targets hold intended bytes (journal ${tx.journalDir})")
        } finally {
            libraries.forEach { it.close() }
        }
    }
}
