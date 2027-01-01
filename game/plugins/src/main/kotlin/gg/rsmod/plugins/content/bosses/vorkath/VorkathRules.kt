package gg.rsmod.plugins.content.bosses.vorkath

import gg.rsmod.plugins.content.combat.formula.DragonfireTable.Potion

/**
 * Vorkath's numbers. Rules and maxima: OSRS Wiki "Vorkath", "Vorkath/Strategies" and "Dragonfire/Vorkath"; timings, weights and the
 * acid pattern: TSPS-241 `bosses/vorkath/` (measured there in recorded OSRS fights).
 */
object VorkathRules {
    enum class Attack(val weight: Int) { RANGED(30), MAGIC(24), DRAGONFIRE(15), VENOM(11), FIREBALL(11), PRAYER(8), MELEE(19) }
    enum class Special { ACID, SPAWN }

    const val HITPOINTS = 750
    const val ATTACK_TICKS = 5
    const val STANDARDS_BEFORE_SPECIAL = 6
    const val DISTANCE = 10

    /** From the poke to her rise, and from her rise to the first attack when the player leaves her be. */
    const val WAKE_ANIMATION_TICKS = 1
    const val RISE_TICKS = 8
    const val FIRST_ATTACK_TICKS = 13

    const val MELEE_MAX = 32
    const val RANGED_MAX = 32
    const val MAGIC_MAX = 30

    /** The attack for one [roll] in 0 until [weight]; her bite only counts when the player stands beside her. */
    fun weight(beside: Boolean) = Attack.values().sumOf { if (it == Attack.MELEE && !beside) 0 else it.weight }
    fun attack(roll: Int, beside: Boolean): Attack {
        var left = roll
        for (attack in Attack.values()) {
            if (attack == Attack.MELEE && !beside) continue
            if (left < attack.weight) return attack
            left -= attack.weight
        }
        error("roll $roll is outside ${weight(beside)}")
    }

    fun other(special: Special) = if (special == Special.ACID) Special.SPAWN else Special.ACID

    // ------------------------------------------------------------------ flights

    const val SHOT_DELAY = 30
    fun shotEnd(distance: Int) = 70 + 5 * distance
    fun landTicks(endCycle: Int) = maxOf(1, endCycle / 30)

    // ------------------------------------------------------------------ dragonfire

    /** What stops part of her breath. An ancient wyvern shield stops a little less than the other dragonfire shields (Wiki 25 / 20). */
    data class Protection(val shield: Boolean, val wyvernShield: Boolean, val prayer: Boolean, val potion: Potion)

    /** The breath's own maximum before a potion; [resisted] = the player won the magic accuracy roll, which only matters unprotected. */
    fun breathCap(protection: Protection, resisted: Boolean): Int = when {
        protection.wyvernShield -> 25
        protection.shield -> 20
        protection.prayer -> 30
        resisted -> 50
        else -> 80
    }

    /** Wiki "Dragonfire" (Mod Ash): a potion takes its share off after the roll. */
    fun potionReduction(potion: Potion) = when (potion) { Potion.NONE -> 0; Potion.ANTIFIRE -> 10; Potion.SUPER_ANTIFIRE -> 20 }
    fun breathDamage(roll: Int, potion: Potion) = maxOf(0, roll - potionReduction(potion))

    // ------------------------------------------------------------------ dragonfire bomb

    val FIREBALL_DAMAGE = 80..120
    const val FIREBALL_THROW_TICKS = 1
    const val FIREBALL_LAND_TICKS = 4
    fun fireballDamage(roll: Int, distance: Int) = when (distance) { 0 -> roll; 1 -> roll / 2; else -> 0 }

    // ------------------------------------------------------------------ acid

    data class Spot(val x: Int, val z: Int)

    const val ACID_LAND_TICKS = 3
    const val RAPID_START_TICKS = 4

    /**
     * Owner 1-1-2027 ("ik zie zijn voeten lopen alsof die rent terwijl die in osrs gewoon stilstaat en draait"): from its 92nd of 225 frames on
     * (12.3 ticks) sequence 7957 steps with the legs. She stops it just before, and stands and turns through the rest of the rapid fire.
     */
    const val ACID_STILL_TICKS = 11
    const val RAPID_SHOTS = 25
    const val ACID_END_TICKS = RAPID_START_TICKS + RAPID_SHOTS - 1
    val RAPID_DAMAGE = 25..41
    val ACID_DAMAGE = 1..10
    private const val GRID_X = 2262
    private const val GRID_Z = 4055
    private const val CELLS = 7

    /** One pool in every 3x3 cell around her, two along each edge of the crater, and one under the player. [pick] gives 0, 1 or 2. */
    fun acidSpots(player: Spot, pick: () -> Int): Set<Spot> = buildSet {
        for (cx in 0 until CELLS) for (cz in 0 until CELLS)
            if (cx != CELLS / 2 || cz != CELLS / 2) add(Spot(GRID_X + cx * 3 + pick(), GRID_Z + cz * 3 + pick()))
        val last = CELLS * 3
        for (offset in listOf(4, 14)) {
            add(Spot(GRID_X + offset + pick(), GRID_Z - 1))
            add(Spot(GRID_X + offset + pick(), GRID_Z + last))
            add(Spot(GRID_X - 1, GRID_Z + offset + pick()))
            add(Spot(GRID_X + last, GRID_Z + offset + pick()))
        }
        add(player)
    }

    // ------------------------------------------------------------------ zombified spawn

    const val SPAWN_HITPOINTS = 38
    const val SPAWN_MAX_DAMAGE = 60
    const val SPAWN_FUSE_TICKS = 60
    const val FREEZE_TICKS = 100
    const val SPAWN_LAND_TICKS = 4
    /** Wiki: it lands well away from the player; the donor tries these distances in turn. */
    val SPAWN_DISTANCES = listOf(8, 7, 9, 6, 10)
    /** Crumble Undead kills it at once, unless the caster's magic attack bonus is this low or lower. */
    const val CRUMBLE_MIN_BONUS = -64
    fun spawnDamage(hitpoints: Int) = hitpoints.coerceIn(0, SPAWN_HITPOINTS) * SPAWN_MAX_DAMAGE / SPAWN_HITPOINTS

    // ------------------------------------------------------------------ loot

    /** Clear of her wings and tail (SPELER-20270101-13: next to her 7x7 it lay under her), nearest to the player first; offsets from her south-west tile. */
    val LOOT_OFFSETS = listOf(-4 to -4, 3 to -4, 10 to -4, -4 to 3, 10 to 3, -4 to 10, 3 to 10, 10 to 10)
    /** Wiki: her head always drops on the fiftieth kill. */
    const val HEAD_KILL = 50
}
