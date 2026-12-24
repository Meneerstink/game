package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary

/**
 * N633 (Claude 18-11): free a rev-667 overlay id for a new definition. All 255 one-byte overlay ids are in use (census
 * work/claude-scripts/grafisch/overlay_census.py: 0 unused over 2290 map squares), so a textured OSRS floor (Watson's house wood, OSRS
 * texture 51) has no slot. The least-used ids are used by a handful of tiles: 212 (rgb 41474a, texture 739) by ONE tile in square 13882.
 * This tool moves every tile that uses [from] onto [to] (an existing definition that looks the same: 211 = rgb 41474a, texture 737) in
 * every map square, so [from] is used by no tile and OsrsRegionImportTool's newOverlaySlots proof accepts it.
 *
 * Each changed tile file must round-trip byte for byte before the edit (otherwise the codec would also rewrite unrelated bytes), the
 * mutation is pinned on the current bytes, and nothing changes when no tile uses [from].
 *
 * Usage: `<from> <to> [--apply]`.
 */
object OverlaySlotFreeTool {
    /** [area] with overlay value [from] (definition + 1) replaced by [to] in the floor list and in every tile; walks it like [FeroxWorldMapTool.parse]. */
    fun remapWorldMap(
        area: ByteArray,
        from: Int,
        to: Int,
    ): ByteArray {
        val out = area.copyOf()
        var p = 0
        fun g1() = out[p++].toInt() and 0xFF
        // The floor list names every overlay the area's tiles use: a map without [from] in it has nothing to move (and is not walked).
        val underlays = area[0].toInt() and 0xFF
        val listed = area[1 + underlays].toInt() and 0xFF
        if ((0 until listed).none { (area[2 + underlays + it].toInt() and 0xFF) == from }) return out
        fun overlay() {
            if (g1() == from) out[p - 1] = to.toByte()
        }
        repeat(g1()) { p++ }
        repeat(g1()) { overlay() }
        while (p < out.size) {
            val square = g1() == 0
            p += if (square) 2 else 4
            repeat(if (square) 64 * 64 else 64) {
                val data = g1()
                if (data and 1 == 0) {
                    val k = (data shr 2) and 0x3F
                    if (k != 62) {
                        if (k == 63) if (data and 2 != 0) overlay() else p++
                        if (data and 2 != 0) p++
                    }
                } else {
                    repeat(((data shr 1) and 3) + 1) {
                        p++
                        if (data and 8 != 0) {
                            overlay()
                            p++
                        }
                        // not `p += g1() * 3`: that reads p before g1() moves it and loses the count byte
                        if (data and 0x10 != 0) repeat(g1()) { p += 3 }
                    }
                }
            }
        }
        check(p == out.size) { "area overran: $p of ${out.size}" }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val (from, to) = args.filterNot { it.startsWith("--") }.map { it.toInt() }.also { require(it.size == 2) { "Usage: <from> <to> [--apply]" } }
        require(from in 0..254 && to in 0..254 && from != to) { "overlay ids must be 0..254 and differ" }
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
        try {
            val overlays = library.index(Rev667RegionProbeTool.CONFIG_INDEX).archive(Rev667RegionProbeTool.OVERLAY_GROUP)!!
            val a = Rev667FloorCodec.decodeOverlay(overlays.file(from)!!.data!!)
            val b = Rev667FloorCodec.decodeOverlay(overlays.file(to)!!.data!!)
            println("FROM overlay $from rgb=${Integer.toHexString(a.rgb)} tex=${a.texture} occludes=${a.occludes} -> TO $to rgb=${Integer.toHexString(b.rgb)} tex=${b.texture} occludes=${b.occludes}")
            check(a.rgb == b.rgb && a.occludes == b.occludes) { "target overlay $to does not share colour/occlusion with $from - pick a look-alike" }
            val names = HashMap<Int, String>()
            for (x in 0 until 256) for (z in 0 until 256) "m${x}_$z".let { names[it.hashCode()] = it }
            val maps = library.index(FeroxImportTool.MAP_INDEX)
            var scanned = 0
            maps.archives().forEach { archive ->
                val name = names[archive.hashName] ?: return@forEach
                val data = maps.archive(archive.id)?.file(0)?.data ?: return@forEach
                val tiles = Rev667TileCodec.decode(data)
                scanned++
                var changed = 0
                for (pl in 0 until 4) for (x in 0 until 64) for (z in 0 until 64) {
                    val t = tiles.tiles[pl][x][z]
                    // tile value = definition + 1; the codec reads it as a signed byte
                    if ((t.overlayId and 0xFF) == from + 1) {
                        t.overlayId = to + 1
                        changed++
                        println("TILE $name plane=$pl local=$x,$z overlay $from -> $to")
                    }
                }
                if (changed == 0) return@forEach
                check(Rev667TileCodec.encode(Rev667TileCodec.decode(data)).contentEquals(data)) { "$name does not round-trip - refusing to rewrite it" }
                mutations += CacheMutation(FeroxImportTool.MAP_INDEX, archive.id, 0, Rev667TileCodec.encode(tiles),
                    "N633 $name: $changed tile(s) overlay $from -> $to (free $from)", CacheItemProbeTool.sha1(data))
            }
            println("SCANNED $scanned tile files, ${mutations.size} to change")
            // The prebuilt world-map records name overlays too; without this the map would take the colour of the slot's new definition.
            val worldMap = library.index(FeroxWorldMapTool.WORLD_MAP_INDEX)
            worldMap.archives().forEach { a ->
                val area = worldMap.archive(a.id)?.file("area") ?: return@forEach
                // Read like WorldMapSquareTool does (library.data): the file object of a group that was rewritten earlier can hold stale bytes.
                val data = library.data(FeroxWorldMapTool.WORLD_MAP_INDEX, a.id, area.id) ?: return@forEach
                val patched = try {
                    remapWorldMap(data, from + 1, to + 1)
                } catch (e: RuntimeException) {
                    System.getProperty("overlay.dump")?.let { java.io.File(it, "area-${a.id}.bin").writeBytes(data) }
                    throw IllegalStateException("world map group ${a.id} lists overlay $from but its area file (${data.size} bytes) does not parse", e)
                }
                if (patched.contentEquals(data)) return@forEach
                println("WORLD_MAP group ${a.id}: ${data.indices.count { data[it] != patched[it] }} value(s) overlay $from -> $to")
                mutations += CacheMutation(FeroxWorldMapTool.WORLD_MAP_INDEX, a.id, area.id, patched, "world map group ${a.id}: overlay $from -> $to", CacheItemProbeTool.sha1(data))
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO no tile uses overlay $from")
            return
        }
        val tx = CacheTransaction(listOf(FeroxImportTool.GAME_CACHE, FeroxImportTool.FILE_SERVER_CACHE), mutations)
        val preflight = tx.preflight()
        preflight.forEach { println("PREFLIGHT $it") }
        val blocking = tx.blockingErrors(preflight)
        blocking.forEach { println("BLOCKING: $it") }
        if (!apply) {
            println("PLAN_ONLY transaction=${tx.id} (nothing written)")
            return
        }
        check(blocking.isEmpty()) { "Preflight has blocking errors; refusing to apply." }
        val result = tx.apply(preflight)
        println("APPLIED transaction=${tx.id} applied=${result.applied} skipped=${result.skipped}")
        val verify = tx.verify()
        verify.forEach { println("VERIFY_ERROR: $it") }
        check(verify.isEmpty()) { "Post-apply verification failed; see journal ${tx.id} for rollback." }
        println("VERIFY_OK")
    }
}
