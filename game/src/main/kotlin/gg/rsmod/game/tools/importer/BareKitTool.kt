package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.BareKits
import java.io.ByteArrayOutputStream

/**
 * Owner 29-12-2026: "optie in de character customizator om de broek en top uit te doen die moeten we hebben". Writes the six body parts of [BareKits]:
 * chest and arms are bare bodies this cache already has (315, 33034, 40401); shorts and sports top are the skin-tight clothes of an existing style
 * (kits 37, 56 and 70), of which everything below a line becomes skin. They take the colour the player chose for his top and trousers.
 *
 * A kit names its models with 16 bits and there is no free number that small ([AnkouLookKitTool.GHOST_SPLIT]). [CUT] are therefore three models of 2011 that
 * no item, npc, kit, object, graphic or interface of the cache names (counted 29-12-2026) and that still are the original; the journal keeps those.
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.BareKitTool [--apply]`; again = only its own kits and models.
 */
object BareKitTool {
    private const val SKIN = 4550
    private const val SKIN_DARK = 4540
    const val TOP_COLOUR = 8741
    const val LEGS_COLOUR = 25238

    /** [source] model, cut at height [line] (y, up is negative): faces with a corner below it are skin, the rest [cloth]. */
    class Cut(val id: Int, val source: Int, val line: Int, val cloth: Int, val narrowHem: Boolean = false)

    val CUTS =
        listOf(
            Cut(57749, 40252, -300, LEGS_COLOUR, narrowHem = true),
            Cut(57747, 456, -560, TOP_COLOUR),
            Cut(57745, 40489, -308, LEGS_COLOUR),
        )

    /** kit -> body part of IDKType (women + 7) and model */
    val KITS =
        listOf(
            Triple(BareKits.top(false), 2, 315),
            Triple(BareKits.arms(false), 3, 33034),
            Triple(BareKits.legs(false), 5, 57749),
            Triple(BareKits.top(true), 9, 57747),
            Triple(BareKits.arms(true), 10, 40401),
            Triple(BareKits.legs(true), 12, 57745),
        )

    fun cut(
        model: TexturedMesh667,
        cut: Cut,
    ): TexturedMesh667 =
        TexturedMesh667(
            version = model.version,
            vertices = model.vertices.map { if (cut.narrowHem) hem(it) else it },
            faces = model.faces,
            shading = model.shading,
            priority = model.priority,
            alpha = model.alpha,
            texture = IntArray(model.faces.size),
            space = IntArray(model.faces.size),
            colour =
                IntArray(model.faces.size) { face ->
                    val low = model.faces[face].maxOf { model.vertices[it][1] }
                    when {
                        low > cut.line -> SKIN
                        model.colour[face] == SKIN || model.colour[face] == SKIN_DARK -> model.colour[face]
                        else -> cut.cloth
                    }
                },
            spaces = emptyList(),
            vertexLabel = model.vertexLabel,
            faceLabel = model.faceLabel,
        )

    /** The wide hem of the trousers is the knee now. */
    private fun hem(v: IntArray): IntArray {
        if (v[1] !in -252..-240) return v
        val side = if (v[0] < 0) -1 else 1
        val x = when (kotlin.math.abs(v[0])) { 80 -> side * 72; 4 -> side * 8; else -> v[0] }
        val z = when (v[2]) { 40 -> 34; -52 -> -47; else -> v[2] }
        return intArrayOf(x, v[1], z)
    }

    fun encode(
        bodyPart: Int,
        model: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(1)
        out.write(bodyPart)
        out.write(2)
        out.write(1)
        out.write(model shr 8)
        out.write(model)
        out.write(3) // not in the old 1028 window
        out.write(0)
        return out.toByteArray()
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val original = CacheLibrary(System.getenv("RSPS_667_CACHE") ?: AnkouLookKitTool.ORIGINAL_667)
        try {
            val kits = requireNotNull(library.index(AnkouLookKitTool.INDEX_CONFIG).archive(AnkouLookKitTool.GROUP_IDK)).fileIds().toList()
            check(kits.none { it >= BareKits.FIRST + BareKits.COUNT && it !in gg.rsmod.game.model.LegendaryLooks.RETIRED_KITS && !gg.rsmod.game.model.LegendaryLooks.isLegendaryKit(it) }) { "kits above ours: ${kits.maxOrNull()}" }
            CUTS.forEach { cut ->
                val source = TexturedMesh667.decode(requireNotNull(ModelArchive.read(library, cut.source)) { "model ${cut.source} missing" })
                check(source.version >= 13) { "model ${cut.source} has the coarse vertices of version ${source.version}" }
                val made = cut(source, cut)
                val bytes = made.encode()
                check(TexturedMesh667.decode(bytes).sameAs(made)) { "model ${cut.id} round-trip" }
                println("CUT ${cut.source} -> ${cut.id}: ${made.faces.size} faces, ${made.colour.count { it == SKIN || it == SKIN_DARK }} skin")
                val current = requireNotNull(ModelArchive.read(library, cut.id)) { "model ${cut.id} missing" }
                if (current.contentEquals(bytes)) return@forEach
                check(current.contentEquals(ModelArchive.read(original, cut.id)) || library.data(AnkouLookKitTool.INDEX_CONFIG, AnkouLookKitTool.GROUP_IDK, BareKits.FIRST) != null) {
                    "model ${cut.id} is not the unused original and not ours - refusing"
                }
                mutations += CacheMutation(AnkouLookKitTool.INDEX_MODELS, cut.id, 0, bytes, "bare body ${cut.source} -> ${cut.id}", CacheItemProbeTool.sha1(current))
            }
            KITS.forEach { (kit, part, model) ->
                val bytes = encode(part, model)
                check(AnkouLookKitTool.decodeCheck(bytes) == part to 1) { "kit $kit does not read back" }
                val current = library.data(AnkouLookKitTool.INDEX_CONFIG, AnkouLookKitTool.GROUP_IDK, kit)
                if (current != null && current.contentEquals(bytes)) return@forEach
                mutations += CacheMutation(AnkouLookKitTool.INDEX_CONFIG, AnkouLookKitTool.GROUP_IDK, kit, bytes, "kit $kit part $part model $model", current?.let(CacheItemProbeTool::sha1))
            }
        } finally {
            library.close()
            original.close()
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if ("--apply" !in args) return println("DRY RUN: pass --apply to write ${mutations.map { it.label }}")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
