package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths

/**
 * ZAND-FLIKKER-TOA-2012 (owner 20-12 00:51: 'het hele bruine zandvlak flikkert bij draaien camera', ToA lobby, region 13454).
 * OSRS maps (imported) put a second floor on level 1 with tile flag 8 ("draw on level 0"): the client renders it in the level-0 pass
 * (667 client Static705: flag 8 -> render level 0, same as OSRS). Its height byte is 1 = the SAME height as the level-0 floor under it.
 * OSRS paints level 0 first and the level-1 floor over it (painter's order), so only the level-1 floor shows. This client's hardware
 * renderers depth-test both floors in one plane, and the camera angle picks the winner per pixel: the sand dunes flicker.
 *
 * The fix is in the map, the same picture OSRS paints: where a level-1 flag-8 tile covers its whole tile with a visible floor, the
 * level-0 floor under it (never seen in OSRS) is removed (underlay + overlay 0). Tile flags (collision), heights and locs stay.
 * A level-1 tile that leaves part of the tile open (hidden overlay, shaped overlay without underlay) keeps the level-0 floor.
 *
 * Usage: java with the installDist jars, `gg.rsmod.game.tools.importer.FlagEightFloorFlickerTool <regionId>... [--apply]`
 * (`--scan` = count per region over every map group, nothing written).
 */
object FlagEightFloorFlickerTool {
    const val DRAW_ON_LEVEL_0 = 0x8
    private const val HIDDEN_RGB = 0xFF00FF

    /** Overlay ids (1-based as in the map: def = id - 1) the client does not draw: colour 0xFF00FF and no blend colour (Class306). */
    fun hiddenOverlays(library: CacheLibrary): Set<Int> {
        val overlays = library.index(Rev667RegionProbeTool.CONFIG_INDEX).archive(Rev667RegionProbeTool.OVERLAY_GROUP) ?: return emptySet()
        return overlays.fileIds().filter { id ->
            val data = overlays.file(id)?.data ?: return@filter false
            val def = Rev667FloorCodec.decodeOverlay(data)
            def.rgb == HIDDEN_RGB && def.blendRgb == -1
        }.map { it + 1 }.toSet()
    }

    private fun overlayId(t: Rev667Tile) = t.overlayId and 0xFF

    fun drawsSomething(t: Rev667Tile, hidden: Set<Int>): Boolean =
        t.underlayId != 0 || (overlayId(t) != 0 && overlayId(t) !in hidden)

    /** The whole tile is painted: underlay under any overlay, or a visible full (shape 0) overlay. */
    fun coversWholeTile(t: Rev667Tile, hidden: Set<Int>): Boolean {
        val o = overlayId(t)
        if (o == 0) return t.underlayId != 0
        if (o in hidden) return false
        return t.overlayShape == 0 || t.underlayId != 0
    }

    /**
     * Both tiles paint only their underlay part of the same shape (hidden overlay, same shape and rotation, both with an underlay):
     * the lower one paints exactly the area the upper one paints (the ToA dune edges), so it is never seen in OSRS either.
     */
    fun sameMaskedShape(upper: Rev667Tile, lower: Rev667Tile, hidden: Set<Int>): Boolean =
        upper.underlayId != 0 && lower.underlayId != 0 && overlayId(upper) in hidden && overlayId(lower) in hidden &&
            upper.overlayShape == lower.overlayShape && upper.overlayRotation == lower.overlayRotation

    /**
     * The level-1 tile sits exactly on the level below: explicit height byte 0 or 1 (client Class306: 1 -> 0, level n =
     * level n-1 - byte*32). No height byte = 960 units higher: no z-fight, and a raised floor can be seen from the side.
     */
    fun sameHeightAsBelow(t: Rev667Tile): Boolean = t.height == 0 || t.height == 1

    /** Local (x, z) of every level-0 floor hidden under a level-1 flag-8 floor at the same height (the z-fight). */
    fun plan(map: Rev667TileMap, hidden: Set<Int>): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        for (x in 0 until 64) for (z in 0 until 64) {
            val upper = map.tiles[1][x][z]
            if (upper.flags and DRAW_ON_LEVEL_0 == 0 || !sameHeightAsBelow(upper)) continue
            val lower = map.tiles[0][x][z]
            if (!drawsSomething(lower, hidden)) continue
            if (coversWholeTile(upper, hidden) || sameMaskedShape(upper, lower, hidden)) out += x to z
        }
        return out
    }

    fun patch(data: ByteArray, hidden: Set<Int>): Pair<ByteArray, Int>? {
        val map = Rev667TileCodec.decode(data)
        val tiles = plan(map, hidden)
        if (tiles.isEmpty()) return null
        for ((x, z) in tiles) {
            val t = map.tiles[0][x][z]
            t.underlayId = 0
            t.overlayId = 0
            t.overlayShape = 0
            t.overlayRotation = 0
        }
        return Rev667TileCodec.encode(map) to tiles.size
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val apply = "--apply" in args
        val targets = OsrsItemImportTool.TARGETS
        val library = CacheLibrary(targets[0], false, null)
        val mutations = ArrayList<CacheMutation>()
        try {
            val hidden = hiddenOverlays(library)
            val index = library.index(Rev667RegionProbeTool.MAP_INDEX)
            val regions =
                if ("--scan" in args) (0 until 256).flatMap { rx -> (0 until 256).map { rz -> (rx shl 8) or rz } }
                else args.filter { it.all(Char::isDigit) }.map { it.toInt() }
            require(regions.isNotEmpty()) { "Usage: FlagEightFloorFlickerTool <regionId>... [--apply] | --scan" }
            for (region in regions) {
                val name = "m${region shr 8}_${region and 0xFF}"
                val archive = index.archive(name, null) ?: continue
                val bytes = archive.file(0)?.data ?: continue
                val result = runCatching { patch(bytes, hidden) }.getOrElse { println("SKIP $name: ${it.message}"); null } ?: continue
                println("PLAN $name (region $region): ${result.second} level-0 floors under a level-1 flag-8 floor")
                if ("--scan" !in args) {
                    mutations += CacheMutation(
                        Rev667RegionProbeTool.MAP_INDEX, archive.id, 0, result.first,
                        "ZAND-FLIKKER-TOA-2012: $name level-0 floor under level-1 flag-8 floor removed",
                        CacheItemProbeTool.sha1(bytes),
                    )
                }
            }
        } finally {
            library.close()
        }
        if (mutations.isEmpty()) {
            println("NOTHING_TO_DO")
            return
        }
        val transaction = CacheTransaction(targets = targets, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        println("PREFLIGHT transaction=${transaction.id} outcomes=${plan.groupingBy { it.outcome }.eachCount()}")
        errors.forEach { println("  BLOCKED: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("DRY RUN: pass --apply to write")
            return
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        println("APPLIED ${applied.applied} skipped=${applied.skipped} journal=${applied.journalDir}")
        check(problems.isEmpty()) { "verify failed: $problems" }
        println("VERIFY_OK transaction=${transaction.id}")
    }
}
