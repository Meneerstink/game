package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.model.Tile

/**
 * OSRS Wiki "Demonic Ruins" (31-12-2026): "Standing inside this area will restore 1 prayer point every 5 game ticks"; the 24x32 area is
 * 3272-3303, 3872-3895 on the ground floor, and entering it gives [MESSAGE].
 */
object DemonicRuins {
    const val REGION = 13116
    const val RESTORE_TICKS = 5
    const val MESSAGE = "A dark and ancient energy is emitted from the ruins granting you faster prayer restoration."

    fun contains(tile: Tile): Boolean = tile.height == 0 && tile.x in 3272..3303 && tile.z in 3872..3895

    /** Ticks spent inside after this tick (0 = outside). */
    fun next(
        tile: Tile,
        inside: Int,
    ): Int = if (contains(tile)) inside + 1 else 0
}
