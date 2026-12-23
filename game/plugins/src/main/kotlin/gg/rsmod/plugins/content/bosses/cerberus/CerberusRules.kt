package gg.rsmod.plugins.content.bosses.cerberus

import gg.rsmod.plugins.content.combat.formula.DragonfireTable.Potion

/** Cerberus's numbers. OSRS Wiki "Cerberus/Strategies"; what the Wiki leaves open comes from TSPS-241 (recorded in OSRS) and is marked. */
object CerberusRules {
    const val MAX_HIT = 23
    const val ATTACK_TICKS = 6
    const val DISTANCE = 10
    const val RESPAWN_TICKS = 15
    /** Recorded: she stands up in 3 ticks and attacks a tick later. */
    const val FIRST_ATTACK_TICKS = 4

    enum class Special { TRIPLE, SOULS, LAVA }

    /**
     * What her [attack]-th attack is, counted from 1: the first and every tenth after it is the triple attack, below 400 hitpoints every
     * seventh calls the souls, below 200 every fifth spews lava. [skip]: "a 10% chance that Cerberus will not use" souls or lava when due.
     */
    fun special(attack: Int, hitpoints: Int, skip: Boolean): Special? = when {
        (attack - 1) % 10 == 0 -> Special.TRIPLE
        hitpoints < 400 && attack % 7 == 0 -> Special.SOULS.takeIf { !skip }
        hitpoints < 200 && attack % 5 == 0 -> Special.LAVA.takeIf { !skip }
        else -> null
    }

    const val SKIP_PERCENT = 10

    /** Ticks between the magic, ranged and melee part of the triple attack (TSPS-241). */
    const val TRIPLE_SPACING = 2

    fun magicDelay(distance: Int) = 1 + (1 + distance) / 3
    fun rangedDelay(distance: Int) = 1 + (3 + distance) / 6

    // ------------------------------------------------------------------ souls

    const val SOUL_DAMAGE = 30
    const val SOUL_DRAIN = 30
    /** From her south-west tile: they come from behind the skull and stop in a row behind her (Near Reality; TSPS-241 has the same row). */
    const val SOUL_ROW_Z = 6
    const val SOUL_WALK = 9
    /** Recorded: the western soul attacks 14 ticks after the howl, the others two ticks after each other. */
    const val SOUL_FIRST_TICKS = 14
    const val SOUL_SPACING = 2
    const val SOUL_BACK_TICKS = 3

    fun soulDrain(spectral: Boolean) = if (spectral) SOUL_DRAIN / 2 else SOUL_DRAIN

    // ------------------------------------------------------------------ lava

    const val POOLS = 3
    const val POOL_SPREAD = 3
    const val LAVA_LAND_TICKS = 2
    const val LAVA_LAND_DAMAGE = 10
    const val LAVA_EVERY = 2
    /** TSPS-241; the Wiki only says "a few seconds". */
    const val LAVA_LASTS = 10

    /** Standing in a pool: 15, less with protection against dragonfire. */
    fun lavaDamage(shield: Boolean, protectFromMagic: Boolean, potion: Potion): Int = when {
        potion == Potion.SUPER_ANTIFIRE -> 11
        shield || potion == Potion.ANTIFIRE && protectFromMagic -> 12
        else -> 15
    }

    // ------------------------------------------------------------------ the winch

    fun peek(inside: Int) = when (inside) {
        0 -> "No adventurers are inside the cave."
        1 -> "1 adventurer is inside the cave."
        else -> "$inside adventurers are inside the cave."
    }

    private val WORDS = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

    fun heard(cave: String, inside: Int) =
        if (inside == 1) "One adventurer is in the $cave cave." else "${WORDS.getOrNull(inside) ?: inside} adventurers are in the $cave cave."
}
