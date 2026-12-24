package gg.rsmod.plugins.content.bosses.vault

/**
 * The numbers and choices of the rune and adamant dragons of the Lithkren Vault (OSRS Wiki "Rune dragon", "Adamant dragon", 24-12-2026;
 * the choice of attack is Zenyte's RuneDragon/AdamantDragon), free of the game for the tests.
 */
object VaultDragonRules {
    const val ATTACK_TICKS = 4
    /** How far the dragons reach with their breath, spells and bolts before they walk closer. */
    const val REACH = 8

    const val MELEE_MAX = 29
    const val RUNE_MAGIC_MAX = 26
    const val ADAMANT_MAGIC_MAX = 20
    /** The rune dragon's bolt: hits through Protect from Missiles and heals the dragon for what it dealt. */
    const val LEECH_MAX = 40

    enum class Attack { MELEE, DRAGONFIRE, MAGIC, LIGHTNING, LEECH, POISON, FORFEIT }

    /** Beside the player one attack in three still comes from the distance list. [roll] is 0..2. */
    fun closeIsDistance(roll: Int): Boolean = roll == 0

    /**
     * The rune dragon's distance list, [roll] 0..7: half dragonfire, a quarter magic, one lightning and one life leech. Lightning that
     * still sparks and a leech at full health become dragonfire.
     */
    fun rune(roll: Int, lightningActive: Boolean, fullHealth: Boolean): Attack =
        when {
            roll <= 3 -> Attack.DRAGONFIRE
            roll <= 5 -> Attack.MAGIC
            roll == 6 -> if (lightningActive) Attack.DRAGONFIRE else Attack.LIGHTNING
            else -> if (fullHealth) Attack.DRAGONFIRE else Attack.LEECH
        }

    /** The adamant dragon's distance list, [roll] 0..5: half dragonfire, then magic, the poison pool and blood forfeit. */
    fun adamant(roll: Int): Attack =
        when {
            roll <= 2 -> Attack.DRAGONFIRE
            roll == 3 -> Attack.MAGIC
            roll == 4 -> Attack.POISON
            else -> Attack.FORFEIT
        }

    // ------------------------------------------------------------------ lightning (rune)

    /** Two sparks land beside the player and burn for this many ticks. */
    const val LIGHTNING_TICKS = 7
    /** A spark hurts whoever stands within this many tiles of it. */
    const val LIGHTNING_REACH = 1

    /** Damage of one spark in one tick; insulated boots take nearly all of it. */
    fun lightningDamage(insulatedBoots: Boolean): IntRange = if (insulatedBoots) 1..2 else 4..7

    /** Where the two sparks land around the player's tile; [pick] is 0..3. */
    fun lightningTiles(pick: Int): List<Pair<Int, Int>> = pairs(pick, 1)

    // ------------------------------------------------------------------ poison (adamant)

    /** The pool hurts whoever stands within this many tiles of where it lands. */
    const val POISON_REACH = 2

    /** Damage of the pool and of each splash; poison immunity (an antipoison that still works) takes most of it. */
    fun poisonDamage(immune: Boolean): IntRange = if (immune) 4..8 else 14..25

    /** Where the one or two splashes land around the pool; [pick] is 0..3. */
    fun splashTiles(pick: Int, splashes: Int): List<Pair<Int, Int>> = pairs(pick, 2).take(splashes.coerceIn(1, 2))

    // Zenyte's OFFSETS: per pick the x of both tiles, then the z of both.
    private fun pairs(pick: Int, far: Int): List<Pair<Int, Int>> =
        when (pick.coerceIn(0, 3)) {
            0 -> listOf(far to 0, 0 to far)
            1 -> listOf(0 to far, -far to 0)
            2 -> listOf(-far to 0, 0 to -far)
            else -> listOf(-far to 0, 0 to far)
        }

    // ------------------------------------------------------------------ blood forfeit (adamant)

    /** A fifth of the hitpoints the player has left, never more than 99. */
    fun forfeitDamage(hitpoints: Int): Int = (hitpoints / 5).coerceIn(0, 99)

    /** The dragon pays a tenth of the hitpoints it has left. */
    fun forfeitCost(hitpoints: Int): Int = (hitpoints / 10).coerceAtLeast(0)
}
