package gg.rsmod.plugins.content.bosses.sire

/** The numbers of the Abyssal Sire (OSRS Wiki "Abyssal Sire/Strategies", timings from TSPS-241 recorded in OSRS), without a world. */
object AbyssalSireRules {
    const val FIRST_ATTACK_TICKS = 10
    const val SEATED_ATTACK_TICKS = 7
    /** OSRS Wiki "Abyssal Sire": attack speed 7 in every phase (TSPS has 6; the Wiki goes before a donor). */
    const val ATTACK_TICKS = 7
    /** Ranged or magic damage that knocks it out, and for how long. */
    const val STUN_DAMAGE = 75
    const val STUN_TICKS = 46
    /** While its tentacles move a hit on a lung does no more than this. */
    const val LUNG_SHIELDED_MAX = 3
    const val MOBILISE_TICKS = 11
    const val MELEE_DISTANCE = 2
    const val RETREAT_PERCENT = 50
    const val APOCALYPSE_PERCENT = 35
    const val PANIC_TICKS = 6
    val PANIC_POOL_TICKS = 6..11
    val WAVE_TICKS = 4..7
    const val BLAST_RADIUS = 4
    const val BLAST_MAX = 96
    const val MINION_CAP = 15
    const val MINION_LAND_TICKS = 6
    const val MINION_GROWN_TICKS = 20
    const val MINION_ATTACK_TICKS = 4
    const val SPAWN_MAX = 4
    const val SCION_MELEE_MAX = 10
    const val SCION_RANGED_MAX = 16
    const val TENTACLE_TICKS = 4
    const val POOL_LAST_TICK = 4
    /** The owner has left it alone for a minute: it goes back to sleep. */
    const val IDLE_TICKS = 100
    const val RESPAWN_TICKS = 25

    enum class Melee { POOL, DOUBLE_WHIPS, WHIP, HOOK }

    /** What it does to a player at its feet, for a roll of 0..99: 14% a pool, the rest 25% double whips, 40% whip, 35% hook. */
    fun melee(roll: Int): Melee = when {
        roll < 14 -> Melee.POOL
        roll < 36 -> Melee.DOUBLE_WHIPS
        roll < 70 -> Melee.WHIP
        else -> Melee.HOOK
    }

    /** The damage range of a pool [age] ticks after it landed, [away] tiles from its middle; null when it does nothing. */
    fun poolDamage(age: Int, away: Int): IntRange? = when (away) {
        0 -> when (age) { 2 -> 8..26; 3 -> 6..17; 4 -> 3..9; else -> null }
        1 -> when (age) { 2 -> 2..9; 3 -> 1..8; 4 -> 1..5; else -> null }
        else -> null
    }

    /** Protect from Melee takes a fifth off a tentacle's hit. */
    fun tentacleMax(prayed: Boolean) = if (prayed) 24 else 30

    /** Before its last stage a hit never takes its last hitpoint. */
    fun floored(damage: Int, hitpoints: Int, canDie: Boolean): Int = if (canDie) damage else minOf(damage, maxOf(0, hitpoints - 1))
}
