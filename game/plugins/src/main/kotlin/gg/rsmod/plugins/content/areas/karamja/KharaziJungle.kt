package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.game.model.Tile
import kotlin.math.abs

/**
 * The dense jungle that closes the Kharazi Jungle: bushes 2892/2893 (1x1), trees 2889 (1x1) and 2890 (2x2) on blocked ground. Chopping one
 * down takes the player to the other side of it (OSRS Wiki "Jungle Bush" and "Jungle tree (dense Kharazi Jungle)"), which may be inside
 * the next one. All three gaps in the band (x 2759, 2792 and 2935) were walked on paper with this rule: every tile leads on.
 */
object KharaziJungle {
    val BUSHES = setOf(2892, 2893)
    val TREES = setOf(2889, 2890)
    val DENSE = BUSHES + TREES
    const val SLASHED_BUSH = 2894

    /** The first free row north of the band and the rows it covers. */
    const val NORTH_EDGE = 2943
    val BAND = 2935..2942

    /** One step from [from] towards the [width] x [length] loc at [loc]; null while he stands inside it. */
    fun towards(
        from: Tile,
        loc: Tile,
        width: Int,
        length: Int,
    ): Pair<Int, Int>? {
        val dx = from.x - from.x.coerceIn(loc.x, loc.x + width - 1)
        val dz = from.z - from.z.coerceIn(loc.z, loc.z + length - 1)
        if (dx == 0 && dz == 0) return null
        return if (abs(dx) > abs(dz)) (if (dx > 0) -1 else 1) to 0 else 0 to (if (dz > 0) -1 else 1)
    }

    /** Where a player who came from [from] in direction [step] ends: past the loc, or on its last tile when nothing can stand behind it. */
    fun otherSide(
        from: Tile,
        loc: Tile,
        width: Int,
        length: Int,
        step: Pair<Int, Int>,
        standable: (Tile) -> Boolean,
    ): Tile {
        fun inside(tile: Tile) = tile.x in loc.x until loc.x + width && tile.z in loc.z until loc.z + length
        var tile = from
        var steps = 0
        while (!inside(tile) && steps++ < 3) tile = tile.transform(step.first, step.second)
        var last = tile
        while (inside(tile)) {
            last = tile
            tile = tile.transform(step.first, step.second)
        }
        return if (standable(tile)) tile else last
    }
}
