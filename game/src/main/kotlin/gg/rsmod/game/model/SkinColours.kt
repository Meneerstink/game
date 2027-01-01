package gg.rsmod.game.model

/**
 * 78legacy INTRO-NIEUW/16 (Character Creator v3.1, goedgekeurd 11-12): de vaste index-tabel van de huidkleuren.
 * Index 0-11 = de 12 huidkleuren van de cache (gratis). Vanaf 12 = de extra kleuren van de client
 * (2011scape-client SkinColours78.HSL, ZELFDE volgorde - nooit wijzigen, alleen achteraan toevoegen).
 * Wie welke kleur mag kiezen: [allowed] (de server weigert elke andere index).
 */
object SkinColours {
    enum class Tier { FREE, MEMBER, UNLOCK, CANDIDATE }

    data class Skin(
        val index: Int,
        val name: String,
        val tier: Tier,
        val hsl: Triple<Int, Int, Int>,
    )

    const val CACHE_COUNT = 12
    const val FIRST_EXTRA = 12

    /** Once one of the six Deadman colours, free since 1-1-2027; its index and its (now unused) bit in a save stay where they are. */
    const val GOBLIN = 24

    /** The colours 22-27 have the bits 0-5 of `unlocked_skins`, whatever their tier is now: a save keeps meaning the same colours. */
    val UNLOCK_BITS = 22..27
    const val ALL_UNLOCKED = 0x3F

    val EXTRA: List<Skin> =
        listOf(
            "Toxic Pink" to Triple(56, 7, 80),
            "Toxic Green" to Triple(20, 7, 62),
            "Toxic Yellow" to Triple(11, 7, 76),
            "Electric Blue" to Triple(40, 7, 64),
            "Void" to Triple(48, 7, 48),
            "Aqua Spirit" to Triple(30, 7, 64),
            "Royal Gold" to Triple(7, 6, 60),
            "Ghost" to Triple(36, 1, 120),
            "Hellfire" to Triple(2, 7, 52),
            "Midnight" to Triple(42, 6, 30),
            "Deadman Crimson" to Triple(62, 7, 34),
            "Revenant" to Triple(23, 4, 88),
            "Goblin" to Triple(15, 5, 44),
            "Troll Stone" to Triple(38, 2, 58),
            "Frost Giant" to Triple(34, 6, 98),
            "Shadow" to Triple(45, 2, 14),
            "Periwinkle" to Triple(46, 5, 88),
            "Bubblegum" to Triple(59, 6, 104),
            "Zombie" to Triple(18, 3, 56),
            "Radioactive" to Triple(16, 7, 94),
            "Cherry Bomb" to Triple(63, 7, 66),
            "Pumpkin" to Triple(5, 7, 72),
            "Ultraviolet" to Triple(44, 7, 54),
            "Abyss" to Triple(52, 7, 22),
            "Coral" to Triple(1, 6, 88),
            "Swamp" to Triple(28, 5, 34),
        ).mapIndexed { i, (name, hsl) ->
            val tier =
                when (i) {
                    in 0..9 -> Tier.MEMBER
                    GOBLIN - FIRST_EXTRA -> Tier.FREE // owner 1-1-2027: 'Goblin ook een gratis kleur maken'
                    in 10..15 -> Tier.UNLOCK
                    in 16..17 -> Tier.FREE
                    in 19..24 -> Tier.MEMBER // owner 1-1-2027: 'voeg er nog 6 speciale toe' - Radioactive to Coral
                    else -> Tier.CANDIDATE
                }
            Skin(FIRST_EXTRA + i, name, tier, hsl)
        }

    /** hoogste geldige index (client-tabel) */
    val MAX_INDEX = FIRST_EXTRA + EXTRA.size - 1

    fun byIndex(index: Int): Skin? = EXTRA.firstOrNull { it.index == index }

    fun tierOf(index: Int): Tier? =
        when {
            index in 0 until CACHE_COUNT -> Tier.FREE
            else -> byIndex(index)?.tier
        }

    fun indicesOf(tier: Tier): List<Int> =
        (0 until CACHE_COUNT).filter { tier == Tier.FREE } + EXTRA.filter { it.tier == tier }.map { it.index }

    /** The Deadman colours in an `unlocked_skins` value. */
    fun unlockedIn(mask: Int): Set<Int> = indicesOf(Tier.UNLOCK).filter { (mask ushr (it - UNLOCK_BITS.first)) and 1 == 1 }.toSet()

    /**
     * Mag een speler met deze rechten huid [index] houden? Kandidaten (nog niet gekozen door de eigenaar) en indexen buiten de
     * tabel: nooit. 78 Legendary Member = alles van 78 Member (eigenaar 11-12, INTRO-NIEUW/29).
     */
    fun allowed(
        index: Int,
        member: Boolean,
        legendary: Boolean,
        unlocked: Set<Int>,
    ): Boolean =
        when (tierOf(index)) {
            Tier.FREE -> true
            Tier.MEMBER -> member || legendary
            Tier.UNLOCK -> index in unlocked
            Tier.CANDIDATE, null -> false
        }
}
