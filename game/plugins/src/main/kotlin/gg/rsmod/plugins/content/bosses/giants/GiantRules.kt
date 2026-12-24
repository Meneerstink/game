package gg.rsmod.plugins.content.bosses.giants

/** The numbers and choices of Obor and Bryophyta (OSRS Wiki "Obor", "Bryophyta", "Growthling", 24-12-2026), free of the game for the tests. */
object GiantRules {
    const val ATTACK_TICKS = 6
    /** OSRS: clicking the chest brings the giant back 9 seconds later. */
    const val RESPAWN_TICKS = 15
    /** How far the giants reach with their ranged and magic attack before they walk closer. */
    const val REACH = 10

    // ------------------------------------------------------------------ Obor

    const val OBOR_MELEE_MAX = 22
    const val OBOR_RANGED_MAX = 26
    const val KNOCKBACK_TILES = 6
    const val KNOCKDOWN_STUN_TICKS = 2

    enum class OborAttack { MELEE, RANGED }

    /**
     * Out of reach he always stamps. Beside him: Protect from Melee makes it half stamps, Protect from Missiles a third, and without
     * either he only swings his club. [roll] is 0..5.
     */
    fun oborAttack(beside: Boolean, protectMelee: Boolean, protectMissiles: Boolean, roll: Int): OborAttack =
        when {
            !beside -> OborAttack.RANGED
            protectMelee -> if (roll < 3) OborAttack.MELEE else OborAttack.RANGED
            protectMissiles -> if (roll < 2) OborAttack.RANGED else OborAttack.MELEE
            else -> OborAttack.MELEE
        }

    /** After a stamp from afar he walks up to a player who prays against it, and one time in three to anyone else. [roll] is 0..2. */
    fun oborApproaches(protectMissiles: Boolean, roll: Int): Boolean = protectMissiles || roll == 0

    /** Protect from Missiles halves his stamp instead of stopping it. */
    fun stampMax(protectMissiles: Boolean): Int = if (protectMissiles) OBOR_RANGED_MAX / 2 else OBOR_RANGED_MAX

    enum class Club { PLAIN, KNOCKBACK, KNOCKDOWN }

    /** A quarter of his swings throws the player back, and a third of those knocks them down instead. [roll] is 0..11. */
    fun club(roll: Int): Club = when {
        roll == 0 -> Club.KNOCKDOWN
        roll < 3 -> Club.KNOCKBACK
        else -> Club.PLAIN
    }

    // ------------------------------------------------------------------ Bryophyta

    const val BRYOPHYTA_MELEE_MAX = 16
    const val BRYOPHYTA_MAGIC_MAX = 10
    const val POISON = 8
    const val GROWTHLINGS = 3
    const val GROWTHLING_PAUSE_TICKS = 20
    const val GROWTHLING_ATTACK_TICKS = 4
    const val GROWTHLING_MAX = 5

    /** Below three quarters of her health one attack in five calls the growthlings, when none is left of the last call. [roll] is 0..4. */
    fun callsGrowthlings(hitpoints: Int, maximum: Int, alive: Int, sinceLast: Int, roll: Int): Boolean =
        hitpoints * 4 < maximum * 3 && alive == 0 && sinceLast >= GROWTHLING_PAUSE_TICKS && roll == 0

    /** She cannot be hurt while a growthling lives. */
    fun bryophytaDamage(damage: Int, growthlings: Int): Int = if (growthlings > 0) 0 else damage

    /** A growthling only dies to an axe or secateurs: without one worn the last hitpoint stays. */
    fun growthlingDamage(damage: Int, hitpoints: Int, cutter: Boolean): Int = if (cutter || damage < hitpoints) damage else hitpoints - 1

    /** An axe or secateurs used on a growthling finishes it at two hitpoints or fewer. */
    fun weakEnough(hitpoints: Int): Boolean = hitpoints <= 2
}
