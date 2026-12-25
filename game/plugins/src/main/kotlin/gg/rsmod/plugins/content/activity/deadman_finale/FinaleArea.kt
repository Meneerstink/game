package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.model.Tile
import kotlin.math.max
import kotlin.math.roundToInt

/** A rectangle of tiles: the part of the crater without fog. */
data class SafeZone(val minX: Int, val minZ: Int, val maxX: Int, val maxZ: Int) {
    /** How many tiles [x],[z] lies in the fog; 0 = safe. */
    fun depth(x: Int, z: Int): Int = maxOf(minX - x, x - maxX, max(minZ - z, z - maxZ)).coerceAtLeast(0)

    fun depth(tile: Tile): Int = depth(tile.x, tile.z)

    fun centre(): Tile = Tile((minX + maxX) / 2, (minZ + maxZ) / 2)

    /** The zone on its way to [to]: [done] of [total] ticks are over. */
    fun towards(to: SafeZone, done: Int, total: Int): SafeZone {
        val part = (done.toDouble() / total).coerceIn(0.0, 1.0)
        fun mix(a: Int, b: Int) = a + ((b - a) * part).roundToInt()
        return SafeZone(mix(minX, to.minX), mix(minZ, to.minZ), mix(maxX, to.maxX), mix(maxZ, to.maxZ))
    }
}

/**
 * The two maps of the Deadman finale. OSRS squares 52-54,62-64 (Daimon's Crater) and 28,48 (Fortis Colosseum), imported by
 * OsrsRegionImportTool "finale-crater" (moved +0,+34 squares) and "finale-colosseum" (moved +28,+49 squares).
 */
object FinaleArea {
    val CRATER_REGIONS: List<Int> = (52..54).flatMap { x -> (96..98).map { z -> (x shl 8) or z } }
    const val COLOSSEUM_REGION = (56 shl 8) or 97

    /** The whole island, the northern part around the frozen temple where the teams meet, and the last open square of it. */
    val ISLAND = SafeZone(3350, 6165, 3496, 6316)
    val NORTH = SafeZone(3400, 6264, 3450, 6298)
    val LAST_SQUARE = SafeZone(3433, 6272, 3447, 6286)

    /** OSRS Wiki: "one spawning to the south-west, and the other to the south-east". */
    val SOUTH_WEST = SafeZone(3385, 6195, 3397, 6207)
    val SOUTH_EAST = SafeZone(3447, 6185, 3459, 6197)

    /** The square between the four pillars; the gladiators stand on its edge (donor TSPS-241 SolPatterns: 1817,3099 - 1832,3114). */
    private const val RING_MIN_X = 1817 + 28 * 64
    private const val RING_MAX_X = 1832 + 28 * 64
    private const val RING_MIN_Z = 3099 + 49 * 64
    private const val RING_MAX_Z = 3114 + 49 * 64
    val RING = SafeZone(RING_MIN_X + 1, RING_MIN_Z + 1, RING_MAX_X - 1, RING_MAX_Z - 1)

    /** A gladiator's tile and the way he faces: inwards. */
    fun gladiators(): List<Pair<Tile, Int>> =
        (RING_MIN_X + 2..RING_MAX_X - 2).flatMap { x -> listOf(Tile(x, RING_MIN_Z) to 2, Tile(x, RING_MAX_Z) to 0) } +
            (RING_MIN_Z + 2..RING_MAX_Z - 2).flatMap { z -> listOf(Tile(RING_MAX_X, z) to 1, Tile(RING_MIN_X, z) to 3) }

    fun inCrater(tile: Tile): Boolean = tile.regionId in CRATER_REGIONS

    fun inColosseum(tile: Tile): Boolean = tile.regionId == COLOSSEUM_REGION

    fun contains(tile: Tile): Boolean = inCrater(tile) || inColosseum(tile)

    fun tiles(zone: SafeZone): List<Tile> = (zone.minX..zone.maxX).flatMap { x -> (zone.minZ..zone.maxZ).map { z -> Tile(x, z) } }

    /** Where nothing else in this world is: used by the multicombat map, whose Prifddinas block overlaps the crater. */
    fun overlapsMultiMap(x: Int, z: Int): Boolean = x in 52 * 64 until 55 * 64 && z in 96 * 64 until 99 * 64
}
