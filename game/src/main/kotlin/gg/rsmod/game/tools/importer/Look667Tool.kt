package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * UITERLIJK-667 (owner 28-12-2026, "alleen de uiterlijken"): gives imported OSRS items and npcs the look of their rev-667 counterpart and
 * keeps everything else of them (name, options, params, level, size in tiles, footstep sounds ...). The tables hold his approved choices:
 *  - `data/cfg/look667/items.tsv`: item, name, source item, source name, own model ids (`opcode=model`), colours
 *  - `data/cfg/look667/npcs.tsv`: npc, name, source npc, source name, scale (width,height in 1/128 or `-` = the source's own), colours
 *  - `data/cfg/look667/names.tsv`: item, old name, new name (cache name; items.yml carries the same name)
 * Colours: `bron` = the source's own recolour table, `-` = none, else `from>to from>to`. Read by [Look667ToolTests] too.
 *
 * One [CacheTransaction] over both caches; a second run finds nothing to change. Usage: `items|npcs|names|all [--apply]`
 */
object Look667Tool {
    val TARGETS = OsrsItemImportTool.TARGETS
    private const val ITEMS = 19
    private const val NPCS = 18

    /** Item look opcodes incl. the wide model opcode 240. */
    val ITEM_LOOK = OsrsLookTool.LOOK_OPCODES + 240

    /** Npc look opcodes; the size in tiles (12) stays the target's own: it is part of the fight, not of the look. */
    val NPC_LOOK = NpcLookCopyTool.LOOK - 12 + setOf(241, 242)

    class Row(val id: Int, val name: String, val source: Int, val sourceName: String, val scale: Pair<Int, Int>?, val colours: List<Pair<Int, Int>>?, val models: Map<Int, Int> = emptyMap())

    /** `1=47740`: model opcodes that replace the source's own (a 667 look that no other item carries any more). */
    fun models(text: String): Map<Int, Int> = if (text == "-") emptyMap() else text.split(' ').associate { it.substringBefore('=').toInt() to it.substringAfter('=').toInt() }

    fun colours(text: String): List<Pair<Int, Int>>? =
        when (text) {
            "bron" -> null
            "-" -> emptyList()
            else -> text.split(' ').map { it.substringBefore('>').toInt() to it.substringAfter('>').toInt() }
        }

    fun rows(file: String): List<List<String>> =
        File(System.getProperty("look667.dir") ?: "data/cfg/look667", file).let { if (it.exists()) it.readLines() else emptyList() }
            .filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }

    fun items() = rows("items.tsv").map { Row(it[0].toInt(), it[1], it[2].toInt(), it[3], null, colours(it[5]), models(it[4])) }

    fun npcs() =
        rows("npcs.tsv").map { c ->
            val scale = c[4].takeIf { it != "-" }?.split(',')?.let { it[0].toInt() to it[1].toInt() }
            Row(c[0].toInt(), c[1], c[2].toInt(), c[3], scale, colours(c[5]))
        }

    private fun recolour(table: List<Pair<Int, Int>>): ByteArray? =
        if (table.isEmpty()) null else ByteArrayOutputStream().also { o ->
            o.write(40)
            o.write(table.size)
            table.forEach { (a, b) -> listOf(a, b).forEach { v -> o.write(v ushr 8); o.write(v and 0xFF) } }
        }.toByteArray()

    /** An item stream as (opcode, whole segment incl. the opcode byte), terminator excluded. */
    fun itemSegments(def: ByteArray): List<Pair<Int, ByteArray>> {
        val at = ItemDefCodec.payloadOffsets(def)
        return at.mapIndexed { i, (op, offset) -> op to def.copyOfRange(offset - 1, if (i + 1 < at.size) at[i + 1].second - 1 else def.size - 1) }
    }

    private fun join(parts: List<ByteArray>): ByteArray = ByteArrayOutputStream().also { o -> parts.forEach { o.write(it) }; o.write(0) }.toByteArray()

    fun itemLook(target: ByteArray, source: ByteArray, table: List<Pair<Int, Int>>?): ByteArray =
        join(
            itemSegments(target).filter { it.first !in ITEM_LOOK }.map { it.second } +
                itemSegments(source).filter { it.first in ITEM_LOOK && (it.first != 40 || table == null) }.map { it.second } +
                listOfNotNull(table?.let(::recolour)),
        )

    fun npcLook(target: ByteArray, source: ByteArray, scale: Pair<Int, Int>?, table: List<Pair<Int, Int>>?): ByteArray {
        fun u16(op: Int, v: Int) = byteArrayOf(op.toByte(), (v ushr 8).toByte(), v.toByte())
        return join(
            NpcLookCopyTool.segments(target).filter { it.first !in NPC_LOOK }.map { it.second } +
                NpcLookCopyTool.segments(source)
                    .filter { it.first in NPC_LOOK && (it.first != 40 || table == null) && (scale == null || it.first !in setOf(97, 98)) }.map { it.second } +
                listOfNotNull(table?.let(::recolour)) + (scale?.let { listOf(u16(97, it.first), u16(98, it.second)) } ?: emptyList()),
        )
    }

    fun npcName(def: ByteArray) = NpcLookCopyTool.segments(def).firstOrNull { it.first == 2 }?.second?.let { String(it, 1, it.size - 2, Charsets.ISO_8859_1) }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.firstOrNull { !it.startsWith("--") } ?: error("Usage: items|npcs|names|all [--apply]")
        val library = CacheLibrary(TARGETS[0])
        val mutations = LinkedHashMap<Pair<Int, Int>, CacheMutation>()
        val now = HashMap<Pair<Int, Int>, ByteArray>()
        fun read(index: Int, id: Int, bits: Int): ByteArray =
            now[index to id] ?: library.data(index, id ushr bits, id and ((1 shl bits) - 1)) ?: error("index $index id $id missing")
        fun put(index: Int, id: Int, bits: Int, bytes: ByteArray, label: String) {
            val original = library.data(index, id ushr bits, id and ((1 shl bits) - 1))!!
            now[index to id] = bytes
            if (bytes.contentEquals(original)) mutations.remove(index to id)
            else mutations[index to id] = CacheMutation(index, id ushr bits, id and ((1 shl bits) - 1), bytes, label, CacheItemProbeTool.sha1(original))
        }
        try {
            if (mode in setOf("items", "all")) items().forEach { r ->
                val target = read(ITEMS, r.id, 8)
                val source = read(ITEMS, r.source, 8)
                val known = names()[r.id]
                check(ItemDefCodec.readName(target).let { it == r.name || it == known }) { "item ${r.id} is '${ItemDefCodec.readName(target)}', expected '${r.name}'" }
                check(ItemDefCodec.readName(source) == r.sourceName) { "item ${r.source} is '${ItemDefCodec.readName(source)}', expected '${r.sourceName}'" }
                put(ITEMS, r.id, 8, itemLook(target, source, r.colours).let { if (r.models.isEmpty()) it else ItemDefCodec.cloneWithOverrides(it, emptyMap(), r.models) }, "look667 item ${r.id} <- ${r.source}")
            }
            if (mode in setOf("npcs", "all")) npcs().forEach { r ->
                val target = read(NPCS, r.id, 7)
                val source = read(NPCS, r.source, 7)
                check(npcName(target) == r.name) { "npc ${r.id} is '${npcName(target)}', expected '${r.name}'" }
                check(npcName(source) == r.sourceName) { "npc ${r.source} is '${npcName(source)}', expected '${r.sourceName}'" }
                put(NPCS, r.id, 7, npcLook(target, source, r.scale, r.colours), "look667 npc ${r.id} <- ${r.source}")
            }
            if (mode in setOf("names", "all")) rows("names.tsv").forEach { (id, old, new) ->
                val target = read(ITEMS, id.toInt(), 8)
                val name = ItemDefCodec.readName(target)
                check(name == old || name == new) { "item $id is '$name', expected '$old'" }
                if (name != new) put(ITEMS, id.toInt(), 8, ItemDefCodec.cloneWithOverrides(target, mapOf(2 to new)), "look667 name $id")
            }
        } finally {
            library.close()
        }
        println("PLAN $mode: ${mutations.size} definitions change")
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = TARGETS, mutations = mutations.values.toList())
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) return println("DRY_RUN transaction=${transaction.id}")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} VERIFY_OK")
    }

    private fun names(): Map<Int, String> = rows("names.tsv").associate { it[0].toInt() to it[2] }
}
