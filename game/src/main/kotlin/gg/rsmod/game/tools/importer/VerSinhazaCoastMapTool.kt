package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SPELER-20270102-19 (owner 2027-01-02: "de worldmap bij ver sinhaza en meiyerditch niet netjes", his approval of the picture the same night).
 * Ver Sinhaza stood on the world map as one loose OSRS square: black south and east of it, the sea cut off in a straight line, and the west wing
 * of the theatre on Meiyerditch's square still the rev-667 one. WORLD MAP ONLY, like [DesertWorldMapTool]: no landscape, no collision.
 *  - 57_49, 58_49, 58_50: new, drawn from the OSRS squares;
 *  - 57_50 (Ver Sinhaza): floors and walls of OSRS, our own icons and map scenes stay;
 *  - 56_49, 56_50 (Meiyerditch): only the strip of the west wing and the wall into the sea ([OSRS_BOXES] without [OWN_BOXES]);
 *  - 57_51: our own forest stays, only our sea up to z 3290 takes the OSRS coast.
 *
 * Usage: VerSinhazaCoastMapTool plan|apply
 */
object VerSinhazaCoastMapTool {
    val NEW = listOf(57 to 49, 58 to 49, 58 to 50)
    val CHANGED = listOf(56 to 49, 56 to 50, 57 to 50, 57 to 51)

    /** minX, minZ, maxX, maxZ: where OSRS is drawn on a square that has a record. */
    val OSRS_BOXES = listOf(intArrayOf(3629, 3136, 3647, 3241), intArrayOf(3648, 3200, 3711, 3263))

    /** Two Meiyerditch houses inside the strip: the same in OSRS, they keep our floor. */
    val OWN_BOXES = listOf(intArrayOf(3629, 3234, 3639, 3241), intArrayOf(3629, 3195, 3632, 3209))
    val COAST_BOX = intArrayOf(3648, 3264, 3711, 3290)

    /** Two OSRS docks (Sailing) without a boat in our game. */
    val DOCKS = listOf(intArrayOf(3681, 3168, 3688, 3179), intArrayOf(3652, 3278, 3672, 3290))

    private const val SEA = DesertWorldMapTool.SEA_OVERLAY + 1

    private fun List<IntArray>.holds(x: Int, z: Int) = any { x in it[0]..it[2] && z in it[1]..it[3] }

    private fun wall(type: Int) = type == 0 || type == 2 || type == 3 || type == 9

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = (args.getOrNull(0) ?: "plan").removePrefix("--")
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply (or --apply, as the live train passes it)" }
        val mutations = ArrayList<CacheMutation>()
        val modernKeys = ModernRegionProbeTool.loadKeys(File(FeroxImportTool.MODERN_KEYS))
        ModernCacheReader(File(FeroxImportTool.MODERN_CACHE)).use { modern ->
            val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
            try {
                val keys = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))
                val def = FeroxWorldMapTool.objectDefs(library)
                val worldMap = library.index(FeroxWorldMapTool.WORLD_MAP_INDEX)
                val mainGroup = worldMap.archive("main") ?: error("world map group main missing")
                val areaFile = mainGroup.file("area") ?: error("main/area missing")
                val current = library.data(FeroxWorldMapTool.WORLD_MAP_INDEX, mainGroup.id, areaFile.id) ?: error("main/area unreadable")
                val area = FeroxWorldMapTool.parse(current)
                check(NEW.all { (x, z) -> x <= area.records.maxOf { it.x } && z in area.records.minOf { it.z }..area.records.maxOf { it.z } }) { "outside the map box" }

                val underlays = modern.files(2, 1).mapValues { ModernFloorDefs.decodeUnderlay(it.value) }
                val overlays = modern.files(2, 4).mapValues { ModernFloorDefs.decodeOverlay(it.value) }
                val modernLocs = modern.files(2, 6)
                val localUnderlays = FeroxImportTool.decodeLocalFloors(library, Rev667RegionProbeTool.UNDERLAY_GROUP) { Rev667FloorCodec.decodeUnderlay(it).rgb }
                val localOverlays = FeroxImportTool.decodeLocalFloors(library, Rev667RegionProbeTool.OVERLAY_GROUP) { Rev667FloorCodec.decodeOverlay(it) }
                val underlayOf = HashMap<Int, Int>()
                val overlayOf = HashMap<Int, Int>()

                fun underlay(v: Int): Int =
                    underlayOf.getOrPut(v) {
                        val rgb = underlays[v - 1]?.rgb ?: return@getOrPut 0
                        localUnderlays.minByOrNull { Rev667FloorCodec.colourDistance(it.value, rgb) }!!.key + 1
                    }

                fun overlay(v: Int): Int =
                    overlayOf.getOrPut(v) {
                        val d = overlays[v - 1] ?: return@getOrPut 0
                        if (d.texture == 1 || d.texture in 130..149 || v - 1 in DesertWorldMapTool.SEA_PLAIN) return@getOrPut SEA
                        if (d.rgb == 0xFF00FF && d.texture == -1) return@getOrPut 0
                        FeroxImportTool.bestOverlay(d, if (d.texture == -1) localOverlays.filterValues { it.texture == -1 }.ifEmpty { localOverlays } else localOverlays) + 1
                    }

                // Stand-ins, as in DesertWorldMapTool: a plain wall, a door, and one loc per map scene.
                val (_, sophanem) = FeroxWorldMapTool.landscape(library, keys, 51, 43)
                val walls = sophanem.filter { it.type == 0 && it.plane == 0 }.groupingBy { it.id }.eachCount().entries.sortedByDescending { it.value }
                val plainWall = walls.first { e -> def(e.key)?.let { d -> d.options.all { it.isNullOrEmpty() || it == "null" } && d.mapScene == -1 && d.mapElement == -1 } == true }.key
                val doorWall = walls.firstOrNull { e -> def(e.key)?.options?.any { it == "Open" } == true }?.key ?: plainWall
                val sceneLoc = HashMap<Int, Int>()
                val wanted = OsrsMapIconTable.SCENE_TO_MSI.values.toSet()
                for (group in library.index(FeroxWorldMapTool.LOC_INDEX).archiveIds()) {
                    for (file in 0 until 256) {
                        val d = def((group shl 8) or file) ?: continue
                        if (d.mapScene in wanted && d.mapElement == -1 && d.mapScene !in sceneLoc) sceneLoc[d.mapScene] = (group shl 8) or file
                    }
                    if (sceneLoc.size == wanted.size) break
                }

                fun osrs(x: Int, z: Int): Pair<Rev667TileMap, List<Rev667Loc>> {
                    val region = (x shl 8) or z
                    val source = ModernRegion.load(modern, region, modernKeys[region])
                    val tiles = Rev667TileMap()
                    for (lx in 0 until 64) for (lz in 0 until 64) {
                        val s = if ((source.tiles[1][lx][lz].settings and 2) != 0) source.tiles[1][lx][lz] else source.tiles[0][lx][lz]
                        val t = tiles.tiles[0][lx][lz]
                        if (DOCKS.holds(x * 64 + lx, z * 64 + lz) && (source.tiles[1][lx][lz].settings and 2) != 0) {
                            t.overlayId = SEA
                            continue
                        }
                        t.overlayShape = s.overlayPath
                        t.overlayRotation = s.overlayRotation
                        t.overlayId = if (s.overlayId != 0) overlay(s.overlayId) else 0
                        t.underlayId = if (s.underlayId != 0) underlay(s.underlayId) else 0
                    }
                    val locs = ArrayList<Rev667Loc>()
                    source.locs.filter { it.plane == 0 || (it.plane == 1 && (source.tiles[1][it.localX][it.localZ].settings and 2) != 0) }.forEach { l ->
                        if (DOCKS.holds(x * 64 + l.localX, z * 64 + l.localZ)) return@forEach
                        val md = modernLocs[l.id]?.let { ModernObjectDef.decode(l.id, it) } ?: return@forEach
                        val id = when {
                            wall(l.type) -> if (md.options.any { it == "Open" }) doorWall else plainWall
                            l.type == 1 -> return@forEach
                            else -> OsrsMapIconTable.SCENE_TO_MSI[md.mapSceneId]?.let { sceneLoc[it] } ?: return@forEach
                        }
                        locs += Rev667Loc(id, l.localX, l.localZ, 0, l.type, l.rotation)
                    }
                    return tiles to locs
                }

                fun copy(from: Rev667TileMap, to: Rev667TileMap, lx: Int, lz: Int) {
                    val s = from.tiles[0][lx][lz]
                    val t = to.tiles[0][lx][lz]
                    t.overlayId = s.overlayId; t.overlayShape = s.overlayShape; t.overlayRotation = s.overlayRotation; t.underlayId = s.underlayId
                }

                /** Our square with the OSRS one drawn where this coast wants it. */
                fun changed(x: Int, z: Int, record: ByteArray): ByteArray {
                    // The record as it is now: from the plain landscape, or with the flagged upper floors lowered.
                    fun land(lower: Boolean) = FeroxWorldMapTool.landscape(library, keys, x, z).also { if (lower) NecropolisWorldMapTool.lowerFlaggedFloors(it.first) }
                    fun isRecord(l: Pair<Rev667TileMap, List<Rev667Loc>>) = FeroxWorldMapTool.encodeSquare(x, z, l.first, l.second, area, def).contentEquals(record)
                    val plain = land(false)
                    val lowered = !isRecord(plain)
                    val (own, ownLocs) = if (lowered) land(true) else plain
                    val same = isRecord(own to ownLocs)
                    val (theirs, theirLocs) = osrs(x, z)
                    val taken = Array(64) { BooleanArray(64) }
                    for (lx in 0 until 64) for (lz in 0 until 64) {
                        val wx = x * 64 + lx
                        val wz = z * 64 + lz
                        val coast = listOf(COAST_BOX).holds(wx, wz) && own.tiles[0][lx][lz].overlayId == SEA && theirs.tiles[0][lx][lz].overlayId != SEA
                        taken[lx][lz] = coast || (OSRS_BOXES.holds(wx, wz) && !OWN_BOXES.holds(wx, wz))
                        if (taken[lx][lz]) copy(theirs, own, lx, lz)
                    }
                    // Ours goes where OSRS is drawn, except an object that carries a map icon.
                    val keep = ownLocs.filter { l -> !taken[l.localX][l.localZ] || (!wall(l.type) && (def(l.id)?.mapElement ?: -1) != -1) }
                    val locs = keep + theirLocs.filter { taken[it.localX][it.localZ] }
                    println("square ${x}_$z: record equals our landscape=$same (lowered=$lowered), ${taken.sumOf { r -> r.count { it } }} tiles of OSRS, locs ${ownLocs.size} -> ${locs.size}")
                    return FeroxWorldMapTool.encodeSquare(x, z, own, locs, area, def)
                }

                val out = ByteArrayOutputStream(current.size + 65536)
                var copied = 0
                var found = 0
                area.records.filter { r -> (CHANGED + NEW).any { (x, z) -> r.x == x && r.z == z } }.sortedBy { it.start }.forEach { r ->
                    check(r.square) { "square ${r.x}_${r.z} is stored as chunks" }
                    out.write(current, copied, r.start - copied)
                    if (r.x to r.z in NEW) {
                        val (tiles, locs) = osrs(r.x, r.z)
                        out.write(FeroxWorldMapTool.encodeSquare(r.x, r.z, tiles, locs, area, def))
                    } else {
                        found++
                        out.write(changed(r.x, r.z, current.copyOfRange(r.start, r.end)))
                    }
                    copied = r.end
                }
                check(found == CHANGED.size) { "records found: $found of ${CHANGED.size}" }
                out.write(current, copied, current.size - copied)
                val missing = NEW.filter { (x, z) -> area.records.none { it.x == x && it.z == z } }
                missing.forEach { (x, z) ->
                    val (tiles, locs) = osrs(x, z)
                    out.write(FeroxWorldMapTool.encodeSquare(x, z, tiles, locs, area, def))
                    println("square ${x}_$z: NEW, locs=${locs.size}")
                }
                val updated = out.toByteArray()
                check(FeroxWorldMapTool.parse(updated).records.size == area.records.size + missing.size) { "record count changed" }
                if (!updated.contentEquals(current)) {
                    mutations += CacheMutation(FeroxWorldMapTool.WORLD_MAP_INDEX, mainGroup.id, areaFile.id, updated, "SPELER-20270102-19 world map: the coast of Ver Sinhaza", CacheItemProbeTool.sha1(current))
                }
            } finally {
                library.close()
            }
        }
        if (mutations.isEmpty()) return println("NOTHING_TO_DO")
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (mode == "plan") return println("DRY_RUN transaction=${transaction.id} mutations=${mutations.size}")
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("APPLIED transaction=${applied.transactionId} writes=${applied.applied} skipped=${applied.skipped} VERIFY_OK")
    }
}
