package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.dsl.NpcCombatDsl
import gg.rsmod.plugins.content.combat.formula.CombatFormula
import gg.rsmod.plugins.content.combat.formula.MagicCombatFormula
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.formula.RangedCombatFormula
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse

/**
 * PETS-9-2712 (owner 2026-12-27: "precies net als de huidige barrows pets die nu al bestaan"): everything the server knows about a pet that
 * fights. The six Barrows brothers ([BarrowsPets.Brother]) and the twelve unique pets ([UniquePet]) are both this, and every rule of
 * [BarrowsPets], [BarrowsPetTalk], [BarrowsPetMoments] works on it. Two separate lists on purpose: what is true of a brother (78 Legendary
 * gets all six from Perdu) is not true of a unique pet. A pet is always found by its npc id or its row in pets_667.tsv, never by the name of
 * an npc: a breach monster is called Durial321 as well.
 */
interface FightingPet {
    /** The enum constant, for commands and logs. */
    val key: String
    val petName: String

    /** The npc he was made from. */
    val source: Int
    val style: StyleType
    val focus: FamiliarSkillFocus
    val speed: Int
    val combatLevel: Int

    /** His tier and stats ([PetTiers]). */
    val stats: PetStats get() = PetTiers.of(this)
    val tier: Int get() = stats.tier
    val hitpoints: Int get() = stats.hitpoints
    val maxHit: Int
    val maxHitPlayers: Int
    val range: Int
    val attackAnimation: Int

    /** One of these per attack; a pet with two swings has both. */
    val attackAnimations: List<Int> get() = listOf(attackAnimation)
    val blockAnimation: Int
    val deathAnimation: Int get() = BROTHER_DEATH
    val attackSound: Int
    val stepSound: Int
    val voice: Int
    val effect: Effect
    val special: Special
    val drains: Int get() = -1
    val graphic: Int get() = -1
    val graphicHeight: Int get() = 0
    val projectile: Int get() = -1
    val projectileType: ProjectileType? get() = null
    val impactGraphic: Int get() = -1
    val impactHeight: Int get() = IMPACT_HEIGHT
    val impactSound: Int get() = -1

    /** How large the follower npc is drawn, 128 = the npc he was made from: his shots leave that much lower. */
    val scale: Int get() = BarrowsPets.PET_SCALE

    /** Coming out and being put away; -1 = the blue glow alone. */
    val riseAnimation: Int get() = -1
    val fallAnimation: Int get() = -1

    /** A graphic of his own when he comes out and is put away, and what he does after coming out; -1 = none. */
    val outGraphic: Int get() = -1
    val awayGraphic: Int get() = -1
    val afterRise: AncientCurse? get() = null
    val outSound: Int get() = Pets.DROP_SOUND
    val awaySound: Int get() = Pets.PICK_UP_SOUND

    /** Hit and killed, -1 = as the npc he was made from. */
    val defendSound: Int get() = -1
    val deathSound: Int get() = -1

    /** Items that start a conversation when used on him ([PetScript.props]). */
    val props: List<Int>

    /**
     * What happens now and then on a landed hit. WRETCHED_STRENGTH .. DRAIN are the Barrows set effects; ICE an Ice Barrage instead of his
     * weapon; LEECH_PRAYER, LEECH_BLOOD and POISON follow a hit; COWS: a cow always gets his highest hit;
     * HOPELESS: three lives, and he feeds on what his enemy eats; FETCH: her pup brings her owner what she hit; MIASMA: a player attacks half as
     * fast for a moment; BURN: sets his enemy on fire for a moment; DIZZY: his enemy misses more often for a moment.
     */
    enum class Effect { NONE, WRETCHED_STRENGTH, INFESTATION, DEFILER, DRAIN, ICE, LEECH_PRAYER, LEECH_BLOOD, POISON, COWS, HOPELESS, FETCH, MIASMA, BURN, DIZZY }

    /** The little one that walks behind him ([PetCompanions]). */
    val companion: PetCompanions.Kind? get() = null

    /** Every this many cycles one of his attacks that lands is an Ice Blitz ([BarrowsPets.iceSpell]); 0 = never. */
    val iceCycles: Int get() = 0

    /** PKERPETS-2812: by pure chance one of his attacks is one of these ice spells instead ([BarrowsPets.iceChance]); empty = never. */
    val ice: List<CombatSpell> get() = emptyList()

    /** The Scythe of vitur, on his special: a monster of two tiles is hit twice, one of three and more three times, each hit half as high as the one before. */
    val sweeps: Boolean get() = false

    /** GEARPETS-2712: the emote he does now and then when there is nothing to fight ([BarrowsPets.dance]); -1 = none. */
    val dance: Int get() = -1

    /**
     * His special move, ready every three minutes, on his owner's click ([BarrowsPets.useSpecial]) or by itself; NONE = he has none. From EGG_STORM on:
     * PETSPEC-2912 (owner 2026-12-29: "volg je advies voor alles ook de voorstelle", plate PETS-DEEL2-2912/5-SPECIALS).
     */
    enum class Special {
        NONE, RAGE, HEAL, DRAIN, PIERCE, GODSWORD, BERSERK, SEVER, GOD_DRAIN, DOUBLE_STAB, DESPAIR, JUMPSCARE, RAISE, FADE, AIMED_SHOT, DISRUPT, LIGHTNING,
        EGG_STORM, WHIP_LASH, BIG_BOO, BLOOD_BARRAGE, MAD_COW, SNIPE, DOUBLE_SHOT, RAPID_FIRE, BLOOD_ARROW, FIRST_AID, CRYSTAL_SKIN, DARK_BOW,
        MIASMIC_BARRAGE, REAP, GOOD_BOY, ICE_CLEAVE, ALL_YOU_CAN_EAT, FART_CLOUD,

        // GEKKEPETS-2912 (his approved table): two quick swings of the banana, one hard swing of the pan, the granite maul's two blows, Fire Surge, tears first.
        BANANA_SPLIT, PAN_SLAM, WITHDRAWAL, FIRE_SURGE, TEARS,
        ;

        /** More than one shot: the later ones hurt this much less than the first. */
        val shots: List<Int>
            get() =
                when (this) {
                    EGG_STORM, GOOD_BOY -> listOf(3, 3)
                    ALL_YOU_CAN_EAT -> listOf(3)
                    BANANA_SPLIT, WITHDRAWAL -> listOf(2)
                    // The arrows after the first do one.
                    DOUBLE_SHOT, DARK_BOW -> listOf(ONE)
                    RAPID_FIRE -> listOf(ONE, ONE)
                    else -> emptyList()
                }

        /** Cycles between two of its hits. */
        val beat: Int get() = if (this == BANANA_SPLIT || this == WITHDRAWAL) 2 else 1

        /** Cycles before the first one: he cries his heart out first. */
        val lead: Int get() = if (this == TEARS) 4 else 0

        /** In multi-way combat it also hits up to [BarrowsPets.AREA_EXTRA] more monsters around his enemy (REAP: around himself). */
        val area: Boolean get() = this == BLOOD_BARRAGE || this == MIASMIC_BARRAGE || this == REAP

        private companion object {
            /** So much less than the first that it is never more than one. */
            const val ONE = 99
        }
    }

    val combatClass: CombatClass
        get() =
            when (style) {
                StyleType.MAGIC -> CombatClass.MAGIC
                StyleType.RANGED -> CombatClass.RANGED
                else -> CombatClass.MELEE
            }

    val hitType: HitType
        get() =
            when (combatClass) {
                CombatClass.MAGIC -> HitType.MAGIC
                CombatClass.RANGED -> HitType.RANGE
                else -> HitType.MELEE
            }

    val formula: CombatFormula
        get() =
            when (combatClass) {
                CombatClass.MAGIC -> MagicCombatFormula
                CombatClass.RANGED -> RangedCombatFormula
                else -> MeleeCombatFormula
            }

    /** What he attacks with and defends himself with; 1 in the levels he does not use, as the real Barrows brothers. */
    val attack: Int get() = stats.attack
    val strength: Int get() = stats.strength
    val defence: Int get() = stats.defence
    val ranged: Int get() = stats.ranged
    val magic: Int get() = stats.magic

    /** The follower npc; the Upgraded copy (a bound trinket) is another npc id and fights as well. */
    val variant: Pets.Variant? get() = Pets.variants.firstOrNull { it.classic && it.name == petName }

    /** Both the ordinary follower and the follower carrying a bound trinket. */
    fun fighterNpcIds(): List<Int> = variant?.let { listOfNotNull(it.npc, Pets.upgradedNpc(it.npc)) }.orEmpty()

    /** [height] of a full-size creature at his size. */
    fun height(height: Int): Int = height * scale / 128

    companion object {
        const val IMPACT_HEIGHT = 32

        /** The brothers' own death (brothers.plugin.kts). */
        const val BROTHER_DEATH = 7197

        val ALL: List<FightingPet> by lazy { BarrowsPets.Brother.values().toList<FightingPet>() + UniquePet.values() }

        private val BY_NAME by lazy { ALL.associateBy { it.petName } }

        /** By the name of his row in pets_667.tsv ([Pets.Variant.name]), not the name of an npc. */
        fun named(name: String?): FightingPet? = BY_NAME[name]

        fun of(variant: Pets.Variant?): FightingPet? = variant?.takeIf { it.classic }?.let { named(it.name) }

        /** The fighting pet follower npc [npcId] is, his carrying (Upgraded) copy too. */
        fun of(npcId: Int): FightingPet? = of(Pets.variantOfNpc(npcId))

        /** For commands: `durial321`, `lil_dick`, `cow1337` or the whole name. */
        fun find(text: String): FightingPet? {
            fun plain(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
            val wanted = plain(text)
            return ALL.firstOrNull { plain(it.key) == wanted || plain(it.petName) == wanted } ?: ALL.singleOrNull { wanted.length >= 3 && plain(it.petName).contains(wanted) }
        }
    }
}

fun FightingPet.combatDefinition() = NpcCombatDsl.Builder().apply {
    val brother = this@combatDefinition
    val petStats = brother.stats
    configs {
        attackSpeed = brother.speed
        respawnDelay = 0
        attackStyle = brother.style
    }
    stats {
        hitpoints = brother.hitpoints * 10 // the DSL takes real hitpoints x10
        attack = brother.attack
        strength = brother.strength
        defence = brother.defence
        ranged = brother.ranged
        magic = brother.magic
    }
    bonuses {
        val meleeAccuracy = if (brother.combatClass == CombatClass.MELEE) petStats.accuracy else brother.attack
        attackStab = meleeAccuracy
        attackSlash = meleeAccuracy
        attackCrush = meleeAccuracy
        attackMagic = if (brother.combatClass == CombatClass.MAGIC) petStats.accuracy else 1
        attackRanged = if (brother.combatClass == CombatClass.RANGED) petStats.accuracy else brother.ranged
        attackBonus = meleeAccuracy
        strengthBonus = brother.strength
        defenceStab = petStats.defenceStab
        defenceSlash = petStats.defenceSlash
        defenceCrush = petStats.defenceCrush
        defenceMagic = petStats.defenceMagic
        defenceRanged = petStats.defenceRanged
    }
    anims {
        attack = brother.attackAnimation
        block = brother.blockAnimation
        death = brother.deathAnimation
    }
}.build()
