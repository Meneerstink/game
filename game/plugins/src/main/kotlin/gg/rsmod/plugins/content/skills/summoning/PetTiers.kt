package gg.rsmod.plugins.content.skills.summoning

/**
 * What a battle pet is worth in a fight, in real points; 1 = a level he does not use. [magic] of a pet that does not cast is his defence against magic
 * (an npc defends against magic with his Magic level, [gg.rsmod.plugins.content.combat.formula.MagicCombatFormula]); his own attack never uses it.
 */
class PetStats(
    val tier: Int,
    val attack: Int,
    val strength: Int,
    val defence: Int,
    val hitpoints: Int,
    val magic: Int,
    val ranged: Int,
    armour: PetArmour = PetArmour.EVEN,
) {
    val accuracy: Int = when (tier) {
        1, 2, 3 -> 110
        4 -> 115
        5 -> 120
        else -> error("Invalid battle pet tier: $tier")
    }

    /** The Summoning level to bring him out (owner 2027-01-02: 1, 20, 40, 50 and 60); data/cfg/pets/pet_levels.tsv says the same for the skill guide. */
    val summoningLevel: Int = when (tier) {
        1 -> 1
        2 -> 20
        3 -> 40
        4 -> 50
        5 -> 60
        else -> error("Invalid battle pet tier: $tier")
    }

    val defenceStab = defence + armour.stab
    val defenceSlash = defence + armour.slash
    val defenceCrush = defence + armour.crush
    val defenceMagic = defence + armour.magic
    val defenceRanged = defence + armour.ranged
}

/** Defence bonus adjustments for the gear a battle pet wears. */
enum class PetArmour(val stab: Int, val slash: Int, val crush: Int, val magic: Int, val ranged: Int) {
    EVEN(0, 0, 0, 0, 0),
    PLATE(10, 15, -5, -25, 5),
    ROBES(-5, -5, -5, 30, -15),
    BOW(-10, -10, -5, 20, 5),
}

/**
 * PETS-TIERS-3012 (owner 2026-12-30: "de tiers moeten we ook combat stats instellen voor hun", his approved list
 * team\dossiers\PETS-TIERS-3012\STATSLIJST.md): five tiers, 1 the starters and 5 the strongest, and the stats of every battle pet by the weapon he holds.
 * Before that all had 300 hitpoints and level 70. The highest hits, combat level and reach stand with the pet itself ([UniquePet], [BarrowsPets.Brother]).
 * An Upgraded version has the stats of the ordinary one.
 */
object PetTiers {
    val STATS: Map<FightingPet, PetStats> by lazy {
        mapOf(
            // Tier 1
            UniquePet.SCRAP to PetStats(1, 40, 40, 40, 220, 40, 1),
            UniquePet.KNOCKOUT_BOB to PetStats(1, 45, 40, 35, 211, 35, 1),
            UniquePet.LIL_CHICKEN to PetStats(1, 1, 1, 35, 200, 40, 1),
            // Tier 2
            UniquePet.NANA to PetStats(2, 45, 55, 55, 250, 55, 1),
            UniquePet.HEADLESS_BILLY to PetStats(2, 45, 55, 55, 250, 55, 1),
            UniquePet.TWEET to PetStats(2, 50, 50, 50, 240, 50, 1),
            UniquePet.BROKE_BILLY to PetStats(2, 50, 50, 50, 240, 50, 1),
            UniquePet.HOLY_PECKER to PetStats(2, 50, 50, 50, 240, 50, 1),
            UniquePet.SUSHI_CHEF to PetStats(2, 55, 50, 45, 240, 45, 1),
            UniquePet.HOT_WING to PetStats(2, 50, 50, 50, 240, 50, 1),
            UniquePet.YOURE_FIRED to PetStats(2, 1, 1, 45, 230, 50, 1),
            UniquePet.SLIPPERY_STEVE to PetStats(2, 55, 50, 45, 240, 45, 1),
            UniquePet.BANK_ROBBER to PetStats(2, 45, 55, 55, 250, 55, 1),
            UniquePet.HOPELESS_CREATURE to PetStats(2, 50, 50, 50, 230, 50, 1),
            UniquePet.LIL_DICK to PetStats(2, 1, 1, 45, 230, 45, 50),
            UniquePet.COW1337 to PetStats(2, 45, 55, 55, 250, 55, 1),
            // Tier 3
            UniquePet.DURIAL321 to PetStats(3, 65, 60, 55, 270, 55, 1),
            UniquePet.BATTLEMAGE_GUTHIX to PetStats(3, 1, 1, 55, 260, 60, 1, PetArmour.ROBES),
            UniquePet.SMALL_MARK to PetStats(3, 1, 1, 55, 250, 60, 1),
            UniquePet.BATTLEMAGE_ZAMMY to PetStats(3, 1, 1, 55, 260, 60, 1, PetArmour.ROBES),
            UniquePet.I_DSCIM_YOU to PetStats(3, 65, 60, 55, 270, 55, 1),
            UniquePet.BATTLEMAGE_SARA to PetStats(3, 1, 1, 55, 260, 60, 1, PetArmour.ROBES),
            UniquePet.STRANGER to PetStats(3, 65, 60, 55, 270, 55, 1),
            UniquePet.GHOST_QUEEN to PetStats(3, 1, 1, 55, 260, 55, 60),
            UniquePet.FEAR_REAPER to PetStats(3, 60, 60, 60, 270, 60, 1),
            UniquePet.DEADMAN to PetStats(3, 55, 60, 65, 280, 65, 1, PetArmour.PLATE),
            // Tier 4
            UniquePet.ZURIEL to PetStats(4, 1, 1, 65, 290, 70, 1, PetArmour.ROBES),
            UniquePet.TRAHAEARN to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.CADARN to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.MEILYR to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.CRAZY_GNOME to PetStats(4, 65, 75, 75, 310, 75, 1),
            UniquePet.AMLODD to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.CRWYS to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.ANNIHILATION to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.IORWERTH to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.ENRAGED_PERDU to PetStats(4, 65, 75, 75, 310, 75, 1),
            UniquePet.MORRIGAN to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            UniquePet.HOLY_SMOKE to PetStats(4, 75, 70, 65, 300, 65, 1),
            BarrowsPets.Brother.KARIL to PetStats(4, 1, 1, 65, 290, 65, 70, PetArmour.BOW),
            BarrowsPets.Brother.TORAG to PetStats(4, 65, 70, 75, 320, 75, 1, PetArmour.PLATE),
            UniquePet.JACK to PetStats(4, 65, 75, 75, 300, 75, 1, PetArmour.ROBES),
            BarrowsPets.Brother.VERAC to PetStats(4, 70, 70, 70, 300, 70, 1, PetArmour.PLATE),
            BarrowsPets.Brother.GUTHAN to PetStats(4, 70, 70, 70, 290, 70, 1, PetArmour.PLATE),
            BarrowsPets.Brother.AHRIM to PetStats(4, 1, 1, 65, 290, 70, 1, PetArmour.ROBES),
            BarrowsPets.Brother.DHAROK to PetStats(4, 65, 75, 75, 310, 75, 1, PetArmour.PLATE),
            // Tier 5
            UniquePet.SPOOKY_QUEEN to PetStats(5, 1, 1, 75, 330, 80, 1, PetArmour.ROBES),
            UniquePet.COLD_BLOODED to PetStats(5, 1, 1, 75, 320, 75, 80),
            UniquePet.DEATH to PetStats(5, 1, 1, 75, 330, 75, 80, PetArmour.ROBES),
        )
    }

    /** The highest hit of a tier on a monster and on a player; Death has less, he attacks twice as often ([UniquePet.DEATH]). */
    val HITS: Map<Int, Pair<Int, Int>> = mapOf(1 to (3 to 2), 2 to (4 to 3), 3 to (5 to 4), 4 to (6 to 4), 5 to (7 to 5))

    /**
     * Run 1-1-2027 (owner: "battlepets beter maken je hebt toestemming voor alles ook battlepets combat acurraxy"): against the big bosses the formula left
     * a pet 12 to 29 hits in a hundred. On a monster he lands at least this share of his attacks; on a player nothing changes.
     */
    fun leastChance(tier: Int): Double = when (tier) {
        1, 2, 3 -> 0.25
        4 -> 0.30
        5 -> 0.35
        else -> error("Invalid battle pet tier: $tier")
    }

    /** A heavy weapon: a hit that lands does at least 1, so what he loses in accuracy he wins back ("zware wapens rake klap minstens 1"). */
    val HEAVY: Set<FightingPet> by lazy {
        setOf(
            UniquePet.NANA, UniquePet.HEADLESS_BILLY, UniquePet.BANK_ROBBER, UniquePet.COW1337, UniquePet.CRAZY_GNOME, UniquePet.ENRAGED_PERDU, UniquePet.JACK,
            BarrowsPets.Brother.DHAROK,
        )
    }

    /** The three a new player chooses from (owner 2026-12-30), in the order of [gg.rsmod.plugins.content.newplayer.DeathsDelegate]. */
    val STARTERS: List<UniquePet> = listOf(UniquePet.SCRAP, UniquePet.KNOCKOUT_BOB, UniquePet.LIL_CHICKEN)

    fun of(pet: FightingPet): PetStats = STATS.getValue(pet)
}
