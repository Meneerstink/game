package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * OLM-RECHTERKLAUW (owner 2027-01-01: "precies onder olm right claw zie ik rare visuele bug"): the rock around the Great Olm's claws lies on
 * the same height as the gravel floor of the same model (rock priority 4, gravel 2). OSRS paints by priority; this client tests depth, so the
 * two alternate in stripes that flicker as the camera turns. The edge of the rock goes [LIFT] units up (a tile is 128 wide); the earlier 2
 * units on the fallen claw were not enough. Usage: `OlmRockLiftTool [--apply]`, both caches, one transaction.
 */
object OlmRockLiftTool {
    /** Right claw (up, fallen) and left claw (up, fallen). */
    val MODELS = listOf(66685, 66489, 66683, 66491)
    const val LIFT = 10

    /** Lower than this below the floor the rock is out of sight anyway. */
    private const val BELOW = 3
    private val ROCK = setOf(28950, 29070, 28830, 26892)

    private fun corners(model: ModelData) = arrayOf(model.faceA, model.faceB, model.faceC)

    /** [model] with the edge of its rock [LIFT] up; a corner the gravel uses too is copied first, so the floor stays flat. Null: nothing to do. */
    fun lifted(model: ModelData): ModelData? {
        val rock = (0 until model.faceCount).filter { model.faceColour[it].toInt() and 0xFFFF in ROCK }.toSet()
        fun used(faces: Iterable<Int>) = faces.flatMap { f -> corners(model).map { it[f] } }.toSet()
        val edge = used(rock).filter { model.vertexY[it] in 1 - LIFT..BELOW }
        if (edge.isEmpty()) return null
        val shared = edge.filter(used((0 until model.faceCount) - rock)::contains)
        val out = OsrsDecalLiftTool.copy(model, shared.size)
        val moved = edge.associateWith { v -> shared.indexOf(v).let { if (it < 0) v else model.vertexCount + it } }
        moved.forEach { (from, to) ->
            out.vertexX[to] = model.vertexX[from]
            out.vertexY[to] = -LIFT
            out.vertexZ[to] = model.vertexZ[from]
            out.vertexLabel?.let { it[to] = model.vertexLabel!![from] }
        }
        for (f in rock) for (corner in corners(out)) moved[corner[f]]?.let { corner[f] = it }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations =
            try {
                MODELS.mapNotNull { id ->
                    val current = requireNotNull(ModelArchive.read(library, id)) { "model $id missing" }
                    val model = Rev667ModelDecoder.decode(current)
                    check(Rev667ModelEncoder.encode(model).contentEquals(current)) { "model $id: codec does not round-trip, refusing" }
                    val out = lifted(model) ?: return@mapNotNull null
                    println("OLM_ROCK model $id vertices ${model.vertexCount} -> ${out.vertexCount}")
                    CacheMutation(ModelArchive.MODELS, id, 0, Rev667ModelEncoder.encode(out), "model $id rock edge above the gravel", CacheItemProbeTool.sha1(current))
                }
            } finally {
                library.close()
            }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val preflight = transaction.preflight()
        check(transaction.blockingErrors(preflight).isEmpty()) { transaction.blockingErrors(preflight).joinToString("\n") }
        println("PREFLIGHT_OK transaction=${transaction.id} models=${mutations.size}")
        if ("--apply" !in args) return println("DRY_RUN")
        val result = transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed ${transaction.id}" }
        println("VERIFY_OK applied=${result.applied} skipped=${result.skipped}")
    }
}
