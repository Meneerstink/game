package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.ext.getWildernessLevel
import gg.rsmod.plugins.api.ext.isMulti

/**
 * RUNELITE-PLUGINS-12/09: Wilderness Lines (plugin hub, Nightfirecat at.nightfirec.wildernesslines), server half. The donor draws a
 * fixed OSRS table of multi rectangles; multi here is the server's own and tile-exact (the Deadman surface map, multi.yml
 * chunks/regions, instances), so the server sends the client the borders around the player whenever the player enters another
 * chunk or plane, or the Wilderness: `multi|<baseX>|<baseZ>|<plane>|<seq>|<tokens>` (client RspsWildyLines). Tokens: `w1`/`w0` = in
 * the Wilderness or not (donor: varbit INSIDE_WILDERNESS, for 'Only show in Wilderness'); `h..`/`v..` the multi borders; `sh..`/`sv..`
 * the borders of the spear area (donor SPEAR_MULTI_AREA: every multi rectangle grown by (5 - i, i) for i 0..5 = the tiles within 5
 * steps, |dx| + |dz| <= 5, of multi). The window is chunk-aligned, [RADIUS_CHUNKS] chunks each side of the player's chunk (more than
 * the client's 32-tile draw distance); borders on the window's own edge are not borders. Underground and in instances no multi or
 * spear borders are sent ([surface]), like the donor.
 */
object WildyLines {

    const val RADIUS_CHUNKS = 5
    const val SIZE = (RADIUS_CHUNKS * 2 + 1) * 8

    /** Donor SPEAR_RANGE. */
    const val SPEAR_RANGE = 5

    private val LAST = AttributeKey<Int>()

    /** Every cycle (ClientHud.tick): only when the player's chunk, plane or Wilderness state changed. */
    fun tick(player: Player) {
        val tile = player.tile
        val wild = tile.getWildernessLevel() > 0
        val key = (tile.x shr 3) or ((tile.z shr 3) shl 14) or (tile.height shl 28) or (if (wild) 1 shl 30 else 0)
        if (player.attr[LAST] == key) return
        player.attr[LAST] = key
        val baseX = ((tile.x shr 3) - RADIUS_CHUNKS) * 8
        val baseZ = ((tile.z shr 3) - RADIUS_CHUNKS) * 8
        val tokens = ArrayList<String>()
        tokens.add(if (wild) "w1" else "w0")
        if (surface(player, tile)) {
            val grid = BooleanArray(SIZE * SIZE) { i -> Tile(baseX + i % SIZE, baseZ + i / SIZE, tile.height).isMulti(player.world) }
            val open = BooleanArray(SIZE * SIZE) { i -> !terrainBlocked(player, Tile(baseX + i % SIZE, baseZ + i / SIZE, tile.height)) }
            tokens += segments(grid, SIZE, open)
            tokens += segments(spear(grid, SIZE), SIZE, open).map { "s$it" }
        }
        payloads(baseX, baseZ, tile.height, tokens).forEach { ClientHud.send(player, it) }
    }

    /**
     * SPELER-20261224-14/-26 (owner: 'worden ook ondergronds en in dungeons getoond heel raar'): the donor draws the multi and spear
     * borders on the surface only (WildernessLinesPlugin.filterUndergroundAreas: MULTI_AREA intersected with the overworld
     * Wilderness rectangle); underground it keeps just the level 20 and 30 lines. Here a dungeon is multi per whole map square
     * (multi.yml), so its "border" ran along the edge of the square, straight through the black void around Callisto's Den and the
     * Escape Caves. The surface = what the Deadman multi map covers ([MultiCombatZones.covers]) and not an instance.
     */
    fun surface(
        player: Player,
        tile: Tile,
    ): Boolean =
        gg.rsmod.plugins.content.mechanics.multi.MultiCombatZones.covers(tile.x, tile.z) &&
            player.world.instanceAllocator.getMap(tile) == null

    /** The map blocks the tile itself (sea, lava, cliffs): nobody stands there, so a border beside it is no border to cross. */
    private fun terrainBlocked(
        player: Player,
        tile: Tile,
    ): Boolean = player.world.chunks.get(tile, createIfNeeded = false)?.isTerrainBlocked(tile) == true

    /** The spear area: every tile within [SPEAR_RANGE] steps (|dx| + |dz|) of a multi tile (two-pass city-block distance). */
    fun spear(grid: BooleanArray, size: Int): BooleanArray {
        val far = Int.MAX_VALUE / 2
        val d = IntArray(size * size) { if (grid[it]) 0 else far }
        for (z in 0 until size) for (x in 0 until size) {
            val i = x + z * size
            if (x > 0) d[i] = minOf(d[i], d[i - 1] + 1)
            if (z > 0) d[i] = minOf(d[i], d[i - size] + 1)
        }
        for (z in size - 1 downTo 0) for (x in size - 1 downTo 0) {
            val i = x + z * size
            if (x < size - 1) d[i] = minOf(d[i], d[i + 1] + 1)
            if (z < size - 1) d[i] = minOf(d[i], d[i + size] + 1)
        }
        return BooleanArray(size * size) { d[it] <= SPEAR_RANGE }
    }

    /**
     * Border segments of a size x size multi grid (index x + z * size): "h<dx>.<dz>.<len>" / "v<dx>.<dz>.<len>". With [open]
     * (SPELER-20261224-26, the stepped line along the Wilderness north coast): only between two tiles the map does not block
     * itself - the Deadman multi map follows the OSRS coastline tile by tile, and a border between land and sea is none.
     */
    fun segments(
        grid: BooleanArray,
        size: Int,
        open: BooleanArray? = null,
    ): List<String> {
        fun border(
            a: Int,
            b: Int,
        ) = grid[a] != grid[b] && (open == null || (open[a] && open[b]))
        val out = ArrayList<String>()
        // horizontal borders: between (x, z - 1) and (x, z), merged along x
        for (z in 1 until size) {
            var x = 0
            while (x < size) {
                if (border(x + z * size, x + (z - 1) * size)) {
                    val start = x
                    while (x < size && border(x + z * size, x + (z - 1) * size)) x++
                    out.add("h$start.$z.${x - start}")
                } else {
                    x++
                }
            }
        }
        // vertical borders: between (x - 1, z) and (x, z), merged along z
        for (x in 1 until size) {
            var z = 0
            while (z < size) {
                if (border(x + z * size, x - 1 + z * size)) {
                    val start = z
                    while (z < size && border(x + z * size, x - 1 + z * size)) z++
                    out.add("v$x.$start.${z - start}")
                } else {
                    z++
                }
            }
        }
        return out
    }

    /** The tokens cut into hud messages of at most [ClientHud.MAX_PAYLOAD] characters; the first has seq 0 (always sent). */
    fun payloads(baseX: Int, baseZ: Int, plane: Int, segments: List<String>): List<String> {
        val out = ArrayList<String>()
        var seq = 0
        val line = StringBuilder()
        fun flush() {
            out.add("multi|$baseX|$baseZ|$plane|$seq|$line")
            seq++
            line.setLength(0)
        }
        for (s in segments) {
            val head = "multi|$baseX|$baseZ|$plane|$seq|".length
            if (line.isNotEmpty() && head + line.length + 1 + s.length > ClientHud.MAX_PAYLOAD) flush()
            if (line.isNotEmpty()) line.append(',')
            line.append(s)
        }
        if (line.isNotEmpty() || seq == 0) flush()
        return out
    }
}
