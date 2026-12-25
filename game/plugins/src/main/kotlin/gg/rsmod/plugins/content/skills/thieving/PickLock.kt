package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.plugins.api.ext.interpolate

/**
 * Chance to pick a door lock. OSRS Wiki "Door (Ross' House)": an attempt fails about 77% of the time at level 13 and about 2% at 99.
 * The wiki has no curve for most of the other doors in this file, so they all use that one (ADAPTED).
 */
object PickLock {
    private const val LOW = 32
    private const val HIGH = 251

    fun chance(level: Int): Int = interpolate(LOW, HIGH, level)

    fun succeeds(
        level: Int,
        roll: Int,
    ): Boolean = roll < chance(level)
}
