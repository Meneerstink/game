package gg.rsmod.plugins.content.bosses.kraken

import gg.rsmod.plugins.api.HitType

/**
 * Numbers of the Kraken, his tentacles and the cave krakens, without a world around them. OSRS Wiki ("Kraken", "Enormous Tentacle",
 * "Cave kraken"); flight, explosive and respawn timing: TSPS-241 (recorded in OSRS).
 */
object KrakenRules {
    /** OSRS ids of a whirlpool and what comes out of it. */
    enum class Kind(
        val whirlpool: Int, val surfaced: Int, val attackTicks: Int, val maxHit: Int,
        /** Protect from Magic does nothing against it. */
        val typeless: Boolean,
        val projectile: Int, val impact: Int, val rise: Int, val attack: Int, val death: Int, val deathTicks: Int,
    ) {
        KRAKEN(496, 494, 4, 28, true, 156, 157, rise = 7135, attack = 3992, death = 3993, deathTicks = 4),
        TENTACLE(5534, 5535, 4, 2, true, 162, 163, rise = 3860, attack = 3618, death = 3620, deathTicks = 2),
        CAVE_KRAKEN(493, 492, 6, 13, false, 162, 163, rise = 7135, attack = 3992, death = 3993, deathTicks = 4),
    }

    /** From how far a whirlpool can be disturbed, and how far they reach themselves. */
    const val REACH = 10

    /** Client cycle on which a magic attack over [distance] tiles arrives. */
    fun flightEnd(distance: Int) = 46 + 10 * distance
    fun hitTicks(distance: Int) = maxOf(1, flightEnd(distance) / 30)

    /** Mod Ash, 6 September 2023: a ranged hit is divided by seven with a floor of 1, a 0 stays 0; melee does nothing at all. */
    fun damageTaken(type: HitType, damage: Int): Int = when (type) {
        HitType.RANGE -> if (damage <= 0) 0 else maxOf(1, damage / 7)
        HitType.MELEE -> 0
        else -> damage
    }

    // ------------------------------------------------------------------ fishing explosive

    const val EXPLOSIVE_START = 28
    fun explosiveEnd(distance: Int) = 46 + 35 * distance
    /** The tentacles rise two ticks after it lands and the Kraken two ticks after them. */
    fun tentaclesRise(distance: Int) = (explosiveEnd(distance) + 29) / 30 + 2
    const val KRAKEN_AFTER = 2
    const val RISE_ATTACK_DELAY = 1

    // ------------------------------------------------------------------ coming back

    val RESPAWN = 10..14
    const val TENTACLE_RESPAWN = 25
    /** The cave krakens' respawn time is not recorded; the donor's default for this size of monster. */
    const val CAVE_RESPAWN = 25

    // ------------------------------------------------------------------ Lieve McCracken

    const val TENTACLES_NEEDED = 10
    fun tentacles(count: Int) = if (count == 1) "one tentacle" else "$count tentacles"
    fun more(count: Int) = if (count == 1) "one more tentacle" else "${if (count == 0) "no" else "$count"} more tentacles"
}
