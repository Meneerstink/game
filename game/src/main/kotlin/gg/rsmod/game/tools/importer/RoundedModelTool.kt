package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * AAPJES-2912 (owner 2026-12-29: "zo hoogst mogelijke kwaliteit"): models that are in the cache already, with rounder shapes ([PetMeshes.rounded]), under their own ids.
 * A model is only done once: its version tells ([PetMeshes.fine] writes 15, the item import 12-14).
 *
 * Usage: `<model id> [<model id> ...] [--apply]`.
 */
object RoundedModelTool {
    @JvmStatic
    fun main(args: Array<String>) {
        val models = args.filter { !it.startsWith("--") }.map { it.toInt() }
        require(models.isNotEmpty()) { "Usage: <model id> [<model id> ...] [--apply]" }
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (model in models.distinct()) {
                val current = requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }
                val mesh = TexturedMesh667.decode(current)
                check(TexturedMesh667.decode(mesh.encode()).sameAs(mesh)) { "model $model does not survive a round trip" }
                if (mesh.version == 15) {
                    println("SKIP model $model: done already")
                    continue
                }
                val round = PetMeshes.rounded(PetMeshes.fine(mesh))
                val bytes = round.encode()
                check(TexturedMesh667.decode(bytes).sameAs(round)) { "model $model does not decode back" }
                println("PLAN model $model: ${mesh.vertices.size} -> ${round.vertices.size} vertices, ${mesh.faces.size} -> ${round.faces.size} faces")
                mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "AAPJES-2912 rounder model $model", CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        DonatorPetTool.commit(mutations, "--apply" in args, "ROUNDED")
    }
}
