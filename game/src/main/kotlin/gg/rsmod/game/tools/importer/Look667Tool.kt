package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * UITERLIJK-667 (owner 28-12-2026, "alleen de uiterlijken"): gives imported OSRS items and npcs the look of their rev-667 counterpart and
 * keeps everything else of them (name, options, params, level, size in tiles, footstep sounds ...). The tables hold his approved choices:
 *  - `data/cfg/look667/items.tsv`: item, name, source item, source name, own model ids (`opcode=model`), colours
 *  - `data/cfg/look667/npcs.tsv`: npc, name, source npc, source name, scale (width,height in 1/128 or `-` = the source's own), colours
 *    and the BAS (stand / walk / run set) when it is not the source's own (`-`)
 *  - `data/cfg/look667/seqs.tsv`: new sequence, rev-667 sequence, the sequence whose frame sounds it carries (`-` = silent). A rev-667 movement
 *    often plays sounds of its own; the sounds of a monster stay what they are now, so such a movement is copied with the current sounds
 *  - `data/cfg/look667/bas.tsv`: new BAS, rev-667 BAS, `from>to` sequences in it that are replaced by those copies
 *  - `data/cfg/look667/newnpcs.tsv`: new npc, the npc it is a copy of, name (the revenants: the OSRS ones stay in the cache)
 *  - `data/cfg/look667/names.tsv`: item, old name, new name (cache name; items.yml carries the same name)
 * Colours: `bron` = the source's own recolour table, `-` = none, else `from>to from>to`. Read by [Look667ToolTests] too.
 *
 * One [CacheTransaction] over both caches; a second run finds nothing to change. Usage: `items|npcs|names|all [--apply]` (npcs = seqs, bas and npcs)
 */
object Look667Tool {
    val TARGETS = OsrsItemImportTool.TARGETS
    private const val ITEMS = 19
    private const val NPCS = 18
    private const val SEQS = 20
    private val HEADS = setOf(60, 242)
    private const val CONFIG = 2
    private const val BAS_GROUP = 32

    /** Item look opcodes incl. the wide model opcode 240. */
    val ITEM_LOOK = OsrsLookTool.LOOK_OPCODES + 240

    /** Npc look opcodes; the size in tiles (12) stays the target's own: it is part of the fight, not of the look. */
    val NPC_LOOK = NpcLookCopyTool.LOOK - 12 + setOf(241, 242)

    class Row(val id: Int, val name: String, val source: Int, val sourceName: String, val scale: Pair<Int, Int>?, val colours: List<Pair<Int, Int>>?, val models: Map<Int, Int> = emptyMap(), val bas: Int = -1)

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
            Row(c[0].toInt(), c[1], c[2].toInt(), c[3], scale, colours(c[5]), bas = c.getOrNull(6)?.toIntOrNull() ?: -1)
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

    fun npcLook(target: ByteArray, source: ByteArray, scale: Pair<Int, Int>?, table: List<Pair<Int, Int>>?, bas: Int = -1): ByteArray {
        fun u16(op: Int, v: Int) = byteArrayOf(op.toByte(), (v ushr 8).toByte(), v.toByte())
        // A rev-667 boss has no chathead: a pet of it keeps the head it talks with.
        val headless = NpcLookCopyTool.segments(source).none { it.first in HEADS }
        return join(
            NpcLookCopyTool.segments(target).filter { it.first !in NPC_LOOK || (headless && it.first in HEADS) }.map { it.second } +
                NpcLookCopyTool.segments(source)
                    .filter { it.first in NPC_LOOK && (it.first != 40 || table == null) && (scale == null || it.first !in setOf(97, 98)) && (bas < 0 || it.first != 127) }.map { it.second } +
                listOfNotNull(table?.let(::recolour)) + (scale?.let { listOf(u16(97, it.first), u16(98, it.second)) } ?: emptyList()) +
                (if (bas < 0) emptyList() else listOf(u16(127, bas))),
        )
    }

    /** A sequence stream (client `SeqType.decode`) as (opcode, whole segment incl. the opcode byte), terminator excluded. */
    fun seqSegments(def: ByteArray): List<Pair<Int, ByteArray>> {
        fun u8(at: Int) = def[at].toInt() and 0xFF
        fun u16(at: Int) = (u8(at) shl 8) or u8(at + 1)
        val out = ArrayList<Pair<Int, ByteArray>>()
        var p = 0
        while (u8(p) != 0) {
            val start = p
            val op = u8(p++)
            p += when (op) {
                1 -> 2 + 6 * u16(p)
                2, 6, 7, 19 -> 2
                3 -> 1 + u8(p)
                5, 8, 9, 10, 11, 17 -> 1
                12 -> 1 + 4 * u8(p)
                13 -> {
                    var q = p + 2
                    repeat(u16(p)) { val n = u8(q++); if (n > 0) q += 3 + 2 * (n - 1) }
                    q - p
                }
                14, 15, 16, 18 -> 0
                20 -> 5
                else -> error("sequence opcode $op not handled")
            }
            out += op to def.copyOfRange(start, p)
        }
        check(p == def.size - 1) { "data after the terminator" }
        return out
    }

    private fun frameEnds(def: ByteArray): List<Int> {
        val s = seqSegments(def).first { it.first == 1 }.second
        fun u16(at: Int) = ((s[at].toInt() and 0xFF) shl 8) or (s[at + 1].toInt() and 0xFF)
        var end = 0
        // The last frame of a death is a hold pose of up to 20000 cycles; it does not count for the place of a sound.
        return List(u16(1)) { i -> end += u16(3 + 2 * i).coerceAtMost(200); end }
    }

    /** The sounds of a sequence per frame: (frame, the bytes after the count byte incl. it). */
    fun frameSounds(def: ByteArray): List<Pair<Int, ByteArray>> {
        val s = seqSegments(def).firstOrNull { it.first == 13 }?.second ?: return emptyList()
        val out = ArrayList<Pair<Int, ByteArray>>()
        var q = 3
        repeat(((s[1].toInt() and 0xFF) shl 8) or (s[2].toInt() and 0xFF)) { frame ->
            val n = s[q].toInt() and 0xFF
            val size = if (n > 0) 1 + 3 + 2 * (n - 1) else 1
            if (n > 0) out += frame to s.copyOfRange(q, q + size)
            q += size
        }
        return out
    }

    /** The movement of [look] with the frame sounds of [sounds] (null = none), each at the same part of the movement. */
    fun withSounds(look: ByteArray, sounds: ByteArray?): ByteArray {
        val ends = frameEnds(look)
        val placed = HashMap<Int, ByteArray>()
        if (sounds != null) {
            val theirs = frameEnds(sounds)
            frameSounds(sounds).forEach { (frame, bytes) ->
                val at = (if (frame == 0) 0 else theirs[frame - 1]).toDouble() / theirs.last() * ends.last()
                var slot = ends.indexOfFirst { it > at }.coerceAtLeast(0)
                while (slot in placed && slot < ends.size - 1) slot++
                placed[slot] = bytes
            }
        }
        val table = if (placed.isEmpty()) null else ByteArrayOutputStream().also { o ->
            o.write(13)
            o.write(ends.size ushr 8)
            o.write(ends.size)
            ends.indices.forEach { i -> placed[i]?.let { o.write(it) } ?: o.write(0) }
        }.toByteArray()
        // 19 / 20 are the volume and the speed of the frame sounds: without the table they belong to the client fails to decode.
        return join(seqSegments(look).filter { it.first !in setOf(13, 19, 20) }.map { it.second } + listOfNotNull(table))
    }

    /** A BAS with its sequences replaced: stand / walk (1, 52), and every opcode that holds one sequence id. */
    fun basWith(def: ByteArray, swap: Map<Int, Int>): ByteArray {
        val out = def.copyOf()
        fun u8(at: Int) = out[at].toInt() and 0xFF
        fun seq(at: Int) = swap[(u8(at) shl 8) or u8(at + 1)]?.let { out[at] = (it ushr 8).toByte(); out[at + 1] = it.toByte() }
        var p = 0
        while (u8(p) != 0) {
            when (val op = u8(p++)) {
                1 -> { seq(p); seq(p + 2); p += 4 }
                in 2..9, in 38..42, in 46..51 -> { seq(p); p += 2 }
                26, 30, 32, 33, 35, 36, 43, 44, 45, 54 -> p += 2
                27 -> p += 13
                28 -> p += 1 + u8(p)
                29, 31, 34, 37 -> p += 1
                52 -> { val n = u8(p++); repeat(n) { seq(p); p += 3 } }
                53 -> Unit
                55 -> p += 3
                56 -> p += 7
                else -> error("BAS opcode $op not handled")
            }
        }
        check(p == out.size - 1) { "data after the terminator" }
        return out
    }

    fun npcName(def: ByteArray) = NpcLookCopyTool.segments(def).firstOrNull { it.first == 2 }?.second?.let { String(it, 1, it.size - 2, Charsets.ISO_8859_1) }

    /**
     * The proof that only looks changed: every item and npc definition of [before] against [after], per opcode. Prints how many definitions differ, the
     * opcodes that differ, and every difference outside the look opcodes (names of `names.tsv` excepted).
     */
    fun compare(before: String, after: String) {
        val a = CacheLibrary(before)
        val b = CacheLibrary(after)
        try {
            for ((label, index, look) in listOf(Triple("items", ITEMS, ITEM_LOOK), Triple("npcs", NPCS, NPC_LOOK))) {
                val split: (ByteArray) -> List<Pair<Int, ByteArray>> = if (index == ITEMS) ::itemSegments else NpcLookCopyTool::segments
                var changed = 0
                var other = 0
                val fresh = ArrayList<Int>()
                val gone = ArrayList<Int>()
                val opcodes = java.util.TreeMap<Int, Int>()
                val bits = if (index == ITEMS) 8 else 7
                val groups = (a.index(index).archiveIds().toSet() + b.index(index).archiveIds().toSet()).sorted()
                for (group in groups) {
                    val files = listOf(a, b).flatMap { it.index(index).archive(group)?.fileIds()?.toList() ?: emptyList() }.toSortedSet()
                    for (file in files) {
                        val id = (group shl bits) + file
                        val old = a.data(index, group, file)
                        val new = b.data(index, group, file)
                        if (old == null) { fresh += id; continue }
                        if (new == null) { gone += id; continue }
                        if (old.contentEquals(new)) continue
                        changed++
                        fun table(def: ByteArray) = split(def).groupBy({ it.first }, { it.second.toList() })
                        val x = table(old)
                        val y = table(new)
                        val different = (x.keys + y.keys).filter { x[it] != y[it] }
                        different.forEach { opcodes.merge(it, 1, Int::plus) }
                        val rest = different.filter { it !in look && !(it == 2 && id in names()) }
                        if (rest.isNotEmpty()) { other++; println("OTHER $label $id opcodes $rest") }
                    }
                }
                println("$label: $changed changed, $other with something else than looks, new $fresh, gone $gone, opcodes $opcodes")
            }
        } finally {
            a.close()
            b.close()
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        if (args.firstOrNull() == "compare") return compare(args[1], args[2])
        val mode = args.firstOrNull { !it.startsWith("--") } ?: error("Usage: items|npcs|names|all [--apply]")
        val library = CacheLibrary(TARGETS[0])
        val mutations = LinkedHashMap<Pair<Int, Int>, CacheMutation>()
        val now = HashMap<Pair<Int, Int>, ByteArray>()
        fun read(index: Int, id: Int, bits: Int): ByteArray =
            now[index to id] ?: library.data(index, id ushr bits, id and ((1 shl bits) - 1)) ?: error("index $index id $id missing")
        fun put(index: Int, id: Int, bits: Int, bytes: ByteArray, label: String) {
            val original = library.data(index, id ushr bits, id and ((1 shl bits) - 1))
            now[index to id] = bytes
            if (original != null && bytes.contentEquals(original)) mutations.remove(index to id)
            else mutations[index to id] = CacheMutation(index, id ushr bits, id and ((1 shl bits) - 1), bytes, label, original?.let { CacheItemProbeTool.sha1(it) })
        }
        // `--ours`: the new sequences / BAS of an earlier run may be overwritten (a changed table).
        fun add(index: Int, group: Int, file: Int, id: Int, bytes: ByteArray, label: String) {
            val there = library.data(index, group, file)
            if (there != null && there.contentEquals(bytes)) return
            check(there == null || "--ours" in args) { "$label: the id is taken" }
            mutations[index to id] = CacheMutation(index, group, file, bytes, label, there?.let { CacheItemProbeTool.sha1(it) })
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
            if (mode in setOf("npcs", "all")) rows("seqs.tsv").forEach { (id, look, sounds) ->
                add(SEQS, id.toInt() ushr 7, id.toInt() and 0x7F, id.toInt(), withSounds(read(SEQS, look.toInt(), 7), sounds.toIntOrNull()?.let { read(SEQS, it, 7) }), "look667 seq $id <- $look sounds $sounds")
            }
            if (mode in setOf("npcs", "all")) rows("bas.tsv").forEach { (id, look, swaps) ->
                val source = library.data(CONFIG, BAS_GROUP, look.toInt()) ?: error("BAS $look missing")
                add(CONFIG, BAS_GROUP, id.toInt(), id.toInt(), basWith(source, colours(swaps)!!.toMap()), "look667 bas $id <- $look")
            }
            // A new npc starts as a copy of an npc that exists; its row in npcs.tsv then gives it the look. The npc it copies stays as it is.
            if (mode in setOf("npcs", "all")) rows("newnpcs.tsv").forEach { (id, copy, name) ->
                val there = library.data(NPCS, id.toInt() ushr 7, id.toInt() and 0x7F)
                check(there == null || npcName(there) == name) { "npc $id is taken by '${npcName(there!!)}'" }
                now[NPCS to id.toInt()] = read(NPCS, copy.toInt(), 7)
            }
            if (mode in setOf("npcs", "all")) npcs().forEach { r ->
                val target = read(NPCS, r.id, 7)
                val source = read(NPCS, r.source, 7)
                check(npcName(target) == r.name) { "npc ${r.id} is '${npcName(target)}', expected '${r.name}'" }
                check(npcName(source) == r.sourceName) { "npc ${r.source} is '${npcName(source)}', expected '${r.sourceName}'" }
                put(NPCS, r.id, 7, npcLook(target, source, r.scale, r.colours, r.bas), "look667 npc ${r.id} <- ${r.source}")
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

    /** The new names, by item. */
    private fun names(): Map<Int, String> = rows("names.tsv").associate { it[0].toInt() to it[2] }
}
