package gg.rsmod.game.sync.task

import it.unimi.dsi.fastutil.ints.IntArrayList
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap

/**
 * Who stands near a tile, made once per tick. Run 1-1-2027: every player went through all 20,000 npcs of the world every tick; with 300 bots online that
 * was 72% of the game thread. [entries] is the world's own list, [x] and [z] the tile of an entry.
 */
class NearbyGrid<T : Any>(
    private val entries: Array<T?>,
    private val x: (T) -> Int,
    private val z: (T) -> Int,
) {
    private val cells = Long2ObjectOpenHashMap<IntArrayList>()

    init {
        for (i in entries.indices) {
            val entry = entries[i] ?: continue
            cells.computeIfAbsent(key(x(entry) shr CELL_BITS, z(entry) shr CELL_BITS)) { IntArrayList() }.add(i)
        }
    }

    /** The indices in [entries] of everything within [radius] tiles and some just outside, in the order of the world's list. */
    fun near(
        centreX: Int,
        centreZ: Int,
        radius: Int,
    ): IntArray {
        val found = IntArrayList()
        for (cx in (centreX - radius shr CELL_BITS)..(centreX + radius shr CELL_BITS)) {
            for (cz in (centreZ - radius shr CELL_BITS)..(centreZ + radius shr CELL_BITS)) {
                cells.get(key(cx, cz))?.let { found.addAll(it) }
            }
        }
        return found.toIntArray().also { it.sort() }
    }

    private fun key(
        cx: Int,
        cz: Int,
    ): Long = (cx.toLong() shl 32) or (cz.toLong() and 0xFFFFFFFFL)

    private companion object {
        const val CELL_BITS = 5
    }
}
