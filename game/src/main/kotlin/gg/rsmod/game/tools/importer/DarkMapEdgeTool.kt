package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * KOUREND-RESTEN-2512: a black, closed map square beside an imported dungeon. Where no square lies next to a cave OSRS shows its black
 * background and rev 667 the light sky (seen 25-12 at the entrance of the Woodcutting Guild dungeon, 1596,9900: a pale plane from x 1600 on).
 * Only squares this cache does not have are made: every tile the plain black floor 51, blocked, no objects.
 *
 * Usage: `plan | apply`. Run it after region batch 'kourend-dungeons'; it adds the zero key of each new square like that import does.
 */
object DarkMapEdgeTool {
    private const val BLACK = 51
    private val OWN = OsrsRegionImportTool.BATCHES.getValue("kourend-dungeons").squares

    fun square(): Rev667TileMap =
        Rev667TileMap().also { map ->
            for (x in 0 until 64) for (z in 0 until 64) map.tiles[0][x][z].let {
                it.overlayId = BLACK + 1
                it.flags = 1
                it.height = 1
            }
        }

    /** The squares north, south, east and west of the dungeons that do not exist here yet. */
    fun edges(exists: (Int) -> Boolean): List<Int> = OWN.flatMap { listOf(it - 256, it + 256, it - 1, it + 1) }.distinct().filter { it !in OWN && !exists(it) }.sorted()

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = when (args.firstOrNull()) { "plan" -> false; "apply" -> true; else -> error("Usage: plan | apply") }
        val cache = RspsPaths.data("cache")
        val library = CacheLibrary(cache)
        val squares: List<Int>
        val mutations = ArrayList<CacheMutation>()
        try {
            val maps = library.index(Rev667RegionProbeTool.MAP_INDEX)
            squares = edges { maps.archive("m${it shr 8}_${it and 0xFF}") != null }
            var group = maps.archives().maxOf { it.id } + 1
            val tiles = Rev667TileCodec.encode(square())
            squares.forEach { square ->
                val name = "${square shr 8}_${square and 0xFF}"
                mutations += CacheMutation(Rev667RegionProbeTool.MAP_INDEX, group++, 0, tiles, "dark edge m$name", groupName = "m$name")
                mutations += CacheMutation(Rev667RegionProbeTool.MAP_INDEX, group++, 0, byteArrayOf(0), "dark edge l$name (no objects)", groupName = "l$name")
            }
        } finally {
            library.close()
        }
        println("DARK_EDGE squares=$squares")
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(listOf(cache, RspsPaths.root("file-server/cache")), mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if (!apply) return
        val result = transaction.apply(preflight)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        squares.forEach { OsrsRegionImportTool.zeroXteaKey(it) }
        println("DARK_EDGE transaction=${result.transactionId} applied=${result.applied} verified=true")
    }
}
