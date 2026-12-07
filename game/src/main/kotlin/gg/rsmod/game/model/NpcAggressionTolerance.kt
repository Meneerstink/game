package gg.rsmod.game.model

import kotlin.math.abs

/** The two most recently established 21-by-21 tolerance areas (OSRS Wiki: Tolerance). */
class NpcAggressionTolerance {
    private var previousCenter: Tile? = null
    private var latestCenter: Tile? = null
    private var startCycle = 0

    fun update(tile: Tile, cycle: Int) {
        if (latestCenter.contains(tile) || previousCenter.contains(tile)) return

        previousCenter = latestCenter
        latestCenter = tile
        startCycle = cycle
    }

    fun allowsAggression(cycle: Int, duration: Int): Boolean =
        when (duration) {
            Int.MAX_VALUE -> true
            Int.MIN_VALUE -> false
            else -> latestCenter == null || cycle - startCycle < duration
        }

    private fun Tile?.contains(tile: Tile): Boolean =
        this != null && abs(x - tile.x) <= RADIUS && abs(z - tile.z) <= RADIUS

    private companion object {
        const val RADIUS = 10
    }
}
