package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * SPELER-20261228-22 (owner "gedeelte tussen schoen en been van me character is onzichtbaar"): the legs of an imported OSRS outfit end, on a
 * woman, exactly at the rim of the boots (measured in the stances 808, 4591 and 1662: 2 to 12 units above it), on a man 15 to 20 units
 * inside them. With wide boots (Guardian boots) the ground showed between the two. This tool lets the hem of a leg model reach [DOWN] units
 * further down, into the boots: only the vertices of the two ankle groups ([ANKLES]) within [BAND] units of the lowest one move.
 * A hem that is already at or below [HEM] is left alone, so a second run changes nothing. Read-back check: re-encode must reproduce bytes.
 * Usage: LegHemTool plan|apply <womanwear modelId> [modelId ...]
 */
object LegHemTool {
    /** The vertex groups of the left and right foot. */
    val ANKLES = setOf(32, 38)
    const val DOWN = 18
    const val BAND = 5

    /** The hem of a woman's leg model is at -100 (feet at 0); one that went down lies below this. */
    const val HEM = -88

    fun lengthen(model: ModelData): Boolean {
        val groups = model.vertexLabel ?: return false
        val ankle = (0 until model.vertexCount).filter { groups[it] in ANKLES }
        val lowest = ankle.maxOfOrNull { model.vertexY[it] } ?: return false
        if (lowest >= HEM) return false
        for (v in ankle) if (model.vertexY[v] >= lowest - BAND) model.vertexY[v] += DOWN
        return true
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size >= 2 && args[0] in setOf("plan", "apply")) { "Usage: plan|apply <modelId>..." }
        val paths = listOf(RspsPaths.data("cache"), RspsPaths.root("file-server/cache"))
        val library = CacheLibrary(paths[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            for (id in args.drop(1).map { it.toInt() }) {
                val current = requireNotNull(ModelArchive.read(library, id)) { "model $id missing" }
                val model = Rev667ModelDecoder.decode(current)
                if (!Rev667ModelEncoder.encode(model).contentEquals(current)) {
                    println("SKIPPED model $id: codec does not round-trip")
                    continue
                }
                if (!lengthen(model)) {
                    println("UNCHANGED model $id")
                    continue
                }
                mutations += CacheMutation(7, id, 0, Rev667ModelEncoder.encode(model), "model $id: hem $DOWN down into the boots",
                    expectedCurrentSha1 = CacheItemProbeTool.sha1(current))
            }
        } finally { library.close() }
        println("HEM models=${mutations.size}")
        if (mutations.isEmpty()) return
        val tx = CacheTransaction(paths, mutations)
        val plan = tx.preflight()
        check(tx.blockingErrors(plan).isEmpty()) { tx.blockingErrors(plan).joinToString("\n") }
        if (args[0] == "plan") { println("DRY_RUN ${tx.id}"); return }
        val result = tx.apply(plan)
        check(tx.verify().isEmpty()) { "verify failed ${tx.id}" }
        println("HEM transaction=${result.transactionId} applied=${result.applied} skipped=${result.skipped} verified=true")
    }
}
