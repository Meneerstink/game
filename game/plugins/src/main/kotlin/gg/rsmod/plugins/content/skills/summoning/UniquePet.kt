package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special

/**
 * PETS-9-2712 (owner 2026-12-27: "ok helemaal akkoord met de pets"): twelve pets that fight exactly as the Barrows pets do - 300 hitpoints, an
 * attack every 6 ticks, players and monsters - each a little weaker than those. His table: the npc each is made from, the attack animation, the
 * highest hit on a monster and on a player, the effect and the special move (team\dossiers\PETS-9-2712\OPDRACHT.txt).
 *
 * Who may have one is decided per pet in data/cfg/pets/pet_access.tsv ([PetAccess]); all twelve start closed.
 *
 * Sounds: the npc's own where it has them, else its weapon's own attack sound (items.yml attack_audio) or its spell's (SpellSounds).
 * ADAPTED: the combat levels of the pets whose npc has none or one of a boss (Evil Chicken 159, Gnome child 1, Maledictus 397, Magic Mark 467,
 * I DSCIM YOU 307, Perdu none): a pet weaker than the Barrows brothers (98-115) does not show 467.
 */
enum class UniquePet(
    override val petName: String,
    override val source: Int,
    override val style: StyleType,
    override val focus: FamiliarSkillFocus,
    override val combatLevel: Int,
    override val maxHit: Int,
    override val maxHitPlayers: Int,
    override val range: Int,
    override val attackAnimation: Int,
    override val blockAnimation: Int,
    private val death: Int,
    override val attackSound: Int,
    override val stepSound: Int,
    override val voice: Int,
    override val effect: Effect,
    override val special: Special,
    override val scale: Int,
    override val props: List<Int>,
    override val drains: Int = -1,
    override val graphic: Int = -1,
    override val graphicHeight: Int = 0,
    override val projectile: Int = -1,
    override val projectileType: ProjectileType? = null,
    override val impactGraphic: Int = -1,
    override val impactHeight: Int = FightingPet.IMPACT_HEIGHT,
    override val impactSound: Int = -1,
    override val defendSound: Int = BreachMonsters.SFX_HUMAN_HIT,
    override val deathSound: Int = BreachMonsters.SFX_HUMAN_DEATH,
    private val rise: Int? = null,
    /** Movements of his own (pet_stances.tsv): how he comes up out of the ground, how he falls. */
    private val risesAs: String? = null,
    private val fallsAs: String? = null,
    override val companion: PetCompanions.Kind? = null,
    private val arrival: Int? = null,
    override val iceCycles: Int = 0,
) : FightingPet {
    LIL_CHICKEN(
        "Lil' Chicken", 3375, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 78, 4, 3, 1, 2302, 2302, 2301, Sfx.EVIL_CHICKEN_ATTACK,
        Sfx.TBCU_SPIDER, Sfx.RUBBER_CHICKEN_CLUCK, Effect.NONE, Special.NONE, scale = 30, props = listOf(Items.EGG, Items.RAW_CHICKEN),
        defendSound = Sfx.CHICKEN_HIT, deathSound = Sfx.CHICKEN_DEATH,
    ),
    CRAZY_GNOME(
        "Crazy Gnome", 159, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 85, 6, 4, 1, Anims.ATTACK_GODSWORD_SLASH, Anims.BLOCK_GODSWORD, 836, 3846,
        Sfx.FOOT_TRAMP_1, Sfx.GNOME_ATTACK, Effect.NONE, Special.GODSWORD, scale = 65, props = listOf(Items.ARMADYL_GODSWORD, Items.GNOMEBALL),
        defendSound = Sfx.GNOME_HIT, deathSound = Sfx.GNOME_DEATH,
    ),
    DURIAL321(
        "Durial321", 14463, StyleType.SLASH, FamiliarSkillFocus.CONTROLLED, 95, 5, 4, 1, 1658, 424, 836, BreachMonsters.SFX_WHIP,
        Sfx.FOOT_TRAMP_1, Sfx.HUMAN_ROAR, Effect.ICE, Special.NONE, scale = 80, props = listOf(Items.ABYSSAL_WHIP, Items.GREEN_PARTYHAT),
    ),
    LIL_DICK(
        "Lil' Dick", RevenantMaledictus.NPC, StyleType.RANGED, FamiliarSkillFocus.RANGED, 90, 4, 3, 8, RevenantMaledictus.ANIM_STANDARD, -1,
        RevenantMaledictus.ANIM_DEATH, Sfx.BIGGHOST_ATTACK, Sfx.FOOT_TRAMP_1, Sfx.GRIM_GIANT_TAUNT, Effect.LEECH_PRAYER, Special.NONE, scale = 30,
        props = listOf(Items.BONES, Items.DOG_BONE), projectile = RevenantMaledictus.GFX_STANDARD, projectileType = ProjectileType.MAGIC,
        defendSound = Sfx.BIGGHOST_HIT, deathSound = Sfx.BIGGHOST_DEATH, rise = RevenantMaledictus.ANIM_SPAWN,
    ),
    SMALL_MARK(
        "Small Mark", 14464, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 93, 5, 3, 8, 1979, 424, 836, 106,
        Sfx.FOOT_TRAMP_1, Sfx.SUROK_MONKSPELL, Effect.LEECH_BLOOD, Special.NONE, scale = 80, props = listOf(Items.BLOOD_RUNE, Items.ANCIENT_STAFF),
        impactGraphic = 377, impactHeight = 0, impactSound = BreachMonsters.SFX_BLOOD_BARRAGE_IMPACT,
    ),
    I_DSCIM_YOU(
        "I DSCIM YOU", 14469, StyleType.SLASH, FamiliarSkillFocus.ATTACK, 94, 5, 3, 1, 390, 424, 836, 2500,
        Sfx.FOOT_TRAMP_1, Sfx.BRAWLER_CRY, Effect.NONE, Special.SEVER, scale = 80, props = listOf(Items.DRAGON_SCIMITAR, Items.ABYSSAL_WHIP),
    ),
    COW1337(
        "Cow1337", 5210, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 97, 7, 5, 1, 2067, 424, 836, Sfx.DHAROK_ATTACK,
        Sfx.DAGGANOTH_PLATE_BODY, Sfx.MILK_COW, Effect.COWS, Special.NONE, scale = 80, props = listOf(Items.RUNE_HALBERD, Items.BUCKET_OF_MILK),
    ),
    ENRAGED_PERDU(
        "Enraged Perdu", 14394, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 91, 6, 4, 1, OsrsSeq.ELDER_MAUL_ATTACK, OsrsSeq.ELDER_MAUL_DEFEND, 836, 3454,
        Sfx.FOOT_TRAMP_1, Sfx.DWARF_WHISTLE, Effect.NONE, Special.BERSERK, scale = 73, props = listOf(Items.COLOSSAL_BLADE, Items.HAMMER),
        defendSound = Sfx.DWARF_HIT, deathSound = Sfx.DWARF_DEATH,
    ),
    BATTLEMAGE_SARA(
        "Battlemage Sara", 913, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 88, 5, 4, 7, 811, 424, 836, -1,
        Sfx.FOOT_TRAMP_1, Sfx.WOM_BLESS, Effect.NONE, Special.GOD_DRAIN, scale = 80, props = listOf(Items.SARADOMIN_STAFF, Items.ZAMORAK_CAPE),
        drains = Skills.PRAYER, impactGraphic = 3159, impactHeight = 100, impactSound = 1659,
    ),
    BATTLEMAGE_ZAMMY(
        "Battlemage Zammy", 912, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 88, 5, 4, 7, 811, 424, 836, -1,
        Sfx.FOOT_TRAMP_1, Sfx.DEMON_APPROACH, Effect.NONE, Special.GOD_DRAIN, scale = 80, props = listOf(Items.ZAMORAK_STAFF, Items.SARADOMIN_CAPE),
        drains = Skills.MAGIC, impactGraphic = 3161, impactHeight = 0, impactSound = 1655,
    ),
    BATTLEMAGE_GUTHIX(
        "Battlemage Guthix", 914, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 88, 5, 4, 7, 211, 193, 196, -1,
        Sfx.FOOT_TRAMP_1, Sfx.BULLROARER, Effect.NONE, Special.GOD_DRAIN, scale = 100, props = listOf(Items.GUTHIX_STAFF, Items.GUTHIX_CAPE),
        drains = Skills.DEFENCE, impactGraphic = 3160, impactHeight = 100, impactSound = 1653,
        defendSound = Sfx.GNOME_HIT, deathSound = Sfx.GNOME_DEATH,
    ),
    STRANGER(
        "Backstabber", 1919, StyleType.STAB, FamiliarSkillFocus.ATTACK, 95, 5, 3, 1, 377, 424, 836, 2517,
        Sfx.FOOT_TRAMP_1, Sfx.TOL_WOLF_WHISTLE2, Effect.POISON, Special.DOUBLE_STAB, scale = 80, props = listOf(Items.DRAGON_DAGGER, Items.BLOOD_DIAMOND),
    ),

    // QUEENS-2712 (owner 2026-12-27: "pets zo eng mogelijk ze moeten zichzelf verkopen", "jij hebt de leiding voor de 4 pets"): his four choices, the
    // numbers no higher than the twelve above. The two monsters are those of A Soul's Bane, with their own moves.
    HOPELESS_CREATURE(
        "Hopeless creature", 3655, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 86, 5, 3, 1, 3823, 3826, PetShapes.FALLS, Sfx.ZOMBIE_ATTACK,
        -1, Sfx.ZOMBIE_ATMOSPHERIC1, Effect.HOPELESS, Special.DESPAIR, scale = 72, props = listOf(Items.SHARK, Items.KNIFE),
        defendSound = Sfx.ZOMBIE_HIT, deathSound = Sfx.ZOMBIE_DEATH, risesAs = "hopeless_rise", companion = PetCompanions.Kind.PARASITE, arrival = Sfx.SUMMON_ZOMBIE,
    ),
    FEAR_REAPER(
        "Fear reaper", 3649, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 92, 6, 4, 1, 3812, 3811, 3813, Sfx.BANE_REAPER_ATTACK,
        -1, Sfx.HEARTBEAT_BREATHING, Effect.DRAIN, Special.JUMPSCARE, scale = 64, props = listOf(Items.MIRROR_SHIELD, Items.LIT_CANDLE),
        drains = Skills.ATTACK, defendSound = Sfx.BANE_REAPER_HIT, deathSound = Sfx.BANE_REAPER_DEATH, rise = PetShapes.SCARE, arrival = Sfx.SCREAM,
    ),
    SPOOKY_QUEEN(
        "Queen of Bones", 90, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 95, 5, 4, 7, 15769, 424, 836, 122,
        -1, Sfx.BANSHEE_ATTACK, Effect.DRAIN, Special.RAISE, scale = 80, props = listOf(Items.SKULL, Items.UNHOLY_BOOK),
        drains = Skills.DEFENCE, graphic = 3151, graphicHeight = 96, projectile = 3152, projectileType = ProjectileType.MAGIC, impactGraphic = 3153, impactHeight = 96,
        impactSound = 124, risesAs = "spooky_queen_rise", fallsAs = "queen_fall", companion = PetCompanions.Kind.HAND, arrival = Sfx.BIGGHOST_LAUGH,
    ),
    GHOST_QUEEN(
        "Haunted Queen", 90, StyleType.RANGED, FamiliarSkillFocus.RANGED, 94, 5, 4, 8, OsrsSeq.BALLISTA_ATTACK, OsrsSeq.BALLISTA_DEFEND, 836, 2700,
        -1, Sfx.HALLOWEEN_GHOST_ATTACK, Effect.FETCH, Special.FADE, scale = 80, props = listOf(Items.HEAVY_BALLISTA_OR, Items.GHOSTSPEAK_AMULET),
        projectile = OsrsGfx.DRAGON_JAVELIN_TRAVEL, projectileType = ProjectileType.JAVELIN, defendSound = Sfx.HALLOWEEN_GHOST_HIT,
        deathSound = Sfx.HALLOWEEN_GHOST_DEATH, risesAs = "ghost_queen_rise", fallsAs = "queen_fall", companion = PetCompanions.Kind.PUP, arrival = Sfx.BIGGHOST_APPEAR,
        iceCycles = BarrowsPets.ICE_CYCLES,
    ),
    ;

    override val key: String get() = name
    override val speed: Int get() = 6

    /** SPELER-20261227-10: Cow1337 swings his greataxe as Dharok does, down and across. */
    override val attackAnimations: List<Int> get() = if (this == COW1337) listOf(2067, 2066) else listOf(attackAnimation)

    /** He comes out ready to fight and drops where he stands when he is put away, as the brothers rise and fall apart. */
    override val riseAnimation: Int get() = risesAs?.let { PetShapes.motion(it) } ?: rise ?: attackAnimation
    override val deathAnimation: Int get() = fallsAs?.let { PetShapes.motion(it) } ?: death
    override val outSound: Int get() = arrival ?: super.outSound
    override val fallAnimation: Int get() = deathAnimation
}
