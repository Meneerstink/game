package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * GRAPPIG-2912: the boards of the OSRS skis lie 28 to 56 units under the feet. OSRS paints a player over the ground, so there they show; this
 * client hides what is below the ground, and only two splinters were left. This tool lifts the boards ([FEET], the vertex groups of the two feet)
 * until they rest on the ground, just under the soles; the ski poles stay in the hands. Boards that are above the ground already are left alone,
 * so a second run changes nothing.
 * Usage: SkisLiftTool plan|apply <manwear modelId> <womanwear modelId>
 */
object SkisLiftTool {
    /** The vertex groups of the left and right foot, which carry the boards. */
    val FEET = setOf(45, 46)

    /** The underside ends this far above the ground, so the two surfaces do not flicker through each other. */
    const val CLEARANCE = 3

    fun lift(model: ModelData): Boolean {
        val groups = model.vertexLabel ?: return false
        val boards = (0 until model.vertexCount).filter { groups[it] in FEET }
        val lowest = boards.maxOfOrNull { model.vertexY[it] } ?: return false
        if (lowest <= 0) return false
        for (v in boards) model.vertexY[v] -= lowest + CLEARANCE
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
                if (!lift(model)) {
                    println("UNCHANGED model $id")
                    continue
                }
                mutations += CacheMutation(7, id, 0, Rev667ModelEncoder.encode(model), "model $id: ski boards on the ground",
                    expectedCurrentSha1 = CacheItemProbeTool.sha1(current))
            }
        } finally { library.close() }
        println("SKIS models=${mutations.size}")
        if (mutations.isEmpty()) return
        val tx = CacheTransaction(paths, mutations)
        val plan = tx.preflight()
        check(tx.blockingErrors(plan).isEmpty()) { tx.blockingErrors(plan).joinToString("\n") }
        if (args[0] == "plan") { println("DRY_RUN ${tx.id}"); return }
        val result = tx.apply(plan)
        check(tx.verify().isEmpty()) { "verify failed ${tx.id}" }
        println("SKIS transaction=${result.transactionId} applied=${result.applied} skipped=${result.skipped} verified=true")
    }
}
