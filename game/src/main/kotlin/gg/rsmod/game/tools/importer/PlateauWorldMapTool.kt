package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SPELER-20270102-30 / -31 (owner 2-1-2027: "dit gedeelte worldmap sluit niet goed aan rechts van agility pyramid"). The plateau east of the Agility
 * Pyramid runs over the squares 53_43 (drawn from OSRS since the Necropolis) and 53_44 / 52_44 (rev-667). OSRS draws its two storeys in the plain
 * map colours 96633d and 805534, rev-667 in its rock texture, which comes out red: a straight seam at z 2816. WORLD MAP ONLY, as [DesertWorldMapTool]:
 * the rock floor of these squares takes the OSRS plateau floors 53_43 already has, and where OSRS has no plateau the ground under it.
 *
 * The sea around Ver Sinhaza came with the town as OSRS' green swamp water (floor 162): on the map a grey-green block with straight edges
 * against the blue sea, and red under the Dangerous tint. [blueSea] gives those map tiles the sea floor of the rest of the map.
 *
 * Usage: `[--apply]`
 */
object PlateauWorldMapTool {
    val SQUARES = listOf(52 to 44, 53 to 44)

    /** Our rock floor (rgb a07048 with a texture), and our copies of the OSRS plateau floors: first and second storey. All stored id + 1. */
    private const val ROCK = 70
    private val STOREYS = mapOf(212 to 177, 214 to 23)

    /** The floor OSRS draws on the ground map for this tile: the highest upper tile with flag 8 that is a plateau storey, or null. */
    private fun storey(
        osrs: ModernRegion,
        x: Int,
        z: Int,
    ): ModernTile? = (3 downTo 1).map { osrs.tiles[it][x][z] }.firstOrNull { (it.settings and 8) != 0 && it.overlayId in STOREYS }

    /** Draws the OSRS plateau on [own]; returns how many tiles changed. */
    fun redraw(
        own: Rev667TileMap,
        osrs: ModernRegion,
    ): Int {
        var changed = 0
        for (x in 0 until 64) for (z in 0 until 64) {
            val tile = own.tiles[0][x][z]
            val storey = storey(osrs, x, z)
            if (storey != null) {
                tile.overlayId = STOREYS.getValue(storey.overlayId)
                tile.overlayShape = storey.overlayPath
                tile.overlayRotation = storey.overlayRotation
            } else if ((tile.overlayId and 0xFF) == ROCK) {
                tile.overlayId = 0
                tile.overlayShape = 0
                tile.overlayRotation = 0
            } else {
                continue
            }
            if ((tile.underlayId and 0xFF) == 0) tile.underlayId = SAND
            changed++
        }
        return changed
    }

    /** The sand of the desert (rgb b19a3d), id + 1, the same in both games. */
    private const val SAND = 61

    /** The OSRS swamp water and the rev-667 sea, both stored id + 1. */
    private const val SWAMP_WATER = 162
    private const val SEA = 112

    /** [area] with [SEA] on every tile the map draws as [SWAMP_WATER]; only those bytes change. */
    fun blueSea(area: ByteArray): ByteArray {
        val floors = FeroxWorldMapTool.parse(area)
        check(SWAMP_WATER !in floors.overlays) { "floor $SWAMP_WATER moved into the short list" }
        val out = area.copyOf()
        var p = 0

        fun g1() = area[p++].toInt() and 0xFF

        fun overlay() {
            if (area[p].toInt() and 0xFF == SWAMP_WATER) out[p] = SEA.toByte()
            p++
        }

        fun tile() {
            val data = g1()
            if (data and 1 == 0) {
                val k = (data shr 2) and 0x3F
                if (k == 62) return
                if (k == 63) if (data and 2 != 0) overlay() else p++
                if (data and 2 != 0) p++
                return
            }
            repeat(((data shr 1) and 3) + 1) {
                p++
                if (data and 8 != 0) {
                    overlay()
                    p++
                }
                if (data and 0x10 != 0) repeat(g1()) { p += 3 }
            }
        }
        floors.records.sortedBy { it.start }.forEach { r ->
            p = r.start + if (r.square) 3 else 5
            repeat(if (r.square) 64 * 64 else 64) { tile() }
            check(p == r.end) { "record ${r.x}_${r.z} ends at $p, not ${r.end}" }
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val modernKeys = ModernRegionProbeTool.loadKeys(File(FeroxImportTool.MODERN_KEYS))
        val mutations = ArrayList<CacheMutation>()
        ModernCacheReader(File(FeroxImportTool.MODERN_CACHE)).use { modern ->
            val library = CacheLibrary(FeroxImportTool.GAME_CACHE)
            try {
                val keys = Rev667RegionProbeTool.loadKeys(File(FeroxImportTool.XTEAS_FILE))
                val def = FeroxWorldMapTool.objectDefs(library)
                val main = library.index(FeroxWorldMapTool.WORLD_MAP_INDEX).archive("main") ?: error("world map group main missing")
                val file = main.file("area") ?: error("main/area missing")
                val current = library.data(FeroxWorldMapTool.WORLD_MAP_INDEX, main.id, file.id) ?: error("main/area unreadable")
                val area = FeroxWorldMapTool.parse(current)
                val records =
                    SQUARES.associateWith { (x, z) ->
                        val region = (x shl 8) or z
                        val (tiles, locs) = FeroxWorldMapTool.landscape(library, keys, x, z)
                        val changed = redraw(tiles, ModernRegion.load(modern, region, modernKeys[region]))
                        FeroxWorldMapTool.encodeSquare(x, z, tiles, locs, area, def).also { println("PLAN square ${x}_$z: $changed tiles, ${it.size} bytes") }
                    }
                val out = ByteArrayOutputStream(current.size)
                var copied = 0
                area.records.sortedBy { it.start }.forEach { r ->
                    val bytes = records[r.x to r.z] ?: return@forEach
                    check(r.square) { "square ${r.x}_${r.z} is stored as chunks" }
                    out.write(current, copied, r.start - copied)
                    out.write(bytes)
                    copied = r.end
                }
                out.write(current, copied, current.size - copied)
                val redrawn = out.toByteArray()
                val updated = blueSea(redrawn)
                println("PLAN sea: ${updated.indices.count { updated[it] != redrawn[it] }} tiles")
                check(FeroxWorldMapTool.parse(updated).records.size == area.records.size) { "record count" }
                if (!updated.contentEquals(current)) {
                    mutations += CacheMutation(FeroxWorldMapTool.WORLD_MAP_INDEX, main.id, file.id, updated, "SPELER-20270102-30 world map: the plateau east of the Agility Pyramid, the sea at Ver Sinhaza", CacheItemProbeTool.sha1(current))
                }
            } finally {
                library.close()
            }
        }
        DonatorPetTool.commit(mutations, "--apply" in args, "PLATEAU_MAP")
    }
}
