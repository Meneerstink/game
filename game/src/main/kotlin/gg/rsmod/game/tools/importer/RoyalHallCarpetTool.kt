package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.model.decor.HomeDecorBake
import java.io.File

/**
 * Owner 2027-01-01: the carpet of the Royal Hall is silver grey on the ground floor and burgundy on the first floor. Writes the six carpet
 * objects (the variants of [RoyalHallLocTool]) and gives the carpet on level 1 of the baked map its own objects. Nothing else of the hall is
 * touched; data/cfg/home_decor.baked.txt names the same objects. Dry run by default; `--apply` writes.
 */
object RoyalHallCarpetTool {
    private const val LOCS = 16

    @JvmStatic
    fun main(args: Array<String>) {
        val floors = HomeDecorBake.FIRST_FLOOR_CARPETS
        val ground = floors.keys.map(HomeDecorBake.FORCEDECOR_CARPETS::getValue)
        val upstairs = ground.zip(floors.values).toMap()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            RoyalHallLocTool.VARIANTS.filter { it.id in ground || it.id in floors.values }.forEach { v ->
                val wanted = v.edit(library.data(LOCS, v.source ushr 8, v.source and 0xFF) ?: error("loc ${v.source} missing"))
                val current = library.data(LOCS, v.id ushr 8, v.id and 0xFF)
                if (current != null && current.contentEquals(wanted)) return@forEach
                println("CARPET loc ${v.id}: ${v.label}")
                mutations += CacheMutation(LOCS, v.id ushr 8, v.id and 0xFF, wanted, v.label, current?.let { CacheItemProbeTool.sha1(it) })
            }
            val key = Rev667RegionProbeTool.loadKeys(File(RspsPaths.data("xteas/xteas.json")))[HomeDecorBake.REGION_ID] ?: error("no key for the hall's map")
            val name = "l${HomeDecorBake.REGION_ID shr 8}_${HomeDecorBake.REGION_ID and 0xFF}"
            val archive = library.index(Rev667RegionProbeTool.MAP_INDEX).archive(name, key) ?: error("$name missing")
            val bytes = archive.file(0)?.data ?: error("$name file 0 missing")
            val locs = Rev667LocCodec.decode(bytes)
            check(Rev667LocCodec.encode(locs).contentEquals(bytes)) { "$name does not round-trip" }
            val swapped = locs.count { it.plane == 1 && it.id in upstairs }
            if (swapped > 0) {
                val out = locs.map { if (it.plane == 1) Rev667Loc(upstairs[it.id] ?: it.id, it.localX, it.localZ, it.plane, it.type, it.rotation) else it }
                println("MAP $name: $swapped carpet pieces on the first floor")
                mutations += CacheMutation(Rev667RegionProbeTool.MAP_INDEX, archive.id, 0, Rev667LocCodec.encode(out), "burgundy carpet on the first floor in $name", CacheItemProbeTool.sha1(bytes), xtea = key)
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val preflight = transaction.preflight()
        check(transaction.blockingErrors(preflight).isEmpty()) { transaction.blockingErrors(preflight).joinToString("\n") }
        println("PREFLIGHT_OK transaction=${transaction.id} changes=${mutations.size}")
        if ("--apply" !in args) return println("DRY_RUN")
        transaction.apply(preflight)
        check(transaction.verify().isEmpty()) { "verify failed ${transaction.id}" }
        println("VERIFY_OK")
    }
}
