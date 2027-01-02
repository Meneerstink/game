package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.ProjectileType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantMaledictus
import gg.rsmod.plugins.content.combat.strategy.magic.CombatSpell
import gg.rsmod.plugins.content.items.osrs.FunnyGear
import gg.rsmod.plugins.content.items.osrs.OsrsGfx
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.OsrsSeq
import gg.rsmod.plugins.content.mechanics.deadman.items.ArchiveWeapons
import gg.rsmod.plugins.content.mechanics.pvp.breach.BreachMonsters
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurse
import gg.rsmod.plugins.content.mechanics.weapons.HandCannon
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Effect
import gg.rsmod.plugins.content.skills.summoning.FightingPet.Special

/** GEARPETS-2712: what the pets with a Bow of Faerdhinen (c) have in common; its arrow has the colour of the clan ([CrystalColours.Clan]). */
private const val CRYSTAL_BOW_SOUND = Sfx.CRYSTAL_BOW2
private const val HUMAN = 90

/** OSRS 14092 / 14095 (the magic made sword, out of its sheath and back) and 13811 (the teleport of the Cow boss), OsrsFxImportTool `pets-tier2-fx`. */
private const val KATANA_OUT = 18575
private const val KATANA_AWAY = 18576
private const val COW_TELEPORT = 18577
private const val COW_TELEPORT_SOUND = 11305

/**
 * PETS-9-2712 (owner 2026-12-27: "ok helemaal akkoord met de pets"): twelve pets that fight exactly as the Barrows pets do - an
 * attack every 6 ticks, players and monsters. How strong each is since 2026-12-30: [PetTiers]. His table: the npc each is made from, the attack animation, the
 * highest hit on a monster and on a player, the effect and the special move (team\dossiers\PETS-9-2712\OPDRACHT.txt).
 *
 * Who may have one is decided per pet in data/cfg/pets/pet_access.tsv ([PetAccess]); all twelve start closed.
 *
 * Sounds: the npc's own where it has them, else its weapon's own attack sound (items.yml attack_audio) or its spell's (SpellSounds).
 * PETMELD-2812 (owner 2026-12-28): the combat levels are what the player reads, no strength - each its own, below the Steel titan (230) and the
 * Barrows pets that hit harder; and "alle magier en ranged pets 1 tile trager dan 1 speler": a pet that shoots or casts reaches one tile less far
 * than a player with that weapon (Bow of Faerdhinen and spells 10, heavy ballista 9, hand cannon 7; Maledictus himself 10).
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
    private val swing: Int,
    private val block: Int,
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
    override val defendSound: Int = Sfx.HUMAN_HIT,
    override val deathSound: Int = Sfx.HUMAN_DEATH,
    private val rise: Int? = null,
    /** Movements of his own (pet_stances.tsv): how he comes up out of the ground, how he falls. */
    private val risesAs: String? = null,
    private val fallsAs: String? = null,
    /** PETHD-2912: how he bites, is hurt, falls and leaps with his feet above the ground: `<name>_bite`, `_hurt`, `_fall`, `_leap` of the same table. */
    private val movesAs: String? = null,
    override val companion: PetCompanions.Kind? = null,
    private val arrival: Int? = null,
    override val iceCycles: Int = 0,
    override val dance: Int = -1,
    override val ice: List<CombatSpell> = emptyList(),
    override val sweeps: Boolean = false,
    /** Put away he does this instead of falling down, with [awayGraphic]; coming out he shows [outGraphic]. */
    private val leaves: Int? = null,
    override val outGraphic: Int = -1,
    override val awayGraphic: Int = -1,
    override val afterRise: AncientCurse? = null,
) : FightingPet {
    LIL_CHICKEN(
        "Lil' Chicken", 3375, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 84, 3, 2, 5, 2302, 2302, 2301, Sfx.EVIL_CHICKEN_ATTACK,
        Sfx.TBCU_SPIDER, Sfx.RUBBER_CHICKEN_CLUCK, Effect.NONE, Special.EGG_STORM, scale = 30, props = listOf(Items.EGG, Items.RAW_CHICKEN),
        defendSound = Sfx.CHICKEN_HIT, deathSound = Sfx.CHICKEN_DEATH,
    ),
    CRAZY_GNOME(
        "Crazy Gnome", 159, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 140, 6, 4, 1, Anims.ATTACK_GODSWORD_SLASH, Anims.BLOCK_GODSWORD, 836, 3846,
        Sfx.FOOT_TRAMP_1, Sfx.GNOME_ATTACK, Effect.NONE, Special.GODSWORD, scale = 65, props = listOf(Items.ARMADYL_GODSWORD, Items.GNOMEBALL),
        defendSound = Sfx.GNOME_HIT, deathSound = Sfx.GNOME_DEATH,
    ),
    DURIAL321(
        "Durial321", 14463, StyleType.SLASH, FamiliarSkillFocus.CONTROLLED, 115, 5, 4, 1, 1658, 424, 836, BreachMonsters.SFX_WHIP,
        Sfx.FOOT_TRAMP_1, Sfx.HUMAN_ROAR, Effect.ICE, Special.WHIP_LASH, scale = 80, props = listOf(Items.ABYSSAL_WHIP, Items.GREEN_PARTYHAT),
    ),
    LIL_DICK(
        "Lil' Dick", RevenantMaledictus.NPC, StyleType.RANGED, FamiliarSkillFocus.RANGED, 104, 4, 3, 7, RevenantMaledictus.ANIM_STANDARD, -1,
        RevenantMaledictus.ANIM_DEATH, Sfx.BIGGHOST_ATTACK, Sfx.FOOT_TRAMP_1, Sfx.GRIM_GIANT_TAUNT, Effect.LEECH_PRAYER, Special.BIG_BOO, scale = 30,
        props = listOf(Items.BONES, Items.DOG_BONE), projectile = RevenantMaledictus.GFX_STANDARD, projectileType = ProjectileType.MAGIC,
        defendSound = Sfx.BIGGHOST_HIT, deathSound = Sfx.BIGGHOST_DEATH, rise = RevenantMaledictus.ANIM_SPAWN, leaves = RevenantMaledictus.ANIM_DEATH,
    ),
    SMALL_MARK(
        "Small Mark", 14464, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 122, 5, 4, 9, 1979, 424, 836, 106,
        Sfx.FOOT_TRAMP_1, Sfx.SUROK_MONKSPELL, Effect.LEECH_BLOOD, Special.BLOOD_BARRAGE, scale = 80, props = listOf(Items.BLOOD_RUNE, Items.ANCIENT_STAFF),
        impactGraphic = 377, impactHeight = 0, impactSound = BreachMonsters.SFX_BLOOD_BARRAGE_IMPACT,
    ),
    I_DSCIM_YOU(
        "I DSCIM YOU", 14469, StyleType.SLASH, FamiliarSkillFocus.ATTACK, 124, 5, 4, 1, 390, 424, 836, 2500,
        Sfx.FOOT_TRAMP_1, Sfx.BRAWLER_CRY, Effect.NONE, Special.SEVER, scale = 80, props = listOf(Items.DRAGON_SCIMITAR, Items.ABYSSAL_WHIP),
    ),
    COW1337(
        "Cow1337", 5210, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 106, 4, 3, 1, 2067, 424, 836, Sfx.DHAROK_ATTACK,
        Sfx.DAGGANOTH_PLATE_BODY, Sfx.MILK_COW, Effect.COWS, Special.MAD_COW, scale = 80, props = listOf(Items.DHAROKS_GREATAXE, Items.BUCKET_OF_MILK),
        rise = COW_TELEPORT, outGraphic = PetArrows.COW, arrival = COW_TELEPORT_SOUND,
    ),
    ENRAGED_PERDU(
        "Enraged Perdu", 14394, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 146, 6, 4, 1, OsrsSeq.ELDER_MAUL_ATTACK, OsrsSeq.ELDER_MAUL_DEFEND, 836, 3454,
        Sfx.FOOT_TRAMP_1, Sfx.DWARF_WHISTLE, Effect.NONE, Special.BERSERK, scale = 73, props = listOf(Items.COLOSSAL_BLADE, Items.HAMMER),
        defendSound = Sfx.DWARF_HIT, deathSound = Sfx.DWARF_DEATH,
    ),
    BATTLEMAGE_SARA(
        "Battlemage Sara", 913, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 125, 5, 4, 9, 811, 424, 836, -1,
        Sfx.FOOT_TRAMP_1, Sfx.WOM_BLESS, Effect.NONE, Special.GOD_DRAIN, scale = 80, props = listOf(Items.SARADOMIN_STAFF, Items.ZAMORAK_CAPE),
        drains = Skills.PRAYER, impactGraphic = 3159, impactHeight = 100, impactSound = 1659,
    ),
    BATTLEMAGE_ZAMMY(
        "Battlemage Zammy", 912, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 123, 5, 4, 9, 811, 424, 836, -1,
        Sfx.FOOT_TRAMP_1, Sfx.DEMON_APPROACH, Effect.NONE, Special.GOD_DRAIN, scale = 80, props = listOf(Items.ZAMORAK_STAFF, Items.SARADOMIN_CAPE),
        drains = Skills.MAGIC, impactGraphic = 3161, impactHeight = 0, impactSound = 1655,
    ),
    BATTLEMAGE_GUTHIX(
        "Battlemage Guthix", 914, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 121, 5, 4, 9, 211, 193, 196, -1,
        Sfx.FOOT_TRAMP_1, Sfx.BULLROARER, Effect.NONE, Special.GOD_DRAIN, scale = 100, props = listOf(Items.GUTHIX_STAFF, Items.GUTHIX_CAPE),
        drains = Skills.DEFENCE, impactGraphic = 3160, impactHeight = 100, impactSound = 1653,
        defendSound = Sfx.GNOME_HIT, deathSound = Sfx.GNOME_DEATH,
    ),
    STRANGER(
        "Backstabber", 1919, StyleType.STAB, FamiliarSkillFocus.ATTACK, 127, 5, 4, 1, 377, 424, 836, 2517,
        Sfx.FOOT_TRAMP_1, Sfx.TOL_WOLF_WHISTLE2, Effect.POISON, Special.DOUBLE_STAB, scale = 80, props = listOf(Items.DRAGON_DAGGER, Items.BLOOD_DIAMOND),
    ),

    // QUEENS-2712 (owner 2026-12-27: "pets zo eng mogelijk ze moeten zichzelf verkopen", "jij hebt de leiding voor de 4 pets"): his four choices, the
    // numbers no higher than the twelve above. The two monsters are those of A Soul's Bane, with their own moves.
    HOPELESS_CREATURE(
        "Hopeless creature", 3655, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 102, 4, 3, 1, 3823, 3826, PetShapes.FALLS, Sfx.ZOMBIE_ATTACK,
        -1, Sfx.ZOMBIE_ATMOSPHERIC1, Effect.HOPELESS, Special.DESPAIR, scale = 72, props = listOf(Items.SHARK, Items.KNIFE),
        defendSound = Sfx.ZOMBIE_HIT, deathSound = Sfx.ZOMBIE_DEATH, risesAs = "hopeless_rise", companion = PetCompanions.Kind.PARASITE, arrival = Sfx.SUMMON_ZOMBIE,
    ),
    FEAR_REAPER(
        "Fear reaper", 3649, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 129, 5, 4, 1, 3812, 3811, 3813, Sfx.BANE_REAPER_ATTACK,
        -1, Sfx.HEARTBEAT_BREATHING, Effect.DRAIN, Special.JUMPSCARE, scale = 64, props = listOf(Items.MIRROR_SHIELD, Items.LIT_CANDLE),
        drains = Skills.ATTACK, defendSound = Sfx.BANE_REAPER_HIT, deathSound = Sfx.BANE_REAPER_DEATH, rise = PetShapes.SCARE, arrival = Sfx.SCREAM,
    ),
    SPOOKY_QUEEN(
        "Witch", 90, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 170, 7, 5, 9, 15769, 424, 836, 122,
        -1, Sfx.BANSHEE_ATTACK, Effect.NONE, Special.RAISE, scale = 80, props = listOf(Items.SKULL, Items.UNHOLY_BOOK),
        graphic = 3151, graphicHeight = 96, projectile = 3152, projectileType = ProjectileType.MAGIC, impactGraphic = 3153, impactHeight = 96,
        impactSound = 124, risesAs = "spooky_queen_rise", fallsAs = "queen_fall", companion = PetCompanions.Kind.HAND, arrival = Sfx.BIGGHOST_LAUGH,
    ),
    GHOST_QUEEN(
        "Haunted Queen", 90, StyleType.RANGED, FamiliarSkillFocus.RANGED, 128, 5, 4, 8, OsrsSeq.BALLISTA_ATTACK, OsrsSeq.BALLISTA_DEFEND, 836, 2700,
        -1, Sfx.HALLOWEEN_GHOST_ATTACK, Effect.FETCH, Special.FADE, scale = 80, props = listOf(Items.HEAVY_BALLISTA_OR, Items.GHOSTSPEAK_AMULET),
        projectile = OsrsGfx.DRAGON_JAVELIN_TRAVEL, projectileType = ProjectileType.JAVELIN, defendSound = Sfx.HALLOWEEN_GHOST_HIT,
        deathSound = Sfx.HALLOWEEN_GHOST_DEATH, risesAs = "ghost_queen_rise", fallsAs = "queen_fall", companion = PetCompanions.Kind.PUP, arrival = Sfx.BIGGHOST_APPEAR,
        iceCycles = BarrowsPets.ICE_CYCLES,
    ),

    // GEARPETS-2712 (owner 2026-12-27): ten dressed in gear, their looks his approved plate, the numbers his answers: 5 on a monster and 4 on a
    // player, Morrigan and Deadman 6 and 4; an effect only where the gear has one (the Amulet of blood fury, Miasmic Barrage), a special only
    // where the weapon has one (Hand cannon, Voidwaker); the four funny ones dance now and then.
    AMLODD(
        "Amlodd", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 141, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.BARBASSAULT_HORN, Effect.NONE, Special.SNIPE, scale = 80, props = listOf(Items.CRYSTAL_OF_AMLODD, Items.BLUE_PARTYHAT),
        graphic = PetArrows.AMLODD, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_AMLODD_TRAVEL, projectileType = ProjectileType.ARROW,
    ),
    CADARN(
        "Cadarn", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 138, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.BARBARIAN_GRUNT_ATTACK, Effect.NONE, Special.DOUBLE_SHOT, scale = 80, props = listOf(Items.SHEARS, Items.PINK_DYE),
        graphic = PetArrows.CADARN, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_CADARN_TRAVEL, projectileType = ProjectileType.ARROW, dance = 2414,
    ),
    CRWYS(
        "Crwys", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 142, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.GRIM_GIANT_ROAR, Effect.NONE, Special.RAPID_FIRE, scale = 80, props = listOf(Items.BANANA, Items.BLUE_DYE),
        graphic = PetArrows.CRWYS, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_CRWYS_TRAVEL, projectileType = ProjectileType.ARROW, dance = 4280,
    ),
    IORWERTH(
        "Iorwerth", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 144, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.TOL_WHISTLE_RUNESCAPE, Effect.NONE, Special.BLOOD_ARROW, scale = 80, props = listOf(Items.HAND_MIRROR, Items.BONES),
        graphic = PetArrows.IORWERTH, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_IORWERTH_TRAVEL, projectileType = ProjectileType.ARROW, dance = 2106,
    ),
    MEILYR(
        "Meilyr", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 139, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.MOURNING_SNEEZE, Effect.NONE, Special.FIRST_AID, scale = 80, props = listOf(Items.BUCKET_OF_WATER, Items.DIRTY_LAUNDRY),
        graphic = PetArrows.PLAIN, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_ARROW_TRAVEL, projectileType = ProjectileType.ARROW,
    ),
    TRAHAEARN(
        "Trahaearn", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 137, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.HOWL1, Effect.NONE, Special.CRYSTAL_SKIN, scale = 80, props = listOf(Items.BEER, Items.LYRE),
        graphic = PetArrows.TRAHAEARN, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_TRAHAEARN_TRAVEL, projectileType = ProjectileType.ARROW, dance = 3543,
    ),
    ANNIHILATION(
        "Annihilation", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 143, 6, 4, 9, Anims.ATTACK_BOW, Anims.BLOCK_UNARMED, 836, CRYSTAL_BOW_SOUND,
        Sfx.FOOT_TRAMP_1, Sfx.DEMON_ATTACK, Effect.NONE, Special.DARK_BOW, scale = 80, props = listOf(Items.BLACK_CANDLE, Items.BALL_OF_WOOL),
        graphic = PetArrows.PLAIN, graphicHeight = 96, projectile = OsrsGfx.FAERDHINEN_ARROW_TRAVEL, projectileType = ProjectileType.ARROW,
    ),
    MORRIGAN(
        "Loose Cannon", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 150, 6, 4, 6, HandCannon.FIRE_ANIMATION, Anims.BLOCK_UNARMED, 836, -1,
        Sfx.FOOT_TRAMP_1, Sfx.TOB_BLOAT_SHOUT, Effect.NONE, Special.AIMED_SHOT, scale = 80, props = listOf(Items.HAND_CANNON, Items.GUNPOWDER),
        graphic = HandCannon.FIRE_GRAPHIC, projectile = HandCannon.SHOT_GRAPHIC, projectileType = ProjectileType.HAND_CANNON,
    ),
    ZURIEL(
        "Slow Death", HUMAN, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 136, 6, 4, 9, 10518, Anims.BLOCK_SHIELD, 836, 5371,
        Sfx.FOOT_TRAMP_1, Sfx.SHADE_SIGH, Effect.MIASMA, Special.MIASMIC_BARRAGE, scale = 80, props = listOf(Items.ZURIELS_STAFF, Items.CUP_OF_TEA),
        // Miasmic Barrage (CombatSpell.MIASMIC_BARRAGE, SpellSounds); it has nothing that flies.
        graphic = 1853, impactGraphic = 1854, impactHeight = 0, impactSound = 5369,
    ),
    DEADMAN(
        "Deadman", HUMAN, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 130, 5, 4, 1, 390, Anims.BLOCK_SHIELD, 836, 2500,
        Sfx.DAGGANOTH_PLATE_BODY, Sfx.WATCHTOWER_SHAMAN_CRY, Effect.LEECH_BLOOD, Special.DISRUPT, scale = 80, props = listOf(Items.VOIDWAKER, Items.COINS_995),
    ),

    // PKERPETS-2812 (owner 2026-12-28: "angstaanjagende combatpets echte pkers"), three with his weapons. Cold Blooded: "mag ice barrage doen ... de
    // zelfde effecten van de combat pet die we al hebben die met de skeletten" (the Witch); Holy Smoke burns, casts Ice Blitz and calls the
    // lightning of his own sword; Jack hits large monsters up to three times and heals himself now and then.
    COLD_BLOODED(
        "Cold Blooded", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 172, 7, 5, 7, 2075, 424, 836, 2695,
        Sfx.FOOT_TRAMP_1, Sfx.SKELETON_RESURRECT, Effect.NONE, Special.RAISE, scale = 80, props = listOf(Items.KARILS_CROSSBOW, Items.ICE_COOLER),
        projectile = 27, projectileType = ProjectileType.BOLT, companion = PetCompanions.Kind.HAND, ice = listOf(CombatSpell.ICE_BARRAGE),
        afterRise = AncientCurse.BERSERKER,
    ),
    HOLY_SMOKE(
        "Holy Smoke", HUMAN, StyleType.SLASH, FamiliarSkillFocus.ATTACK, 156, 6, 4, 1, OsrsSeq.DH_SWORD_UPDATE_SLASH, OsrsSeq.DH_SWORD_UPDATE_DEFEND, 836, 3846,
        Sfx.FOOT_TRAMP_1, Sfx.GHOUL_ATTACK, Effect.BURN, Special.LIGHTNING, scale = 80, props = listOf(Items.SARADOMIN_SWORD, Items.TINDERBOX_590),
    ),
    JACK(
        "Jack the Rusher", HUMAN, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 160, 6, 4, 1, OsrsMeleeWeapons.SCYTHE_OF_VITUR_ATTACK, OsrsSeq.HUMAN_BANNER_BLOCK, 836,
        Sfx.SCYTHE_SLASH, Sfx.FOOT_TRAMP_1, Sfx.HUMAN_LAUGH_1, Effect.LEECH_BLOOD, Special.REAP, scale = 80, props = listOf(Items.SCYTHE, Items.PUMPKIN),
        arrival = Sfx.GRIM_REAPER_APPEAR, sweeps = true,
    ),

    // PETSPEC-2912 (owner 2026-12-29: "zullen we ook een gratis starter pet maken", "volg je advies voor alles ook de voorstelle"): the 667 Bulldog, free from
    // Death's Delegate and Perdu, the weakest of all; his passive is [BarrowsPets.refuseToDie] (2026-12-30, the bite that held a player is gone). His skeleton (1491) is the Guard dog's, so are his bites, his fall and his sounds.
    SCRAP(
        "Scrap", 6968, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 81, 3, 2, 1, 6559, 6557, 6558, Sfx.DOG_ATTACK,
        Sfx.FOOT_TRAMP_1, Sfx.PET_DOG_BARK, Effect.NONE, Special.GOOD_BOY, scale = 234, props = listOf(Items.BONES, Items.COOKED_MEAT),
        rise = 6562, defendSound = Sfx.DOG_HIT, deathSound = Sfx.DOG_DEATH, movesAs = "scrap",
    ),

    // DUOPETS-2912 (owner 2026-12-29): "net als de scrap pet wordt dit ook een gratis pet bij t begin players krijgen dus 2 keuzes", "ornate katana style op
    // Lunge", his "Even sterk als Scrap", "Wasabi" and "All You Can Eat" (three cuts, as Scrap's three bites). Closed until he says so.
    SUSHI_CHEF(
        "Sushi Chef", HUMAN, StyleType.STAB, FamiliarSkillFocus.CONTROLLED, 93, 4, 3, 1, Anims.ATTACK_LUNGE, Anims.BLOCK_GODSWORD, 836, Sfx.STABSWORD_STAB,
        Sfx.FOOT_TRAMP_1, Sfx.SLICE_WATERMELON, Effect.BURN, Special.ALL_YOU_CAN_EAT, scale = 80, props = listOf(Items.RAW_TUNA, Items.KNIFE),
        rise = KATANA_OUT, leaves = KATANA_AWAY,
    ),

    // The OSRS clown outfit (his screenshot 171145) with yellow Boxing gloves, "Scheetwolk". Owner 2026-12-30: the second of the three starters, his effect
    // Dizzy, and "knock out bob krijgt sap warrior animatie bij spawn en despawn": only the look, nothing is sapped.
    KNOCKOUT_BOB(
        "Knockout Bob", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.STRENGTH, 86, 3, 2, 1, Anims.HUMANOID_3678, Anims.BLOCK_BOXING_GLOVES, 836, Sfx.BOXING_GLOVE,
        Sfx.FOOT_TRAMP_1, Sfx.SWAMP_FART_2, Effect.DIZZY, Special.FART_CLOUD, scale = 80, props = listOf(Items.CHILLI_CON_CARNE, Items.PIE_DISH), movesAs = "boxing",
        rise = AncientCurse.SAP_WARRIOR.castAnimation, leaves = AncientCurse.SAP_WARRIOR.castAnimation, outGraphic = PetArrows.SAP_WARRIOR, awayGraphic = PetArrows.SAP_WARRIOR,
    ),

    // SPELER-20261228-23 (owner 2026-12-28): the three birds of the gods, on the skeleton of the 667 magpie: up with both claws (8020, its
    // Thieving Fingers), a start with the wings when hit (8311), over on his back (8012). 8310 and 8312 are how a chick stands and walks: he stood still in a fight
    // and never fell (PETS-AFVINKEN-3112). Their specials are their god's own: Healing Blade of the Saradomin godsword, Ice Cleave of the Zamorak godsword, Claws of Guthix.
    HOLY_PECKER(
        "Holy Pecker", 6951, StyleType.STAB, FamiliarSkillFocus.DEFENCE, 92, 4, 3, 1, 8020, 8311, 8012, Sfx.BIRD_ATTACK,
        Sfx.FOOT_TRAMP_1, Sfx.PARROT1, Effect.NONE, Special.HEAL, scale = 128, props = listOf(Items.SARADOMIN_GODSWORD, Items.BIRDS_NEST),
        rise = 8009, leaves = 8311, defendSound = Sfx.BIRD_HIT, deathSound = Sfx.BIRD_DEATH,
    ),
    HOT_WING(
        "Hot Wing", 6954, StyleType.SLASH, FamiliarSkillFocus.STRENGTH, 94, 4, 3, 1, 8020, 8311, 8012, Sfx.BIRD_ATTACK,
        Sfx.FOOT_TRAMP_1, Sfx.TERRORBIRD_APPEAR, Effect.NONE, Special.ICE_CLEAVE, scale = 128, props = listOf(Items.ZAMORAK_GODSWORD, Items.BIRDS_NEST),
        rise = 8009, leaves = 8311, defendSound = Sfx.BIRD_HIT, deathSound = Sfx.BIRD_DEATH,
    ),
    TWEET(
        "Tweet of Guthix", 6957, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 90, 4, 3, 1, 8020, 8311, 8012, Sfx.BIRD_ATTACK,
        Sfx.FOOT_TRAMP_1, Sfx.PARROT2, Effect.NONE, Special.GOD_DRAIN, scale = 128, props = listOf(Items.GUTHIX_STAFF, Items.BIRDS_NEST),
        rise = 8009, leaves = 8311, defendSound = Sfx.BIRD_HIT, deathSound = Sfx.BIRD_DEATH, drains = Skills.DEFENCE,
    ),

    // GEKKEPETS-2912 (owner 2026-12-29, his approved plate ONTWERP-ronde-2 and table): six funny ones, "iets zwakker dan de rest", 4 on a monster and 3 on a
    // player; only movements, lights and sounds that exist. How each comes and goes is his plate TIER2-ANIMATIES (2026-12-30, "akkoord").
    SLIPPERY_STEVE(
        "Slippery Steve", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.STRENGTH, 96, 4, 3, 1, FunnyGear.seq(6278), FunnyGear.seq(6279), 836, Sfx.MONKEY_ATTACK,
        Sfx.FOOT_TRAMP_1, Sfx.MONKEYCALLS, Effect.NONE, Special.BANANA_SPLIT, scale = 80, props = listOf(Items.BANANA, Items.MONKEY_NUTS),
        rise = 2109, leaves = 4029,
    ),
    NANA(
        "Drive-By Nana", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.STRENGTH, 88, 4, 3, 1, 1464, -1, 836, Sfx.CLANG1,
        -1, Sfx.HUMAN_LAUGH_2, Effect.NONE, Special.PAN_SLAM, scale = 80, props = listOf(Items.FRYING_PAN, Items.CHOCOLATE_CAKE),
        defendSound = Sfx.FEMALE_HIT, deathSound = Sfx.FEMALE_DEATH, movesAs = "nana", rise = 1465, leaves = 1464,
    ),
    BANK_ROBBER(
        "Bank Robber", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.ATTACK, 98, 4, 3, 1, 1665, 424, 836, Sfx.BLACKJACK_CRUSH,
        Sfx.FOOT_TRAMP_1, Sfx.BANK_BELL, Effect.NONE, Special.WITHDRAWAL, scale = 80, props = listOf(Items.LOCKPICK, Items.COINS_995),
        rise = 803, leaves = 804, outGraphic = PetArrows.SMOKE, awayGraphic = PetArrows.SMOKE,
    ),

    // The penguin of the Iceberg jumps (5669); between two Fire Surges he throws Fire Blast.
    YOURE_FIRED(
        "You're Fired", 7585, StyleType.MAGIC, FamiliarSkillFocus.MAGIC, 95, 4, 3, 7, 5669, 5670, 5672, 155,
        -1, Sfx.PENG_PENGUINCALL_1, Effect.NONE, Special.FIRE_SURGE, scale = 80, props = listOf(Items.NEWSPAPER, Items.RAW_HERRING),
        graphic = 3113, graphicHeight = 96, projectile = 3114, projectileType = ProjectileType.MAGIC, impactGraphic = 3115, impactSound = 156,
        defendSound = Sfx.PENGUIN_HIT, deathSound = Sfx.PENGUIN_DEATH, rise = 5694, leaves = 5695,
    ),
    BROKE_BILLY(
        "Broke Billy", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.DEFENCE, 91, 4, 3, 1, 422, 424, 836, Sfx.WOOD_SWORD_CRUSH,
        Sfx.FOOT_TRAMP_1, Sfx.COINS_JINGLE_1, Effect.NONE, Special.TEARS, scale = 80, props = listOf(Items.BOWL, Items.COINS_995),
        rise = 3640, leaves = 2340,
    ),
    HEADLESS_BILLY(
        "Headless Billy", HUMAN, StyleType.CRUSH, FamiliarSkillFocus.CONTROLLED, 89, 4, 3, 1, 422, 424, 836, Sfx.GORILLA_BIGPUNCH,
        Sfx.FOOT_TRAMP_1, Sfx.HUMAN_CRY_1, Effect.NONE, Special.TEARS, scale = 80, props = listOf(Items.SKULL, Items.THREAD),
        rise = 4275, leaves = 2105,
    ),

    // His own (PET7-zijn-foto), as quick as her crossbows on a monster. Owner 2026-12-29: "Death even sterk maken als de sterkste battlepets die we hebben
    // hij moet op 3 ticks blijven attacken": every 3 cycles, on a player too. Owner 2026-12-30: 4 on a monster and 3 on a player, "Iets sterker" than the two
    // others of tier 5. The Witch's skeletons, Ice Barrage and Ice Blitz; she comes out with a shot and then prays Berserker (only the look).
    DEATH(
        "Death", HUMAN, StyleType.RANGED, FamiliarSkillFocus.RANGED, 178, 4, 3, 6, 17899, 424, 836, 11093,
        // SPELER-20270102-39 (owner: "death combat pet maakt irritant geluid bij spawn"): her voice was a tolling bell (AMBIENT_BELL_1).
        Sfx.FOOT_TRAMP_1, Sfx.GRIM_REAPER_APPEAR, Effect.NONE, Special.RAISE, scale = 80, props = listOf(Items.INFINITY_HAT, Items.CROSSBOW),
        projectile = 3518, projectileType = ProjectileType.BOLT, defendSound = Sfx.FEMALE_HIT1, deathSound = Sfx.FEMALE_DEATH,
        ice = listOf(CombatSpell.ICE_BARRAGE, CombatSpell.ICE_BLITZ), afterRise = AncientCurse.BERSERKER,
    ),
    ;

    override val key: String get() = name
    override val speed: Int get() = if (this == DEATH) ArchiveWeapons.baseSpeed(pvp = false) else 6

    /** SPELER-20261227-10: Cow1337 swings his greataxe as Dharok does, down and across. */
    override val attackAnimations: List<Int>
        get() =
            when (this) {
                COW1337 -> listOf(2067, 2066)
                // Left and right, as the crossbows are shot (ArchiveWeapons.nextAnimation).
                DEATH -> listOf(17899, 17901)
                else -> listOf(attackAnimation)
            }

    /** He comes out ready to fight and drops where he stands when he is put away, as the brothers rise and fall apart. */
    override val riseAnimation: Int get() = risesAs?.let { PetShapes.motion(it) } ?: own("leap") ?: rise ?: attackAnimation
    override val deathAnimation: Int get() = fallsAs?.let { PetShapes.motion(it) } ?: own("fall") ?: death
    override val attackAnimation: Int get() = own("bite") ?: swing
    override val blockAnimation: Int get() = own("hurt") ?: block

    private fun own(move: String): Int? = movesAs?.let { PetShapes.motion("${it}_$move") }
    override val outSound: Int get() = arrival ?: super.outSound

    /** Drive-By Nana's 1464 stops at its end in her own copy, as when she attacks ([movesAs]); the cache's one lasts 400 seconds. */
    override val fallAnimation: Int get() = if (leaves == swing) attackAnimation else leaves ?: deathAnimation
}
