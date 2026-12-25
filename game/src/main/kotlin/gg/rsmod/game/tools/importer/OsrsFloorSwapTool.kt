package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File

/**
 * Replaces the imported Kourend/Kebos floors that landed on the rev-667 textures 17 (pale lilac) and 493 (white with blue
 * drops): the nearest-colour match ignores textures, so OSRS's plain black floor 36 became our 38 and showed as white holes
 * in the rock of Lizardman Canyon (OSRS-GEBIED-FLIKKER-2412). Only the floor id of those tiles changes; the choice per OSRS
 * floor follows the earlier repairs ('cox-map-floors' 36 -> 51, 'cox-entrance-water' 6 -> 6, 'watson-floor' 51 -> 212).
 *
 * Usage: `java -cp <game classes + lib> gg.rsmod.game.tools.importer.OsrsFloorSwapTool plan|apply`. Run it before
 * [OsrsUnderwaterMapTool]: the swamp water comes back here.
 */
object OsrsFloorSwapTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private val SOURCE_CACHE = RspsPaths.root("import-source/openrs2-1884/extract/cache")
    private val SOURCE_KEYS = RspsPaths.root("import-source/openrs2-1884/keys.json")
    private const val OVERLAY_GROUP = 4

    val WRONG_TEXTURES = setOf(17, 493)

    /** OSRS overlay definition -> our overlay definition, for tiles that now lie on one of [WRONG_TEXTURES]. */
    val SWAPS =
        mapOf(
            36 to 51, // plain black
            6 to 6, // swamp water (OSRS texture 25)
            51 to 212, // wooden floor (OSRS texture 51 = our 1426)
            4 to 97, // planks (OSRS texture 3)
            173 to 102, // grey stone slabs (OSRS texture 43)
            71 to 33, 85 to 33, // dark red 660000 / 2d0000
            133 to 133, // 404044, the same colour
            113 to 107, // 403810
            138 to 0, // 2e2e2e
            161 to 1, // 435541
        )

    /** The new stored overlay id (definition + 1) of a tile, or null when it stays. */
    fun swap(osrsStored: Int, ourTexture: Int?): Int? {
        if (ourTexture !in WRONG_TEXTURES || osrsStored <= 0) return null
        return requireNotNull(SWAPS[osrsStored - 1]) { "OSRS overlay ${osrsStored - 1} lies on texture $ourTexture and has no replacement" } + 1
    }

    val BATCHES = listOf("kourend-kebos", "karuulm-dungeon", "kourend-catacombs", "warrens", "lizardman-caves")

    fun plan(): List<CacheMutation> {
        val library = CacheLibrary(GAME_CACHE)
        try {
            val textures =
                library.index(Rev667RegionProbeTool.CONFIG_INDEX).archive(OVERLAY_GROUP)!!.fileIds().associate { id ->
                    id + 1 to Rev667FloorCodec.decodeOverlay(library.data(Rev667RegionProbeTool.CONFIG_INDEX, OVERLAY_GROUP, id)!!).texture
                }
            SWAPS.values.forEach { check(it + 1 in textures && textures[it + 1] !in WRONG_TEXTURES) { "overlay $it is no replacement" } }
            val keys = ModernRegionProbeTool.loadKeys(File(SOURCE_KEYS))
            val counts = sortedMapOf<String, Int>()
            val mutations = ArrayList<CacheMutation>()
            ModernCacheReader(File(SOURCE_CACHE)).use { reader ->
                for (square in BATCHES.flatMap { OsrsRegionImportTool.BATCHES.getValue(it).squares }.distinct()) {
                    val name = "m${square shr 8}_${square and 0xFF}"
                    val group = requireNotNull(library.index(Rev667RegionProbeTool.MAP_INDEX).archive(name)) { "$name missing" }
                    val current = library.data(Rev667RegionProbeTool.MAP_INDEX, group.id, 0)!!
                    val map = Rev667TileCodec.decode(current)
                    val source = ModernRegion.load(reader, square, keys[square]).tiles
                    var changed = 0
                    for (level in 0 until 4) for (x in 0 until 64) for (z in 0 until 64) {
                        val tile = map.tiles[level][x][z]
                        val stored = tile.overlayId and 0xFF
                        val target = swap(source[level][x][z].overlayId, textures[stored]) ?: continue
                        counts.merge("osrs ${source[level][x][z].overlayId - 1}: ${stored - 1} -> ${target - 1}", 1, Int::plus)
                        tile.overlayId = target
                        changed++
                    }
                    if (changed == 0) continue
                    println("FLOOR $name tiles=$changed")
                    mutations +=
                        CacheMutation(
                            Rev667RegionProbeTool.MAP_INDEX, group.id, 0, Rev667TileCodec.encode(map), "$name: floors off the textures 17/493",
                            expectedCurrentSha1 = CacheItemProbeTool.sha1(current),
                        )
                }
            }
            counts.forEach { (pair, count) -> println("SWAP $pair x$count") }
            return mutations
        } finally {
            library.close()
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply =
            when (args.firstOrNull()) {
                "plan" -> false
                "apply" -> true
                else -> error("Usage: plan | apply")
            }
        val mutations = plan()
        println("FLOOR_SWAP squares=${mutations.size}")
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if (!apply) return
        val result = transaction.apply(preflight)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("FLOOR_SWAP transaction=${result.transactionId} applied=${result.applied} skipped=${result.skipped} verified=true")
    }
}
