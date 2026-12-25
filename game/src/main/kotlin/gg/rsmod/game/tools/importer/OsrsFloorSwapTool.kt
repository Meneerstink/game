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
 * [OsrsUnderwaterMapTool]: the swamp water comes back here. It also puts back the hidden floors, see [hidden].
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

    /**
     * ZULRAH-GEBIED-CONTROLE-2412/02: the 'boss-zulrah' import laid swamp water where OSRS has plain sea (its hidden sailing overlays
     * 579 / 582, overlay 5 before that), a dark rectangle in the sea on the world map. OSRS sea on our swamp water 84 = the sea 111 around it.
     */
    val ZULRAH_SQUARES = listOf(8751, 9007)
    private const val OSRS_SEA = 5
    private const val SWAMP_WATER = 84
    private const val SEA = 111

    fun sea(osrsStored: Int, ourStored: Int): Int? = if (osrsStored == OSRS_SEA + 1 && ourStored == SWAMP_WATER + 1) SEA + 1 else null

    /**
     * The imports left out the OSRS "hidden" floors (ff00ff, no texture), so our bare ground lay through the lava, water and rock
     * models that OSRS puts there: the pools of Mount Karuulm were gone and the ground of Lovakengj flickered while the camera turned
     * (OSRS-GEBIED-FLIKKER-2412, 1485,3833). Rev 667 has the same floors, each with the colour OSRS gives the minimap.
     *
     * [ours] = our hidden overlays, stored id -> minimap colour (-1 = none). A colour we lack takes the nearest one.
     */
    fun hidden(osrsMinimap: Int, ours: Map<Int, Int>): Int {
        if (osrsMinimap == -1) return ours.entries.first { it.value == -1 }.key
        fun distance(rgb: Int) = listOf(16, 8, 0).sumOf { s -> (((rgb shr s) and 0xFF) - ((osrsMinimap shr s) and 0xFF)).let { it * it } }
        return ours.entries.filter { it.value != -1 }.minWithOrNull(compareBy({ distance(it.value) }, { it.key }))!!.key
    }

    private const val HIDDEN = 0xFF00FF

    /**
     * Chasms (the railway bridges at 1272,3449 and 1431,3668): hidden floors with nothing under them. OSRS shows its black background there,
     * rev 667 the light sky, so they become the plain black floor.
     */
    val CHASMS = setOf(58, 91)
    private const val BLACK = 51

    /** The plain hidden floor: the solid rock round the caves, again nothing under it. Our ground covers that sky, so it stays. */
    private const val ROCK = 41

    fun chasm(osrsStored: Int): Int? = if (osrsStored - 1 in CHASMS) BLACK + 1 else null

    val BATCHES = listOf("kourend-kebos", "karuulm-dungeon", "kourend-catacombs", "warrens", "lizardman-caves", "kourend-dungeons")

    fun plan(): List<CacheMutation> {
        val library = CacheLibrary(GAME_CACHE)
        try {
            val overlays =
                library.index(Rev667RegionProbeTool.CONFIG_INDEX).archive(OVERLAY_GROUP)!!.fileIds().associate { id ->
                    id + 1 to Rev667FloorCodec.decodeOverlay(library.data(Rev667RegionProbeTool.CONFIG_INDEX, OVERLAY_GROUP, id)!!)
                }
            val textures = overlays.mapValues { it.value.texture }
            val ourHidden = overlays.filterValues { it.rgb == HIDDEN && it.texture == -1 && !it.occludes }.mapValues { it.value.blendRgb }
            SWAPS.values.forEach { check(it + 1 in textures && textures[it + 1] !in WRONG_TEXTURES) { "overlay $it is no replacement" } }
            val keys = ModernRegionProbeTool.loadKeys(File(SOURCE_KEYS))
            val counts = sortedMapOf<String, Int>()
            val mutations = ArrayList<CacheMutation>()
            ModernCacheReader(File(SOURCE_CACHE)).use { reader ->
                val osrsHidden =
                    reader.files(Rev667RegionProbeTool.CONFIG_INDEX, OVERLAY_GROUP).mapValues { ModernFloorDefs.decodeOverlay(it.value) }
                        .filter { (id, def) -> id != ROCK && def.rgb == HIDDEN && def.texture == -1 }.entries.associate { (id, def) -> id + 1 to hidden(def.secondaryRgb, ourHidden) }
                for (square in BATCHES.flatMap { OsrsRegionImportTool.BATCHES.getValue(it).squares }.distinct() + ZULRAH_SQUARES) {
                    val name = "m${square shr 8}_${square and 0xFF}"
                    val group = requireNotNull(library.index(Rev667RegionProbeTool.MAP_INDEX).archive(name)) { "$name missing" }
                    val current = library.data(Rev667RegionProbeTool.MAP_INDEX, group.id, 0)!!
                    val map = Rev667TileCodec.decode(current)
                    val source = ModernRegion.load(reader, square, keys[square]).tiles
                    var changed = 0
                    for (level in 0 until 4) for (x in 0 until 64) for (z in 0 until 64) {
                        val tile = map.tiles[level][x][z]
                        val stored = tile.overlayId and 0xFF
                        val osrs = source[level][x][z]
                        val target =
                            when {
                                square in ZULRAH_SQUARES -> sea(osrs.overlayId, stored)
                                stored == 0 -> (chasm(osrs.overlayId) ?: osrsHidden[osrs.overlayId]).takeIf { tile.underlayId != 0 }
                                else -> swap(osrs.overlayId, textures[stored])
                            } ?: continue
                        counts.merge("osrs ${osrs.overlayId - 1}: ${stored - 1} -> ${target - 1}", 1, Int::plus)
                        tile.overlayId = target
                        if (stored == 0) {
                            tile.overlayShape = osrs.overlayPath
                            tile.overlayRotation = osrs.overlayRotation
                        }
                        changed++
                    }
                    if (changed == 0) continue
                    println("FLOOR $name tiles=$changed")
                    mutations +=
                        CacheMutation(
                            Rev667RegionProbeTool.MAP_INDEX, group.id, 0, Rev667TileCodec.encode(map), "$name: the floors of OSRS",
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
