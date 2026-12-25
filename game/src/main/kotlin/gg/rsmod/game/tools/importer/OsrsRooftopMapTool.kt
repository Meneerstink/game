package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File

/**
 * OSRS rooftop agility courses on OUR city maps (DONOR-2312-667-EN-SYSTEMEN, rooftop agility). Measured 2026-12-25 against cache 2686: in Varrock,
 * Seers' Village, Pollnivneach and Rellekka the rev-667 houses stand on the same tiles as in OSRS, so the city stays as it is and only the
 * course is added:
 * - the course locs of `importer/rooftop_locs.tsv` (obstacles, ropes, planks, railings, blocking walls); the loc types come from
 *   `OsrsLocImportTool rooftops`, a loc of [NATIVE_LOCS] is the same object in both caches;
 * - on planes 1-3 of the course rectangle the OSRS tile height, the blocked flag and the invisible roof floor (overlay ff00ff, the same ids in
 *   both caches), so a player stands on the roof and cannot walk off it. Plane 0 and every visible floor stay ours.
 * Runs again without a difference on a square it already did.
 *
 * Usage: `<plan|apply>`
 */
object OsrsRooftopMapTool {
    class Course(
        val name: String,
        /** minX, minZ, maxX, maxZ. */
        val rect: IntArray,
    )

    val COURSES =
        listOf(
            Course("Varrock", intArrayOf(3180, 3380, 3242, 3421)),
            Course("Seers", intArrayOf(2694, 3458, 2732, 3500)),
            Course("Pollnivneach", intArrayOf(3342, 2958, 3374, 3006)),
            Course("Rellekka", intArrayOf(2612, 3646, 2668, 3687)),
        )

    /**
     * The same loc in both caches: tropical tree (trunk, middle, top, leaves) and the furniture of Pollnivneach's upper floors, which OSRS moved
     * out of the way of the course (chair, stool, table, basket, potted plant, plant, dye pots).
     */
    val NATIVE_LOCS = setOf(1326, 1327, 1328, 1329, 385, 598, 602, 1092, 1102, 1158, 6237, 6254, 9083)

    private const val BLOCKED = 1
    private const val HIDDEN_RGB = 0xFF00FF

    class Placement(
        val add: Boolean,
        val course: String,
        val loc: Int,
        val x: Int,
        val z: Int,
        val plane: Int,
        val type: Int,
        val rotation: Int,
    )

    fun placements(): List<Placement> =
        OsrsRooftopMapTool::class.java.getResourceAsStream("/importer/rooftop_locs.tsv")!!.bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val f = line.split('\t')
                Placement(f[0] == "+", f[1], f[2].toInt(), f[3].toInt(), f[4].toInt(), f[5].toInt(), f[6].toInt(), f[7].toInt())
            }

    /** Our tile flags with the OSRS blocked bit: the other bits (roof removal, 667's own ones) belong to our buildings. */
    fun mergeFlags(
        own: Int,
        osrs: Int,
    ): Int = (own and BLOCKED.inv()) or (osrs and BLOCKED)

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.getOrNull(0)
        require(mode in setOf("plan", "apply")) { "Usage: <plan|apply>" }
        val imported = OsrsFxImportTool.existingFx(File(OsrsItemImportTool.ASSET_MAP))
        val keys = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))
        val all = placements()
        val mutations = ArrayList<CacheMutation>()
        ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { modern ->
            val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
            try {
                val maps = library.index(FeroxImportTool.MAP_INDEX)
                val localTypes = Rev667RegionProbeTool.locTypes(library)
                val modernOverlays = modern.files(2, 4).mapValues { ModernFloorDefs.decodeOverlay(it.value) }
                val localOverlays = FeroxImportTool.decodeLocalFloors(library, Rev667RegionProbeTool.OVERLAY_GROUP) { Rev667FloorCodec.decodeOverlay(it) }

                fun hiddenInBoth(tileValue: Int) =
                    modernOverlays[tileValue - 1]?.let { it.rgb == HIDDEN_RGB && it.texture == -1 } == true && localOverlays[tileValue - 1]?.let { it.rgb == HIDDEN_RGB && it.texture == -1 } == true
                val squares = COURSES.flatMap { c -> ((c.rect[0] shr 6)..(c.rect[2] shr 6)).flatMap { x -> ((c.rect[1] shr 6)..(c.rect[3] shr 6)).map { z -> (x shl 8) or z } } }.distinct().sorted()
                squares.forEach { square ->
                    val baseX = (square ushr 8) shl 6
                    val baseZ = (square and 0xFF) shl 6
                    val key = keys[square]
                    val mapArchive = maps.archive(OsrsRegionImportTool.mapName(square)) ?: error("map $square missing")
                    val locArchive = maps.archive(OsrsRegionImportTool.locName(square), key) ?: error("locs $square missing or unreadable")
                    val oldTiles = mapArchive.file(0)!!.data!!
                    val oldLocs = locArchive.file(0)!!.data!!
                    val osrs = ModernRegion.load(modern, square, null)

                    // ---- tiles ----
                    val tiles = Rev667TileCodec.decode(oldTiles)
                    var heights = 0
                    var flags = 0
                    var floors = 0
                    for (plane in 1 until 4) for (lx in 0 until 64) for (lz in 0 until 64) {
                        val x = baseX + lx
                        val z = baseZ + lz
                        if (COURSES.none { x in it.rect[0]..it.rect[2] && z in it.rect[1]..it.rect[3] }) continue
                        val src = osrs.tiles[plane][lx][lz]
                        val dst = tiles.tiles[plane][lx][lz]
                        if (dst.height != src.height) { dst.height = src.height; heights++ }
                        val merged = mergeFlags(dst.flags, src.settings)
                        if (dst.flags != merged) { dst.flags = merged; flags++ }
                        if (dst.overlayId == 0 && src.overlayId != 0 && hiddenInBoth(src.overlayId)) {
                            dst.overlayId = src.overlayId
                            dst.overlayShape = src.overlayPath
                            dst.overlayRotation = src.overlayRotation
                            floors++
                        }
                    }

                    // ---- locs ----
                    val locs = Rev667LocCodec.decode(oldLocs).toMutableList()
                    val before = locs.size
                    var added = 0
                    var removed = 0
                    all.filter { ((it.x shr 6) shl 8) or (it.z shr 6) == square }.forEach { p ->
                        val lx = p.x and 63
                        val lz = p.z and 63
                        if (!p.add) {
                            if (locs.removeIf { it.id == p.loc && it.localX == lx && it.localZ == lz && it.plane == p.plane && it.type == p.type }) removed++
                            return@forEach
                        }
                        check(osrs.locs.any { it.id == p.loc && it.localX == lx && it.localZ == lz && it.plane == p.plane && it.type == p.type && it.rotation == p.rotation }) {
                            "OSRS has no loc ${p.loc} at ${p.x},${p.z},${p.plane}"
                        }
                        val local = if (p.loc in NATIVE_LOCS) p.loc else imported["osrs_loc_loc:${p.loc}"] ?: error("loc ${p.loc} not imported; run OsrsLocImportTool rooftops first")
                        check(local in localTypes) { "loc ${p.loc} -> $local missing in the cache" }
                        if (locs.none { it.id == local && it.localX == lx && it.localZ == lz && it.plane == p.plane && it.type == p.type }) {
                            locs += Rev667Loc(local, lx, lz, p.plane, p.type, p.rotation)
                            added++
                        }
                    }
                    println("SQUARE $square heights=$heights flags=$flags invisible-floors=$floors locs=$before +$added -$removed")
                    val newTiles = Rev667TileCodec.encode(tiles)
                    val newLocs = Rev667LocCodec.encode(locs)
                    check(Rev667LocCodec.decode(newLocs).size == locs.size) { "loc encode/decode count mismatch in $square" }
                    if (heights + flags + floors > 0) {
                        mutations += CacheMutation(FeroxImportTool.MAP_INDEX, mapArchive.id, 0, newTiles, "rooftops tiles $square", CacheItemProbeTool.sha1(oldTiles))
                    }
                    if (added + removed > 0) {
                        mutations += CacheMutation(FeroxImportTool.MAP_INDEX, locArchive.id, 0, newLocs, "rooftops locs $square", CacheItemProbeTool.sha1(oldLocs), xtea = key)
                    }
                }
            } finally {
                library.close()
            }
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        println("PREFLIGHT transaction=${tx.id} mutations=${mutations.size} outcomes=${preflight.groupingBy { it.outcome }.eachCount()}")
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (mode == "plan") return println("PLAN_ONLY transaction=${tx.id} (nothing written)")
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK both targets hold intended bytes")
    }
}
