package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File

/** Replaces the ornamental lookalike assigned to the Wilderness house template's rock floor. */
object WildernessHouseFloorRepairTool {
    private const val SQUARE = 8302
    private const val ORNAMENT = 103
    private const val ROCK = 144

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 2 && args[0] in setOf("plan", "apply")) {
            "Usage: plan|apply <OpenRS2-2499-cache-directory>"
        }
        val targets = listOf(RspsPaths.data("cache"), RspsPaths.root("file-server/cache"))
        val mutation = ModernCacheReader(File(args[1])).use { modern ->
            val source = ModernRegion.load(modern, SQUARE, null).tiles
            val rock = ModernFloorDefs.decodeUnderlay(modern.files(2, 1).getValue(ROCK))
            val cache = CacheLibrary(targets.first())
            try {
                val localFloors = FeroxImportTool.decodeLocalFloors(cache, Rev667RegionProbeTool.UNDERLAY_GROUP, Rev667FloorCodec::decodeUnderlay)
                check(localFloors.getValue(ROCK).rgb == rock.rgb && localFloors.getValue(ROCK).texture == 424)
                check(localFloors.getValue(ORNAMENT).rgb == rock.rgb && localFloors.getValue(ORNAMENT).texture == 681)
                val archive = cache.index(Rev667RegionProbeTool.MAP_INDEX).archive("m32_110") ?: error("Missing local square $SQUARE")
                val original = archive.file(0)?.data ?: error("Empty local square $SQUARE")
                val map = Rev667TileCodec.decode(original)
                check(Rev667TileCodec.encode(map).contentEquals(original)) { "m32_110 tile round-trip failed" }
                var replaced = 0
                for (plane in source.indices) for (x in source[plane].indices) for (z in source[plane][x].indices) {
                    if (source[plane][x][z].underlayId != ROCK + 1) continue
                    val tile = map.tiles[plane][x][z]
                    if (tile.underlayId != ORNAMENT + 1) continue
                    tile.underlayId = ROCK + 1
                    replaced++
                }
                println("m32_110 definition $ORNAMENT -> $ROCK: $replaced tiles")
                if (replaced == 0) return
                CacheMutation(Rev667RegionProbeTool.MAP_INDEX, archive.id, 0, Rev667TileCodec.encode(map),
                    "m32_110 Wilderness house rock underlay $ORNAMENT -> $ROCK ($replaced tiles), OSRS m32_110", CacheItemProbeTool.sha1(original))
            } finally {
                cache.close()
            }
        }
        val transaction = CacheTransaction(targets, listOf(mutation), journalRoot = File(RspsPaths.root("import-journal")))
        val preflight = transaction.preflight()
        preflight.forEach(::println)
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { "Cache preflight failed: $errors" }
        if (args[0] == "plan") return
        transaction.apply(preflight)
        val mismatches = transaction.verify()
        check(mismatches.isEmpty()) { "Cache verification failed: $mismatches" }
        println("VERIFY_OK transaction=${transaction.id} journal=${transaction.journalDir}")
    }
}
