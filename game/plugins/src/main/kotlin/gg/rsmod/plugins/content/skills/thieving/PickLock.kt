package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.ext.interpolate

/**
 * The thieving doors with their own chances (night run 31-12). They all shared one curve before, the one of the south door in East Ardougne.
 * Levels, experience, chances out of 256 and traps: the OSRS Wiki page of each door ("Skilling success chart", from Jagex). "The door does not
 * need to be picked from the inside - it will just open if attempted."
 */
object PickLock {
    /** [low] at Thieving 1, [high] at 99, out of 256; [again] is what every failed attempt adds to both ends (four attempts at most). */
    class Lock(val low: Int, val high: Int, val again: Int = 0) {
        fun chance(
            level: Int,
            failed: Int = 0,
        ): Int = failed.coerceIn(0, 3).let { interpolate(low + again * it, high + again * it, level) }
    }

    /** Rolled before the lock; a failure costs [percent] of the Hitpoints ([ofMaximum]: of the maximum, else of what is left) and ends the attempt. */
    class Trap(val low: Int, val high: Int, val percent: Int, val ofMaximum: Boolean = false) {
        fun avoided(
            level: Int,
            roll: Int,
        ): Boolean = roll < interpolate(low, high, level)

        fun damage(
            current: Int,
            maximum: Int,
        ): Int = (if (ofMaximum) maximum else current) * percent / 100
    }

    class Door(
        val tile: Tile,
        val level: Int,
        val xp: Double,
        val lock: Lock,
        /** The curve with a lockpick in the inventory, when it matters. */
        val withLockpick: Lock = lock,
        val requiresLockpick: Boolean = false,
        val failXp: Double = 0.0,
        val trap: Trap? = null,
        /** The side that opens without picking; null = both sides are locked (a cell). */
        val inside: ((Tile) -> Boolean)? = null,
    )

    private val EAST_ARDOUGNE = Lock(32, 250)
    private val HAM_STORE = Lock(10, 254)
    private val HAM_STORE_LOCKPICK = Lock(60, 300)
    private val AXE_HUT = Lock(24, 175)
    private val PIRATES = Lock(12, 87)
    private val HARD = Lock(4, 40) // Ardougne Castle and the Yanille dungeon
    private val CASTLE_TRAP = Trap(200, 270, percent = 10, ofMaximum = true)

    val DOORS =
        listOf(
            // East Ardougne: the house with the chest upstairs. The Wiki has no chart for the north door, so it uses the south one's.
            Door(Tile(2672, 3308, 0), 1, 3.8, EAST_ARDOUGNE, inside = { it.x > 2672 }),
            Door(Tile(2672, 3301, 0), 16, 15.0, EAST_ARDOUGNE, inside = { it.x > 2672 }),
            // Ross' house: 12% to 98% past the trap, then 1% to 15% for the lock.
            Door(Tile(2610, 3316, 0), 13, 15.0, Lock(2, 38), trap = Trap(30, 250, percent = 10), inside = { it.x > 2610 }),
            // Magic axe hut (deep Wilderness)
            Door(Tile(3190, 3957, 0), 23, 22.5, AXE_HUT, requiresLockpick = true, inside = { it.z > 3957 }),
            Door(Tile(3191, 3963, 0), 23, 22.5, AXE_HUT, requiresLockpick = true, inside = { it.z < 3963 }),
            // The cell of the H.A.M. Hideout: every failed attempt helps
            Door(Tile(3183, 9611, 0), 1, 3.8, Lock(10, 252, again = 20), Lock(60, 300, again = 20), failXp = 0.5),
            // H.A.M. Storerooms
            Door(Tile(2567, 5192, 0), 23, 3.8, HAM_STORE, HAM_STORE_LOCKPICK, failXp = 0.5, inside = { it.x >= 2567 }),
            Door(Tile(2567, 5198, 0), 23, 3.8, HAM_STORE, HAM_STORE_LOCKPICK, failXp = 0.5, inside = { it.x >= 2567 }),
            Door(Tile(2576, 5192, 0), 23, 3.8, HAM_STORE, HAM_STORE_LOCKPICK, failXp = 0.5, inside = { it.x <= 2576 }),
            Door(Tile(2576, 5198, 0), 23, 3.8, HAM_STORE, HAM_STORE_LOCKPICK, failXp = 0.5, inside = { it.x <= 2576 }),
            // Chaos Druid Tower
            Door(Tile(2565, 3356, 0), 46, 37.5, Lock(8, 75), trap = Trap(220, 280, percent = 6), inside = { it.x < 2565 }),
            // Ardougne Castle, first floor
            Door(Tile(2579, 3286, 1), 61, 50.0, HARD, trap = CASTLE_TRAP, inside = { it.x <= 2579 }),
            Door(Tile(2579, 3307, 1), 61, 50.0, HARD, trap = CASTLE_TRAP, inside = { it.x <= 2579 }),
            // Port Sarim jail
            Door(Tile(3018, 3187, 0), 1, 4.0, Lock(0, 100, again = 70), Lock(60, 300, again = 75), failXp = 0.5),
            // Yanille Agility Dungeon: from the basement of the house into the dungeon
            Door(Tile(2601, 9482, 0), 82, 50.0, HARD, requiresLockpick = true, inside = { it.z >= 9482 }),
            // Pirates' Hideout (deep Wilderness)
            Door(Tile(3044, 3956, 0), 39, 35.0, PIRATES, requiresLockpick = true, inside = { it.x <= 3044 }),
            Door(Tile(3041, 3959, 0), 39, 35.0, PIRATES, requiresLockpick = true, inside = { it.z <= 3959 }),
            Door(Tile(3038, 3956, 0), 39, 35.0, PIRATES, requiresLockpick = true, inside = { it.x >= 3038 }),
        )

    fun doorAt(tile: Tile): Door? = DOORS.firstOrNull { it.tile.sameAs(tile) }
}
