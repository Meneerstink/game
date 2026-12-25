package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import io.netty.buffer.Unpooled

/**
 * OSRS-GEBIED-WERKING-2412 (owner 24-12: 'alle skills werken niet ... in de osrs geimporteerde gebieden'): the farming patches of Hosidius
 * (OSRS 27111 flower, 27112 compost bin, 27113 / 27114 allotments, 27115 herb). The map import drops the multiloc table, so they lay there
 * without a name or an option. In OSRS they show the same growth stages as every other patch of their kind, so each becomes a copy of a
 * rev-667 patch of that kind over a varbit of its own: two appended varps, one varbit (as wide as the original) per patch. The server
 * reads the varbit back from the loc (farming/data/Patch.kt, CompostBin.kt), so no id is typed by hand.
 *
 * Usage: no argument = plan, `--apply` = CacheTransaction on both caches. Running it again after the apply is a no-op.
 */
object HosidiusFarmingPatchTool {
    /** Local loc -> the rev-667 patch (Catherby) it copies. */
    val PATCHES = linkedMapOf(69089 to 7848, 69090 to 7837, 69091 to 8552, 69092 to 8553, 69093 to 8151)
    private const val LOC_INDEX = 16
    private const val VARBIT_INDEX = 22

    /** [bytes] of a multiloc over [from] with the varbit changed to [to]: opcode 77 / 92 starts with it (g2), 242 too. */
    fun withVarbit(bytes: ByteArray, from: Int, to: Int): ByteArray {
        val at = (0..bytes.size - 3).filter {
            (bytes[it].toInt() and 255) in intArrayOf(77, 92, 242) && (bytes[it + 1].toInt() and 255) == from ushr 8 && (bytes[it + 2].toInt() and 255) == (from and 255)
        }
        check(at.size == 1) { "varbit $from occurs ${at.size}x in the multiloc" }
        return bytes.copyOf().also { it[at[0] + 1] = (to ushr 8).toByte(); it[at[0] + 2] = to.toByte() }
    }

    /** Config index 22: opcode 1 = varp g2, first bit g1, last bit g1. */
    fun varbit(varp: Int, start: Int, end: Int) = byteArrayOf(1, (varp ushr 8).toByte(), varp.toByte(), start.toByte(), end.toByte(), 0)

    private fun def(id: Int, bytes: ByteArray) = ObjectDef(id).also { it.decode(Unpooled.wrappedBuffer(bytes)) }

    @JvmStatic
    fun main(args: Array<String>) {
        val libraries = OsrsItemImportTool.TARGETS.map { CacheLibrary(it) }
        val mutations = mutableListOf<CacheMutation>()
        try {
            fun loc(id: Int): ByteArray {
                val bytes = libraries[0].data(LOC_INDEX, id ushr 8, id and 255) ?: error("loc $id absent")
                libraries.drop(1).forEach { check(it.data(LOC_INDEX, id ushr 8, id and 255)?.contentEquals(bytes) == true) { "loc $id differs between the two caches; refusing" } }
                return bytes
            }
            val varbits = HashMap<Int, VarbitDef>()
            libraries.forEach { cache ->
                cache.index(VARBIT_INDEX).archiveIds().forEach { group ->
                    val archive = cache.index(VARBIT_INDEX).archive(group)!!
                    archive.fileIds().forEach { file ->
                        val id = (group shl 10) or file
                        archive.file(file)!!.data?.let { bytes -> varbits[id] = VarbitDef(id).also { it.decode(Unpooled.wrappedBuffer(bytes)) } }
                    }
                }
            }
            var varp = maxOf(libraries.maxOf { it.index(2).archive(16)!!.fileIds().maxOrNull() ?: -1 }, varbits.values.maxOf { it.varp }) + 1
            check(varp + 1 < 10000) { "no append-only varp below 10000" }
            var varbit = varbits.keys.maxOrNull()!! + 1
            val done = PATCHES.keys.filter { def(it, loc(it)).transforms != null }
            if (done.size == PATCHES.size) return println("ALREADY the patches of Hosidius are multilocs - nothing to do")
            check(done.isEmpty()) { "only $done are multilocs; refusing" }

            var bit = 0
            mutations += CacheMutation(2, 16, varp, byteArrayOf(0), "Hosidius farming varp $varp")
            for ((id, source) in PATCHES) {
                val current = loc(id)
                val old = def(id, current)
                val patch = def(source, loc(source))
                check(patch.varbit > 0 && patch.transforms != null) { "loc $source is no multiloc over a varbit" }
                check(old.width == patch.width && old.length == patch.length) { "loc $id is ${old.width}x${old.length}, $source is ${patch.width}x${patch.length}" }
                val native = varbits.getValue(patch.varbit)
                val bits = native.endBit - native.startBit + 1
                if (bit + bits > 31) {
                    varp++
                    bit = 0
                    mutations += CacheMutation(2, 16, varp, byteArrayOf(0), "Hosidius farming varp $varp")
                }
                val bytes = withVarbit(loc(source), patch.varbit, varbit)
                val after = def(id, bytes)
                check(after.varbit == varbit && after.transforms!!.toList() == patch.transforms!!.toList()) { "loc $id re-decode mismatch" }
                libraries.forEach { check(it.data(VARBIT_INDEX, varbit ushr 10, varbit and 1023) == null) { "varbit $varbit already exists; refusing" } }
                mutations += CacheMutation(VARBIT_INDEX, varbit ushr 10, varbit and 1023, varbit(varp, bit, bit + bits - 1), "Hosidius farming varbit $varbit")
                mutations += CacheMutation(LOC_INDEX, id ushr 8, id and 255, bytes, "loc $id = patch $source over varbit $varbit", CacheItemProbeTool.sha1(current))
                println("INTENDED loc $id <- $source varbit=$varbit varp=$varp bits=$bit..${bit + bits - 1} states=${patch.transforms!!.size}")
                varbit++
                bit += bits
            }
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
