package gg.rsmod.plugins.content.areas.godwars.nex

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.areas.godwars.nex.NexEncounter.Phase
import kotlin.math.ceil

/**
 * SPELER-20261220-2 (eigenaar 20-12 'nex compleet nakijken langs de donors'): Nex's fight follows the OSRS rules. Replaces the
 * Darkan rev-727 port (NexDarkanRules: attack-counter specials, 50 hit cap, x0.6 protection), which was the RS fight, not OSRS.
 * The 667 animations, graphics and sounds stay.
 *
 * Source: TSPS-241 (OSRS rev 234, rsprox captures + OSRS Wiki), import-source/donors/runeserver-1712/TSPS-241/docs/nex.md and
 * server/plugins/bosses/nex/{Fight,Attacks,Specials,Mages}.Nex.js + server/plugins/bosses/data/nex.json:
 * - Fight.act(): an attack every 4 ticks; a special when one is due (the phase's first attack, 4 ticks after its line) or after 5
 *   auto attacks. Each phase has two specials (lanes) that take turns; the next phase starts in the lane of the last special.
 * - Each special returns its own wait until her next attack (nextAttackTicks).
 * - Attacks.attack(): melee (27) only when her target stands straight beside her body, at most 3 in a row; otherwise the phase's
 *   spell. Protection prayers: melee x0.2 (Zaros x1/3), magic/ranged x0.5. No hit cap on hits on Nex.
 */
object NexOsrsRules {
    /** nex.json specials.*.nextAttackTicks. */
    enum class Special(val hold: Int) {
        VIRUS(4),
        DASH(12),
        DARKNESS(4),
        SMASH(4),
        SIPHON(10),
        SACRIFICE(8),
        PRISON(8),
        CONTAINMENT(6),
    }

    /** nex.json fight.phases[].specials: lane 0 and lane 1 of each phase. */
    fun lanes(phase: Phase): List<Special> =
        when (phase) {
            Phase.SMOKE -> listOf(Special.VIRUS, Special.DASH)
            Phase.SHADOW -> listOf(Special.DARKNESS, Special.SMASH)
            Phase.BLOOD -> listOf(Special.SIPHON, Special.SACRIFICE)
            Phase.ICE -> listOf(Special.PRISON, Special.CONTAINMENT)
            Phase.ZAROS -> emptyList()
        }

    const val ATTACK_SPEED = 4

    /** fight.specialEvery 6: a special once 5 auto attacks (specialEvery - 1) followed the last one. */
    const val AUTOS_BEFORE_SPECIAL = 5

    /** fight.specialAfterPhaseTicks / spawn.firstAttackTick - fillTick: her first attack of a phase, 4 ticks after its line. */
    const val PHASE_START_TICKS = 4

    /**
     * Fight.act() + startPhase(): which special (or null = an auto attack) comes next. Pure state, no world: tests drive it.
     */
    class Schedule {
        var lane = 0
            private set
        var lastLane: Int? = null
            private set
        var autosSinceSpecial = 0
            private set
        var specialDue = false
            private set

        /** startPhase: the phase opens with a special, in the lane of the last special (lane 0 at the very start). */
        fun phaseStarted(phase: Phase) {
            specialDue = lanes(phase).isNotEmpty()
            autosSinceSpecial = 0
            lane = lastLane ?: 0
        }

        fun next(phase: Phase): Special? {
            val lanes = lanes(phase)
            if (lanes.isEmpty()) return null
            if (!specialDue && autosSinceSpecial < AUTOS_BEFORE_SPECIAL) return null
            return lanes[lane % lanes.size]
        }

        fun specialDone(phase: Phase) {
            specialDue = false
            autosSinceSpecial = 0
            lastLane = lane
            lane = (lane + 1) % lanes(phase).size.coerceAtLeast(1)
        }

        fun autoDone() {
            autosSinceSpecial++
        }

        /** A new fight starts in lane 0. */
        fun reset() {
            lane = 0
            lastLane = null
            autosSinceSpecial = 0
            specialDue = false
        }
    }

    const val MELEE_MAX = 27.0
    const val MAGIC_MAX = 33.0
    const val SHADOW_MAX = 60
    const val MAGIC_RANGE = 10
    const val MELEE_CHAIN = 3
    const val RETARGET_EVERY = 4

    /** Attacks.shadowMax: 60 beside her down to 2 at 10 tiles, rounded; beyond 10 tiles no shot. */
    fun shadowMax(distance: Int): Double? {
        if (distance > MAGIC_RANGE) return null
        val d = distance.coerceIn(1, MAGIC_RANGE)
        return Math.round(SHADOW_MAX - (d - 1) * (SHADOW_MAX - 2) / (MAGIC_RANGE - 1).toDouble()).toDouble()
    }

    /** Attacks.melee/spell prayed(): protection blocks 80% of melee (two thirds in Zaros) and half of magic and ranged. */
    fun protectionMultiplier(meleeStyle: Boolean, phase: Phase): Double =
        when {
            !meleeStyle -> 0.5
            phase == Phase.ZAROS -> 1.0 / 3.0
            else -> 0.2
        }

    /** Attacks.landed: prayer drained by a damaging hit of each phase's spell. */
    fun prayerDrain(phase: Phase, damage: Int): Int =
        if (damage <= 0) 0 else when (phase) {
            Phase.SHADOW -> ceil(damage / 10.0).toInt()
            Phase.ICE -> damage / 2
            Phase.ZAROS, Phase.BLOOD -> 5
            Phase.SMOKE -> 0
        }

    /** Blood barrage (Attacks.blood): a quarter of each damaging hit heals her. */
    fun bloodHeal(damage: Int): Int = if (damage <= 0) 0 else damage / 4

    /** Specials.FREEZE_TICKS: her ice spell freezes 15 ticks unless the player prays against magic. */
    const val ICE_FREEZE_TICKS = 15

    /** Specials.PRAYER_BLOCK_SECONDS 5 = 8 ticks of protection prayers off (drag, containment, prison). */
    const val PRAYER_BLOCK_TICKS = 8

    /** Wiki/drag: someone 2-6 tiles from her body, 1 in 4 (1 in 8 praying against magic), pulled when her smoke lands. */
    val DRAG_DISTANCE = 2..6
    fun dragChance(protectingMagic: Boolean): Double = if (protectingMagic) 0.125 else 0.25

    /** Specials.virus: 11 ticks of infection, a cough on tick 2, 5 and 8 drains 4 (2 with a gas mask/facemask/slayer helm). */
    const val VIRUS_TICKS = 11
    val VIRUS_COUGH_TICKS = intArrayOf(2, 5, 8)
    const val VIRUS_DRAIN = 4
    fun virusDrain(protected: Boolean): Int = if (protected) ceil(VIRUS_DRAIN / 2.0).toInt() else VIRUS_DRAIN

    /** The virus spreads to anyone at most one tile from a coughing player (diagonals included). */
    fun virusReaches(infected: Tile, other: Tile): Boolean =
        other.height == infected.height && maxOf(Math.abs(other.x - infected.x), Math.abs(other.z - infected.z)) <= 1

    /** Specials.darkness: 31 ticks; each tick the shade moves 40 toward its goal; 7 ticks at the darkest = 9-17 a tick. */
    const val DARKNESS_TICKS = 31
    const val DARKNESS_STEP = 40
    const val DARKNESS_CLEAR = 255
    const val DARKNESS_FAR = 200
    const val DARKNESS_NEAR = 50
    const val DARKNESS_ENGULF_AFTER = 7
    val DARKNESS_DAMAGE = 9..17

    fun darknessGoal(distance: Int): Int =
        when {
            distance <= 1 -> DARKNESS_NEAR
            distance <= 2 -> 100
            distance <= 4 -> 150
            else -> DARKNESS_FAR
        }

    fun darknessStep(current: Int, goal: Int): Int =
        if (current > goal) maxOf(goal, current - DARKNESS_STEP) else minOf(goal, current + DARKNESS_STEP)

    /** Dash: "There is..." then "NO ESCAPE!" on tick 5, the charge on tick 6, up to 50 to anyone in the aisle. */
    const val DASH_ESCAPE_TICK = 5
    const val DASH_MAX = 50

    /** nex.json chamber.aisles: the end tile she charges from and the zone the charge sweeps. */
    class Aisle(val end: Tile, val x: IntRange, val z: IntRange) {
        fun contains(tile: Tile): Boolean = tile.height == end.height && tile.x in x && tile.z in z
    }

    val AISLES =
        listOf(
            Aisle(Tile(2934, 5202, 0), 2926..2934, 5202..5204),
            Aisle(Tile(2924, 5192, 0), 2924..2926, 5192..5202),
            Aisle(Tile(2924, 5212, 0), 2924..2926, 5204..5214),
            Aisle(Tile(2914, 5202, 0), 2914..2924, 5202..5204),
        )

    /** Smash ("Fear the shadow!"): the shadows erupt after 4 ticks, up to 50 to anyone still on one. */
    const val SMASH_ERUPT_TICKS = 4
    const val SMASH_CLEAR_TICKS = 13
    const val SMASH_MAX = 50

    /** Siphon: she kneels 8 ticks, healing by every hit on her; one reaver per three players, 1 to 8. */
    const val SIPHON_TICKS = 8
    fun reavers(players: Int): Int = ceil(players / 3.0).toInt().coerceIn(1, 8)

    /** Sacrifice: 6 ticks to get 7 tiles from her; else up to 50 to the marked, 12 to those beside him, a third of prayer. */
    const val SACRIFICE_TICKS = 6
    const val SACRIFICE_ESCAPE = 7
    const val SACRIFICE_MAX = 50
    const val SACRIFICE_SPLASH_MAX = 12

    /** Prison: stalagmites around her target, they shatter after 8 ticks for up to 75 to anyone inside. */
    const val PRISON_TICKS = 8
    const val PRISON_MAX = 75

    /** Containment: 5 ticks after the line, icicles around her 5x5; up to 60 (half praying ranged), held 10 ticks. */
    const val CONTAINMENT_TICKS = 5
    const val CONTAINMENT_CLEAR_TICKS = 10
    const val CONTAINMENT_HOLD_TICKS = 10
    const val CONTAINMENT_MAX = 60
    fun containmentMax(protectingRanged: Boolean): Int = if (protectingRanged) CONTAINMENT_MAX / 2 else CONTAINMENT_MAX

    /** Wrath: "Taste my wrath!", up to 50 on tick 7 to anyone within 2 tiles of her centre. */
    const val WRATH_DELAY = 7
    const val WRATH_RADIUS = 2
    val WRATH_DAMAGE = 0..50

    /** Zaros: Turmoil on 1 in 4 melee hits outside Soul Split, 2 off Attack/Strength/Defence/Ranged/Magic. */
    const val TURMOIL_CHANCE = 0.25
    const val TURMOIL_DRAIN = 2

    /** Mages.Nex.js / nex.json mages: max 29 at their target, every 5 ticks. */
    const val MAGE_MAX = 29.0
    const val MAGE_SPEED = 5
    const val UMBRA_ATTACK_DRAIN = 0.15
    const val GLACIES_FREEZE_TICKS = 6

    fun cruorHeal(damage: Int): Int = damage / 4
}
