package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import java.io.File
import kotlin.math.abs

/**
 * Puts every already imported OSRS weapon and shield in the 667 hand (owner 2026-12-12, VROUW-WAPEN-NAAST-HAND); new imports get the
 * same from [OsrsItemImportTool]:
 *  * the female worn offset (item opcode 126) of every imported weapon / shield becomes [OsrsGripFit.femaleOffset];
 *  * a weapon mesh on a hand label (27 / 28: bows, spears, darts, knives, axes, dual macuahuitl) or with a left-hand piece (161:
 *    claws) moves from the shift it was imported with to the grip shift of [OsrsBodyFrame.shift].
 *
 * A mesh is moved only when it still is the importer's conversion (same labels and vertices as the old shift gives, within
 * [TOLERANCE] for the decal lift); one that already matches the new shift is done. An offset is replaced only when it is the plain OSRS
 * byte or absent. Anything else is reported as FOREIGN and left alone. One transaction on both caches; a second run finds nothing.
 *
 * `--woman <item>` gives one weapon that did not come from OSRS, and that no woman ever got an offset for, the offset 667's own have ([WOMAN]): the
 * Ascension crossbows hung under her hands, and between them was nothing (owner 2026-12-29: "laat gedeelte van handen onzichtbaar").
 *
 * Usage: `[--woman <item>] [--apply]` (servers stopped for --apply).
 */
object OsrsGripTool {
    private const val INDEX_ITEM = 19
    private const val INDEX_MODEL = 7
    private const val TOLERANCE = 12

    /** What a slot-3 vertex of this label was moved by before 2026-12-12. */
    private val OLD_SHIFT =
        mapOf(
            27 to OsrsBodyFrame.Shift(27, -4, -30, 9),
            28 to OsrsBodyFrame.Shift(28, 4, -30, 12),
            161 to OsrsBodyFrame.Shift(161, 12, 3, -10),
        )

    /** The mesh of before ([back]) or after the change, from the other one; null when no vertex has such a label. */
    fun moved(
        model: ModelData,
        back: Boolean,
    ): ModelData? {
        val labels = model.vertexLabel ?: return null
        var any = false
        for (i in 0 until model.vertexCount) {
            val old = OLD_SHIFT[labels[i]] ?: continue
            val new = OsrsBodyFrame.shift(OsrsGripFit.WEAPON_SLOT, labels[i])
            val sign = if (back) -1 else 1
            model.vertexX[i] += sign * (new.dx - old.dx)
            model.vertexY[i] += sign * (new.dy - old.dy)
            model.vertexZ[i] += sign * (new.dz - old.dz)
            any = true
        }
        return if (any) model else null
    }

    private fun same(
        a: ModelData,
        b: ModelData,
    ): Boolean =
        a.vertexCount == b.vertexCount && a.faceCount == b.faceCount && a.vertexLabel.contentEquals(b.vertexLabel) &&
            (0 until a.vertexCount).all {
                abs(a.vertexX[it] - b.vertexX[it]) <= TOLERANCE && abs(a.vertexY[it] - b.vertexY[it]) <= TOLERANCE && abs(a.vertexZ[it] - b.vertexZ[it]) <= TOLERANCE
            }

    private fun opcodes(bytes: ByteArray): Map<Int, Int> =
        ItemDefCodec.describeOpcodes(bytes).mapNotNull { entry ->
            val (op, value) = entry.split('=', limit = 2)
            value.toIntOrNull()?.let { op.toInt() to it }
        }.toMap()

    /** [bytes] with opcode 126 set to [payload] (in place, or appended before the terminator). */
    fun withFemaleOffset(
        bytes: ByteArray,
        payload: ByteArray,
    ): ByteArray {
        check(bytes.last() == 0.toByte()) { "item does not end with the terminator" }
        val at = ItemDefCodec.payloadOffsets(bytes).toMap()[126]
        if (at == null) return bytes.copyOfRange(0, bytes.size - 1) + byteArrayOf(126) + payload + byteArrayOf(0)
        return bytes.copyOf().also { payload.copyInto(it, at) }
    }

    private fun femaleOffset(bytes: ByteArray): ByteArray? = ItemDefCodec.payloadOffsets(bytes).toMap()[126]?.let { bytes.copyOfRange(it, it + 3) }

    /** In quarters of a model unit: 68 higher and 24 further back, as her body is than a man's. */
    private val WOMAN = byteArrayOf(0, -17, 6)

    private fun woman(
        item: Int,
        apply: Boolean,
    ) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val bytes = try { checkNotNull(library.data(INDEX_ITEM, item ushr 8, item and 0xFF)) { "no item $item" } } finally { library.close() }
        val name = "${ItemDefCodec.readName(bytes)} $item"
        val current = femaleOffset(bytes)
        println("ITEM $name female offset ${current?.toList()} -> ${WOMAN.toList()}")
        check(current == null || current.contentEquals(WOMAN)) { "$name has an offset of its own" }
        val written = withFemaleOffset(bytes, WOMAN)
        commit(if (current != null) emptyList() else listOf(CacheMutation(INDEX_ITEM, item ushr 8, item and 0xFF, written, "female grip $name", CacheItemProbeTool.sha1(bytes))), apply)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        args.indexOf("--woman").takeIf { it >= 0 }?.let { return woman(args[it + 1].toInt(), apply) }
        val mutations = ArrayList<CacheMutation>()
        val foreign = ArrayList<String>()
        val dropped = mutableListOf<String>()
        var itemsDone = 0
        var modelsDone = 0
        // Every local item, also a second one of the same OSRS item (the importedItems map keeps only the first).
        val pairs =
            ObjectMapper(YAMLFactory()).readTree(File(OsrsItemImportTool.ASSET_MAP)).path("imports").filter {
                it.path("upstream_item_id").isInt && it.path("local_item_id").isInt
            }.map { it.path("local_item_id").asInt() to it.path("upstream_item_id").asInt() }.distinct().sortedBy { it.first }
        val modelMap = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).modelLocalIdByMappingKey
        val reader = ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE))
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            val itemFiles = reader.files(ModernCacheReader.INDEX_CONFIG, ModernCacheReader.CONFIG_GROUP_ITEM)
            val seen = HashSet<Int>()
            val meshes = HashMap<Int, ModelData>() // local model id -> the mesh as it will be

            fun mesh(
                local: Int,
                upstream: Int,
                slot: Int,
                item: String,
            ): ModelData? {
                meshes[local]?.let { return it }
                val bytes = ModelArchive.read(library, local) ?: return null
                val current = Rev667ModelDecoder.decode(bytes)
                meshes[local] = current
                if (slot != OsrsGripFit.WEAPON_SLOT || current.vertexLabel?.none { it in OLD_SHIFT } != false) return current
                val fresh = Rev667ModelDecoder.decode(OsrsItemImportTool.decalLifted(OsrsModelConversion.convert(reader, upstream, dropped, slot)))
                if (same(current, fresh)) {
                    modelsDone++
                    return current
                }
                if (modelMap[ModelIdAllocator.mappingKey("upstream_model:$upstream", "model")] == null || !same(current, moved(fresh, back = true)!!)) {
                    foreign += "model $local ($item, upstream $upstream) is not the importer's conversion"
                    return current
                }
                moved(current, back = false)
                val updated = Rev667ModelEncoder.encode(current)
                check(ModelConvertTool.compare(current, Rev667ModelDecoder.decode(updated)).isEmpty()) { "model $local re-read mismatch" }
                println("MODEL $local $item labels ${current.vertexLabel!!.toSet().sorted()}")
                mutations += CacheMutation(INDEX_MODEL, local, 0, updated, "osrs weapon grip model $local ($item)", CacheItemProbeTool.sha1(bytes))
                return current
            }

            pairs.forEach { (local, upstream) ->
                val def = runCatching { ModernItemDefDecoder.decode(upstream, itemFiles[upstream] ?: return@forEach) }.getOrNull() ?: return@forEach
                if (def.wearPos1 != OsrsGripFit.WEAPON_SLOT && def.wearPos1 != OsrsGripFit.SHIELD_SLOT) return@forEach
                val bytes = library.data(INDEX_ITEM, local ushr 8, local and 0xFF) ?: return@forEach
                val ops = opcodes(bytes)
                val maleId = ops[23] ?: return@forEach
                val femaleId = ops[25] ?: return@forEach
                if (!seen.add(local)) return@forEach
                val item = "${ItemDefCodec.readName(bytes)} $local"
                val male = mesh(maleId, def.maleModel0, def.wearPos1, item)
                val female = mesh(femaleId, def.femaleModel0, def.wearPos1, item)
                if (male == null || female == null) {
                    foreign += "$item has no worn mesh in the cache ($maleId / $femaleId)"
                    return@forEach
                }
                if (female.version < OsrsBodyFrame.FRAME_VERSION) {
                    foreign += "$item wears a mesh that is not an imported one ($femaleId)"
                    return@forEach
                }
                val wanted = OsrsGripFit.femaleOffset(def.wearPos1, def.femaleOffset, male, female) ?: run {
                    foreign += "$item has no grip label ${female.vertexLabel?.toSet()}"
                    return@forEach
                }
                val current = femaleOffset(bytes)
                if (current != null && current.contentEquals(wanted)) {
                    itemsDone++
                    return@forEach
                }
                if (current != null && (current[0].toInt() != 0 || current[2].toInt() != 0)) {
                    foreign += "$item has its own female offset ${current.toList()} (wanted ${wanted.toList()})"
                    return@forEach
                }
                println("ITEM $item slot ${def.wearPos1} female offset ${current?.toList()} -> ${wanted.toList()}")
                mutations +=
                    CacheMutation(
                        INDEX_ITEM, local ushr 8, local and 0xFF, withFemaleOffset(bytes, wanted), "osrs female grip $item", CacheItemProbeTool.sha1(bytes),
                    )
            }
        } finally {
            library.close()
            reader.close()
        }
        println("SUMMARY models=${mutations.count { it.indexId != INDEX_ITEM }} items=${mutations.count { it.indexId == INDEX_ITEM }} models already=$modelsDone items already=$itemsDone foreign=${foreign.size}")
        foreign.forEach { println("FOREIGN $it") }
        commit(mutations, apply)
    }

    private fun commit(
        mutations: List<CacheMutation>,
        apply: Boolean,
    ) {
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} mutations=${mutations.size} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY_RUN")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} skipped=${applied.skipped} VERIFY_OK")
    }
}
