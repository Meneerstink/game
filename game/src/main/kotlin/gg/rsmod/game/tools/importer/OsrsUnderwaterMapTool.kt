package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.ByteArrayOutputStream

/**
 * Gives every map square with water its underwater terrain (`um<x>_<z>`). The client draws water as a surface over that
 * terrain; a square without one shows its water white (OSRS-GEBIED-FLIKKER-2412, all of Kourend; the same bug as the
 * Skilling Basement's pond, see [AfkBasementMapTool.underwater]). OSRS has no such maps, so imported squares lack them.
 *
 * The depths follow the original inland squares: 2 at the bank, 4 deeper per tile, 16 (the most used depth) at most,
 * measured across square borders so neighbouring squares meet. Squares that already have a map are never touched.
 *
 * Usage: `java -cp <game classes + lib> gg.rsmod.game.tools.importer.OsrsUnderwaterMapTool plan|apply`
 */
object OsrsUnderwaterMapTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")

    /** The water textures the original underwater squares lie under (137 = the green swamp water, overlay 6). */
    val WATER_TEXTURES = setOf(137, 651, 668, 669, 670)

    /** Stored ids (definition + 1): riverbed underlay 54, the most used one, and the hidden overlay 41. */
    const val BED_UNDERLAY = 55
    const val HIDDEN_OVERLAY = 42

    const val BANK_DEPTH = 2
    const val DEPTH_STEP = 4
    const val MAX_DEPTH = 16
    private const val REACH = 4

    /**
     * One square's bytes. [water] answers for local tiles, also outside 0..63 (the neighbours); null = no map there,
     * which counts as water so the sea does not get a bank along the edge of the world.
     */
    fun underwater(water: (Int, Int) -> Boolean?): ByteArray {
        val out = ByteArrayOutputStream()
        for (lx in 0 until 64) for (lz in 0 until 64) {
            if (water(lx, lz) == true) {
                out.write(81 + BED_UNDERLAY)
            } else {
                out.write(2)
                out.write(HIDDEN_OVERLAY)
                out.write(81 + BED_UNDERLAY)
            }
            val depth = depth(lx, lz, water)
            if (depth > 0) {
                out.write(1)
                out.write(depth)
            } else {
                out.write(0)
            }
        }
        return out.toByteArray()
    }

    /** The depth of a tile's south-west corner: it touches the 4 tiles around it. 0 = no water touches it. */
    fun depth(lx: Int, lz: Int, water: (Int, Int) -> Boolean?): Int {
        val touches = (lx - 1..lx).any { x -> (lz - 1..lz).any { z -> water(x, z) == true } }
        if (!touches) return 0
        for (ring in 0 until REACH) {
            val dry = (lx - 1 - ring..lx + ring).any { x -> (lz - 1 - ring..lz + ring).any { z -> water(x, z) == false } }
            if (dry) return minOf(MAX_DEPTH, BANK_DEPTH + DEPTH_STEP * ring)
        }
        return MAX_DEPTH
    }

    fun plan(): List<CacheMutation> {
        val library = CacheLibrary(GAME_CACHE)
        try {
            val maps = library.index(Rev667RegionProbeTool.MAP_INDEX)
            val overlays = library.index(Rev667RegionProbeTool.CONFIG_INDEX).archive(OVERLAY_GROUP)!!.fileIds().toList()
            val waterIds =
                overlays.filter { id ->
                    val data = library.data(Rev667RegionProbeTool.CONFIG_INDEX, OVERLAY_GROUP, id) ?: return@filter false
                    runCatching { Rev667FloorCodec.decodeOverlay(data).texture in WATER_TEXTURES }.getOrDefault(false)
                }.map { it + 1 }.toSet()
            val squares = HashMap<Pair<Int, Int>, Array<BooleanArray>?>()
            fun square(x: Int, z: Int): Array<BooleanArray>? =
                squares.getOrPut(x to z) {
                    val group = maps.archive("m${x}_$z") ?: return@getOrPut null
                    val data = library.data(Rev667RegionProbeTool.MAP_INDEX, group.id, 0) ?: return@getOrPut null
                    val tiles = Rev667TileCodec.decode(data).tiles[0]
                    Array(64) { lx -> BooleanArray(64) { lz -> (tiles[lx][lz].overlayId and 0xFF) in waterIds } }
                }
            var next = (maps.archiveIds().maxOrNull() ?: -1) + 1
            val mutations = ArrayList<CacheMutation>()
            for (x in 0 until 128) for (z in 0 until 256) {
                if (maps.archive("m${x}_$z") == null || maps.archive("um${x}_$z") != null) continue
                val own = square(x, z) ?: continue
                val count = own.sumOf { row -> row.count { it } }
                if (count == 0) continue
                val bytes =
                    underwater { lx, lz ->
                        square(x + Math.floorDiv(lx, 64), z + Math.floorDiv(lz, 64))?.let { it[Math.floorMod(lx, 64)][Math.floorMod(lz, 64)] }
                    }
                println("UNDERWATER um${x}_$z group=$next water=$count bytes=${bytes.size}")
                mutations += CacheMutation(Rev667RegionProbeTool.MAP_INDEX, next++, 0, bytes, "underwater terrain um${x}_$z", groupName = "um${x}_$z")
            }
            return mutations
        } finally {
            library.close()
        }
    }

    private const val OVERLAY_GROUP = 4

    @JvmStatic
    fun main(args: Array<String>) {
        val apply =
            when (args.firstOrNull()) {
                "plan" -> false
                "apply" -> true
                else -> error("Usage: plan | apply")
            }
        val mutations = plan()
        println("UNDERWATER squares=${mutations.size}")
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if (!apply) return
        val result = transaction.apply(preflight)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("UNDERWATER transaction=${result.transactionId} applied=${result.applied} skipped=${result.skipped} verified=true")
    }
}
