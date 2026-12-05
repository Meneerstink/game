package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * BEACON-ICONEN-WEG (owner ::bug 20261102-154600, 05-12): the world map half of [GeMapIconCleanupTool.BEACON_REMOVALS].
 *
 * The minimap reads the landscape, but the world map draws its own prebuilt `main/area` record per map square
 * ([FeroxWorldMapTool] explains the format), and those records still carry the nine beacon marker locs (38428, element 636) -
 * rb 05-12 10:12: grey beacon icons along the Wilderness ditch on the world map after the landscape edit.
 *
 * Safety: per square the record is rebuilt from the current landscape with the removed beacon PUT BACK (any rotation) and must
 * equal today's record byte for byte - so the only difference of the real rebuild (current landscape, no beacon) is the beacon.
 * A square where that does not hold is reported and left alone.
 *
 * Usage: java with the installDist lib folder on the class path, main gg.rsmod.game.tools.importer.BeaconWorldMapTool, args plan|apply.
 */
object BeaconWorldMapTool {
    const val BEACON_LOC = 38428

    /**
     * Today's square record without the level-0 loc [locId] on tile [lx],[lz] (format: [FeroxWorldMapTool.parse]; a loc entry is
     * u16 id + `rotation << 6 | type`, after a count byte). Null = that loc is not on that tile.
     */
    fun removeLoc(
        record: ByteArray,
        lx: Int,
        lz: Int,
        locId: Int,
        plane: Int = 0,
    ): ByteArray? {
        var p = 3
        fun g1() = record[p++].toInt() and 0xFF
        for (tx in 0 until 64) {
            for (tz in 0 until 64) {
                val data = g1()
                if (data and 1 == 0) {
                    val k = (data shr 2) and 0x3F
                    if (k != 62) {
                        if (k == 63) g1()
                        if (data and 2 != 0) g1()
                    }
                    continue
                }
                val levels = ((data shr 1) and 3) + 1
                for (level in 0 until levels) {
                    g1()
                    if (data and 8 != 0) {
                        g1()
                        g1()
                    }
                    if (data and 0x10 != 0) {
                        val countAt = p
                        val count = g1()
                        for (i in 0 until count) {
                            val id = ((record[p].toInt() and 0xFF) shl 8) or (record[p + 1].toInt() and 0xFF)
                            if ((lx < 0 || (tx == lx && tz == lz)) && level == plane && id == locId) {
                                val out = record.copyOf()
                                out[countAt] = (count - 1).toByte()
                                return out.copyOfRange(0, p) + out.copyOfRange(p + 3, out.size)
                            }
                            p += 3
                        }
                    }
                }
            }
        }
        return null
    }

    /** `scan [element]`: every world-map record loc (all squares, level 0) whose LocType carries map element [element]. Read only. */
    fun scan(element: Int) {
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0].toString())
        try {
            val def = FeroxWorldMapTool.objectDefs(library)
            val worldMap = library.index(FeroxWorldMapTool.WORLD_MAP_INDEX)
            val mainGroup = worldMap.archive("main")!!
            val current = library.data(FeroxWorldMapTool.WORLD_MAP_INDEX, mainGroup.id, mainGroup.file("area")!!.id)!!
            var hits = 0
            for (r in FeroxWorldMapTool.parse(current).records.filter { it.square }) {
                val rec = current.copyOfRange(r.start, r.end)
                var p = 3
                fun g1() = rec[p++].toInt() and 0xFF
                for (tx in 0 until 64) for (tz in 0 until 64) {
                    val data = g1()
                    if (data and 1 == 0) {
                        val k = (data shr 2) and 0x3F
                        if (k != 62) {
                            if (k == 63) g1()
                            if (data and 2 != 0) g1()
                        }
                        continue
                    }
                    for (level in 0 until ((data shr 1) and 3) + 1) {
                        g1()
                        if (data and 8 != 0) { g1(); g1() }
                        if (data and 0x10 != 0) repeat(g1()) {
                            val id = (g1() shl 8) or g1()
                            g1()
                            if (def(id)?.mapElement == element) {
                                println("HIT loc $id at ${r.x * 64 + tx},${r.z * 64 + tz} level $level (square ${r.x}_${r.z})")
                                hits++
                            }
                        }
                    }
                }
            }
            println("SCAN element $element: $hits hit(s)")
        } finally {
            library.close()
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.getOrNull(0) ?: "plan"
        if (mode == "scan") return scan(args.getOrNull(1)?.toInt() ?: 636)
        require(mode == "plan" || mode == "apply") { "Usage: plan|apply|scan [element]" }
        val beacons = GeMapIconCleanupTool.BEACON_REMOVALS.map { it.x to it.z }
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0].toString())
        val mutations = ArrayList<CacheMutation>()
        try {
            val keys = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))
            val def = FeroxWorldMapTool.objectDefs(library)
            val worldMap = library.index(FeroxWorldMapTool.WORLD_MAP_INDEX)
            val mainGroup = worldMap.archive("main") ?: error("world map group main missing")
            val areaFile = mainGroup.file("area") ?: error("main/area missing")
            val current = library.data(FeroxWorldMapTool.WORLD_MAP_INDEX, mainGroup.id, areaFile.id) ?: error("main/area unreadable")
            val area = FeroxWorldMapTool.parse(current)
            val squares = beacons.groupBy { (x, z) -> (x shr 6) to (z shr 6) }
            val out = ByteArrayOutputStream(current.size)
            var copied = 0
            var changed = 0
            area.records.filter { r -> r.square && (r.x to r.z) in squares.keys }.sortedBy { it.start }.forEach { r ->
                val old = current.copyOfRange(r.start, r.end)
                val (tiles, locs) = FeroxWorldMapTool.landscape(library, keys, r.x, r.z)
                check(locs.none { it.id == BEACON_LOC }) { "square ${r.x}_${r.z}: beacon still in the landscape (run GeMapIconCleanupTool first)" }
                val removed = squares.getValue(r.x to r.z)
                // Every marker GeMapIconCleanupTool took out of this square's landscape (the beacon, and in 48_54 also N542's
                // shortcut icon 15-11, which never reached the world map either) is put back, each rotation 0..3 tried.
                val all = GeMapIconCleanupTool.REMOVALS.filter { it.plane == 0 && (it.x shr 6) == r.x && (it.z shr 6) == r.z }
                var combos = listOf(emptyList<Rev667Loc>())
                for (m in all) combos = combos.flatMap { c -> (0..3).map { rot -> c + Rev667Loc(m.locId, m.x and 63, m.z and 63, 0, 22, rot) } }
                val proof =
                    combos.firstOrNull { back ->
                        FeroxWorldMapTool.encodeSquare(r.x, r.z, tiles, (locs + back).sortedBy { it.id }, area, def).contentEquals(old)
                    }?.let { back -> back.joinToString { "${it.id}@${it.localX},${it.localZ} r${it.rotation}" } }
                if (proof == null) {
                    // The landscape of this square was changed by an import since Jagex built the world map (45_55: 1400 bytes), so
                    // a rebuild would bring all of that along. Instead cut only the beacon entry out of today's record.
                    var cut: ByteArray? = old
                    for ((x, z) in removed) cut = cut?.let { removeLoc(it, x and 63, z and 63, BEACON_LOC) }
                    if (cut != null && cut.size == old.size - 3 * removed.size) {
                        out.write(current, copied, r.start - copied)
                        out.write(cut)
                        copied = r.end
                        changed++
                        println("square ${r.x}_${r.z}: ${removed.size} beacon(s) CUT from today's record (landscape differs): ${old.size} -> ${cut.size} bytes")
                        return@forEach
                    }
                    val now = FeroxWorldMapTool.encodeSquare(r.x, r.z, tiles, locs, area, def)
                    val first = (0 until minOf(old.size, now.size)).firstOrNull { old[it] != now[it] } ?: minOf(old.size, now.size)
                    // record = 3 header bytes, then tiles x-outer: the first differing byte only roughly locates the tile
                    println("SKIP square ${r.x}_${r.z}: landscape + markers do not reproduce today's record (old ${old.size} / landscape ${now.size} bytes, first difference at byte $first) - NOT touched")
                    return@forEach
                }
                val rebuilt = FeroxWorldMapTool.encodeSquare(r.x, r.z, tiles, locs, area, def)
                // Cross-check of removeLoc (used for squares without proof): cutting the beacons out of today's record must give the
                // rebuild exactly, where only beacons differ (not 48_54: it also drops N542's marker).
                if (all.size == removed.size) {
                    var cut: ByteArray? = old
                    for ((x, z) in removed) cut = cut?.let { removeLoc(it, x and 63, z and 63, BEACON_LOC) }
                    println("  cross-check removeLoc ${r.x}_${r.z}: ${if (cut != null && cut.contentEquals(rebuilt)) "SAME" else "DIFFERENT"}")
                }
                out.write(current, copied, r.start - copied)
                out.write(rebuilt)
                copied = r.end
                changed++
                println("square ${r.x}_${r.z}: ${removed.size} beacon(s), proof = put back [$proof]: ${old.size} -> ${rebuilt.size} bytes")
            }
            out.write(current, copied, current.size - copied)
            var updated = out.toByteArray()
            // 'scan 636' (05-12 10:30) found five more beacons that exist ONLY in the world map records (2941,3684 2937,3774
            // 2969,3517 3035,3519 3397,3465 - not in the landscape): cut every remaining beacon entry out of every square record.
            while (true) {
                val hit = FeroxWorldMapTool.parse(updated).records.filter { it.square }.firstNotNullOfOrNull { r ->
                    val rec = updated.copyOfRange(r.start, r.end)
                    removeLoc(rec, -1, -1, BEACON_LOC)?.let { r to it }
                } ?: break
                val (r, cut) = hit
                println("square ${r.x}_${r.z}: world-map-only beacon CUT (${r.end - r.start} -> ${cut.size} bytes)")
                updated = updated.copyOfRange(0, r.start) + cut + updated.copyOfRange(r.end, updated.size)
                changed++
            }
            // BEACON-ICONEN-WEG/03: the older GeMapIconCleanupTool removals (GE icons, owner 22-09; N542 15-11) only ever left the
            // landscape too - scan 05-12 10:35 found 4 of them still on the world map. Cut each one (its own tile and plane).
            for (m in GeMapIconCleanupTool.REMOVALS.filter { it.locId != BEACON_LOC }) {
                val r = FeroxWorldMapTool.parse(updated).records.firstOrNull { it.square && it.x == m.x shr 6 && it.z == m.z shr 6 } ?: continue
                val cut = removeLoc(updated.copyOfRange(r.start, r.end), m.x and 63, m.z and 63, m.locId, m.plane) ?: continue
                println("square ${r.x}_${r.z}: ${m.label} at ${m.x},${m.z},${m.plane} CUT from the world map")
                updated = updated.copyOfRange(0, r.start) + cut + updated.copyOfRange(r.end, updated.size)
                changed++
            }
            check(FeroxWorldMapTool.parse(updated).records.size == area.records.size) { "record count changed" }
            println("squares with a beacon: ${squares.size}, rebuilt: $changed")
            if (changed > 0) {
                mutations +=
                    CacheMutation(
                        FeroxWorldMapTool.WORLD_MAP_INDEX, mainGroup.id, areaFile.id, updated,
                        "BEACON-ICONEN-WEG world map main/area: beacon marker locs removed", CacheItemProbeTool.sha1(current),
                    )
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (mode == "plan") {
            println("DRY_RUN transaction=${transaction.id} mutations=${mutations.size}")
            return
        }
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
