package gg.rsmod.plugins.content.skills.herblore.mixing

import gg.rsmod.plugins.api.cfg.Items

enum class PotionData(
    val primary: Int,
    val secondary: Int,
    val product: Int,
    val levelRequirement: Int,
    val experience: Double,
    val secondaryAlt: Int? = null,
) {
    ATTACK_POTION(
        primary = Items.GUAM_POTION_UNF,
        secondary = Items.EYE_OF_NEWT,
        product = Items.ATTACK_POTION_3,
        levelRequirement = 3,
        experience = 25.0,
    ),

    ANTIPOISON(
        primary = Items.MARRENTILL_POTION_UNF,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.ANTIPOISON_3,
        levelRequirement = 5,
        experience = 37.5,
    ),

    STRENGTH_POTION(
        primary = Items.TARROMIN_POTION_UNF,
        secondary = Items.LIMPWURT_ROOT,
        product = Items.STRENGTH_POTION_3,
        levelRequirement = 12,
        experience = 50.0,
    ),

    /** AUDIT-KLEIN-2312, OSRS Wiki "Serum 207": ashes, level 15, 50 xp. */
    SERUM_207(
        primary = Items.TARROMIN_POTION_UNF,
        secondary = Items.ASHES,
        product = Items.SERUM_207_3,
        levelRequirement = 15,
        experience = 50.0,
    ),

    RESTORE_POTION(
        primary = Items.HARRALANDER_POTION_UNF,
        secondary = Items.RED_SPIDERS_EGGS,
        product = Items.RESTORE_POTION_3,
        levelRequirement = 22,
        experience = 62.5,
    ),

    ENERGY_POTION(
        primary = Items.HARRALANDER_POTION_UNF,
        secondary = Items.CHOCOLATE_DUST,
        product = Items.ENERGY_POTION_3,
        levelRequirement = 26,
        experience = 67.5,
    ),

    DEFENCE_POTION(
        primary = Items.RANARR_POTION_UNF,
        secondary = Items.WHITE_BERRIES,
        product = Items.DEFENCE_POTION_3,
        levelRequirement = 30,
        experience = 75.0,
    ),

    AGILITY_POTION(
        primary = Items.TOADFLAX_POTION_UNF,
        secondary = Items.TOADS_LEGS,
        product = Items.AGILITY_POTION_3,
        levelRequirement = 34,
        experience = 80.0,
    ),

    COMBAT_POTION(
        primary = Items.HARRALANDER_POTION_UNF,
        secondary = Items.GOAT_HORN_DUST,
        product = Items.COMBAT_POTION_3,
        levelRequirement = 36,
        experience = 84.0,
    ),

    PRAYER_POTION(
        primary = Items.RANARR_POTION_UNF,
        secondary = Items.SNAPE_GRASS,
        product = Items.PRAYER_POTION_3,
        levelRequirement = 38,
        experience = 87.5,
    ),

    SUMMONING_POTION(
        primary = Items.SPIRIT_WEED_POTION_UNF,
        secondary = Items.COCKATRICE_EGG,
        product = Items.SUMMONING_POTION_3,
        levelRequirement = 40,
        experience = 92.0,
    ),

    CRAFTING_POTION(
        primary = Items.WERGALI_POTION_UNF,
        secondary = Items.FROG_SPAWN,
        product = Items.CRAFTING_POTION_3,
        levelRequirement = 42,
        experience = 95.0,
    ),

    SUPER_ATTACK(
        primary = Items.IRIT_POTION_UNF,
        secondary = Items.EYE_OF_NEWT,
        product = Items.SUPER_ATTACK_3,
        levelRequirement = 45,
        experience = 100.0,
    ),

    SUPER_ANTIPOISON(
        primary = Items.IRIT_POTION_UNF,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.SUPER_ANTIPOISON_3,
        levelRequirement = 48,
        experience = 106.3,
    ),

    FISHING_POTION(
        primary = Items.AVANTOE_POTION_UNF,
        secondary = Items.SNAPE_GRASS,
        product = Items.FISHING_POTION_3,
        levelRequirement = 50,
        experience = 112.5,
    ),

    SUPER_ENERGY(
        primary = Items.AVANTOE_POTION_UNF,
        secondary = Items.MORT_MYRE_FUNGUS,
        product = Items.SUPER_ENERGY_3,
        levelRequirement = 52,
        experience = 117.5,
    ),

    HUNTER_POTION(
        primary = Items.AVANTOE_POTION_UNF,
        secondary = Items.KEBBIT_TEETH_DUST,
        product = Items.HUNTER_POTION_3,
        levelRequirement = 53,
        experience = 120.0,
    ),

    SUPER_STRENGTH(
        primary = Items.KWUARM_POTION_UNF,
        secondary = Items.LIMPWURT_ROOT,
        product = Items.SUPER_STRENGTH_3,
        levelRequirement = 55,
        experience = 125.0,
    ),

    FLETCHING_POTION(
        primary = Items.WERGALI_POTION_UNF,
        secondary = Items.WIMPY_FEATHER,
        product = Items.FLETCHING_POTION_3,
        levelRequirement = 58,
        experience = 132.0,
    ),

    WEAPON_POISON(
        primary = Items.KWUARM_POTION_UNF,
        secondary = Items.DRAGON_SCALE_DUST,
        product = Items.WEAPON_POISON,
        levelRequirement = 60,
        experience = 137.5,
    ),

    SUPER_RESTORE(
        primary = Items.SNAPDRAGON_POTION_UNF,
        secondary = Items.RED_SPIDERS_EGGS,
        product = Items.SUPER_RESTORE_3,
        levelRequirement = 63,
        experience = 142.5,
    ),

    SUPER_DEFENCE(
        primary = Items.CADANTINE_POTION_UNF,
        secondary = Items.WHITE_BERRIES,
        product = Items.SUPER_DEFENCE_3,
        levelRequirement = 66,
        experience = 150.0,
    ),

    ANTIFIRE(
        primary = Items.LANTADYME_POTION_UNF,
        secondary = Items.DRAGON_SCALE_DUST,
        product = Items.ANTIFIRE_3,
        levelRequirement = 69,
        experience = 157.5,
    ),

    RANGING_POTION(
        primary = Items.DWARF_WEED_POTION_UNF,
        secondary = Items.WINE_OF_ZAMORAK,
        product = Items.RANGING_POTION_3,
        levelRequirement = 72,
        experience = 162.5,
    ),

    MAGIC_POTION(
        primary = Items.LANTADYME_POTION_UNF,
        secondary = Items.POTATO_CACTUS,
        product = Items.MAGIC_POTION_3,
        levelRequirement = 76,
        experience = 172.5,
    ),

    ZAMORAK_BREW(
        primary = Items.TORSTOL_POTION_UNF,
        secondary = Items.JANGERBERRIES,
        product = Items.ZAMORAK_BREW_3,
        levelRequirement = 78,
        experience = 175.0,
    ),

    SARADOMIN_BREW(
        primary = Items.TOADFLAX_POTION_UNF,
        secondary = Items.CRUSHED_NEST,
        product = Items.SARADOMIN_BREW_3,
        levelRequirement = 81,
        experience = 180.0,
    ),

    SUPER_ANTIFIRE(
        primary = Items.ANTIFIRE_3,
        secondary = Items.PHOENIX_FEATHER,
        product = Items.SUPER_ANTIFIRE_3,
        levelRequirement = 85,
        experience = 210.0,
    ),

    EXTREME_MAGIC(
        primary = Items.MAGIC_POTION_3,
        secondary = Items.GROUND_MUD_RUNES,
        product = Items.EXTREME_MAGIC_3,
        levelRequirement = 91,
        experience = 250.0,
    ),

    SUPER_PRAYER(
        primary = Items.PRAYER_POTION_3,
        secondary = Items.WYVERN_BONEMEAL,
        product = Items.SUPER_PRAYER_3,
        levelRequirement = 94,
        experience = 270.0,
    ),

    /** Barbarian Mixes  */
    // OSRS-IMPORT potions-stamina (OSRS Wiki "Stamina mix" Recipe): stamina potion(2) + caviar, 86 Herblore, 60 experience.
    // OSRS-IMPORT potions-brews (OSRS Wiki "Ancient mix" Recipe): ancient brew(2) + caviar, 92 Herblore, 63 experience.
    ANCIENT_MIX(
        primary = Items.ANCIENT_BREW_2,
        secondary = Items.CAVIAR,
        product = Items.ANCIENT_MIX_2,
        levelRequirement = 92,
        experience = 63.0,
    ),

    STAMINA_MIX(
        primary = Items.STAMINA_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.STAMINA_MIX_2,
        levelRequirement = 86,
        experience = 60.0,
    ),

    // OSRS-IMPORT potions-antifire (OSRS Wiki mix pages): caviar on the 2-dose potion.
    SUPER_ANTIFIRE_MIX(
        primary = Items.SUPER_ANTIFIRE_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_ANTIFIRE_MIX_2,
        levelRequirement = 98,
        experience = 70.0,
    ),

    EXTENDED_ANTIFIRE_MIX(
        primary = Items.EXTENDED_ANTIFIRE_2,
        secondary = Items.CAVIAR,
        product = Items.EXTENDED_ANTIFIRE_MIX_2,
        levelRequirement = 91,
        experience = 61.0,
    ),

    EXTENDED_SUPER_ANTIFIRE_MIX(
        primary = Items.EXTENDED_SUPER_ANTIFIRE_2,
        secondary = Items.CAVIAR,
        product = Items.EXTENDED_SUPER_ANTIFIRE_MIX_2,
        levelRequirement = 99,
        experience = 78.0,
    ),

    AGILITY_MIX(
        primary = Items.AGILITY_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.AGILITY_MIX_2,
        levelRequirement = 37,
        experience = 27.0,
    ),

    ATTACK_MIX(
        primary = Items.ATTACK_POTION_2,
        secondary = Items.CAVIAR,
        secondaryAlt = Items.ROE,
        product = Items.ATTACK_MIX_2,
        levelRequirement = 4,
        experience = 8.0,
    ),

    ANTIPOISON_MIX(
        primary = Items.ANTIPOISON_2,
        secondary = Items.CAVIAR,
        secondaryAlt = Items.ROE,
        product = Items.ANTIPOISON_MIX_2,
        levelRequirement = 6,
        experience = 12.0,
    ),

    ANTIP_SUPERMIX(
        primary = Items.SUPER_ANTIPOISON_2,
        secondary = Items.CAVIAR,
        product = Items.ANTIP_SUPERMIX_2,
        levelRequirement = 51,
        experience = 35.0,
    ),

    ANTIFIRE_MIX(
        primary = Items.ANTIFIRE_2,
        secondary = Items.CAVIAR,
        product = Items.ANTIFIRE_MIX_2,
        levelRequirement = 75,
        experience = 53.0,
    ),

    COMBAT_MIX(
        primary = Items.COMBAT_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.COMBAT_MIX_2,
        levelRequirement = 40,
        experience = 28.0,
    ),

    DEFENCE_MIX(
        primary = Items.DEFENCE_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.DEFENCE_MIX_2,
        levelRequirement = 33,
        experience = 25.0,
    ),

    ENERGY_MIX(
        primary = Items.ENERGY_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.ENERGY_MIX_2,
        levelRequirement = 29,
        experience = 23.0,
    ),

    FISHING_MIX(
        primary = Items.FISHING_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.FISHING_MIX_2,
        levelRequirement = 53,
        experience = 38.0,
    ),

    HUNTING_MIX(
        primary = Items.HUNTER_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.HUNTING_MIX_2,
        levelRequirement = 58,
        experience = 40.0,
    ),

    MAGIC_ESSENCE_MIX(
        primary = Items.MAGIC_ESSENCE_2,
        secondary = Items.CAVIAR,
        product = Items.MAGIC_ESSENCE_MIX_2,
        levelRequirement = 61,
        experience = 43.0,
    ),

    MAGIC_MIX(
        primary = Items.MAGIC_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.MAGIC_MIX_2,
        levelRequirement = 83,
        experience = 57.0,
    ),

    PRAYER_MIX(
        primary = Items.PRAYER_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.PRAYER_MIX_2,
        levelRequirement = 42,
        experience = 29.0,
    ),

    RANGING_MIX(
        primary = Items.RANGING_POTION_2,
        secondary = Items.CAVIAR,
        product = Items.RANGING_MIX_2,
        levelRequirement = 80,
        experience = 54.0,
    ),

    RELICYMS_MIX(
        primary = Items.RELICYMS_BALM_2,
        secondary = Items.ROE,
        secondaryAlt = Items.CAVIAR,
        product = Items.RELICYMS_MIX_2,
        levelRequirement = 9,
        experience = 14.0,
    ),

    RESTORE_MIX(
        primary = Items.RESTORE_POTION_2,
        secondary = Items.ROE,
        secondaryAlt = Items.CAVIAR,
        product = Items.RESTORE_MIX_2,
        levelRequirement = 24,
        experience = 21.0,
    ),

    STRENGTH_MIX(
        primary = Items.STRENGTH_POTION_2,
        secondary = Items.CAVIAR,
        secondaryAlt = Items.ROE,
        product = Items.STRENGTH_MIX_2,
        levelRequirement = 14,
        experience = 17.0,
    ),

    SUPER_DEFENCE_MIX(
        primary = Items.SUPER_DEFENCE_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_DEFENCE_MIX_2,
        levelRequirement = 71,
        experience = 50.0,
    ),

    SUPER_ENERGY_MIX(
        primary = Items.SUPER_ENERGY_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_ENERGY_MIX_2,
        levelRequirement = 56,
        experience = 39.0,
    ),

    SUPER_RESTORE_MIX_(
        primary = Items.SUPER_RESTORE_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_RESTORE_MIX_2,
        levelRequirement = 67,
        experience = 48.0,
    ),

    SUPER_STRENGTH_MIX(
        primary = Items.SUPER_STRENGTH_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_STRENGTH_MIX_2,
        levelRequirement = 59,
        experience = 42.0,
    ),

    SUPER_ATTACK_MIX_(
        primary = Items.SUPER_ATTACK_2,
        secondary = Items.CAVIAR,
        product = Items.SUPER_ATTACK_MIX_2,
        levelRequirement = 47,
        experience = 33.0,
    ),

    ZAMORAK_MIX(
        primary = Items.ZAMORAK_BREW_2,
        secondary = Items.CAVIAR,
        product = Items.ZAMORAK_MIX_2,
        levelRequirement = 85,
        experience = 58.0,
    ),
    /** Juju Potion */
    JUJU_HUNTING(
        primary = Items.ERZILLE_POTION_UNF,
        secondary = Items.CORRUPT_VINE,
        product = Items.JUJU_HUNTER_POTION_3,
        levelRequirement = 54,
        experience = 123.0,
    ),
    SCENTLESS(
        primary = Items.ARGWAY_POTION_UNF,
        secondary = Items.SHADOW_VINE,
        product = Items.SCENTLESS_POTION_3,
        levelRequirement = 59,
        experience = 135.0,
    ),
    JUJU_FARMING(
        primary = Items.UGUNE_POTION_UNF,
        secondary = Items.MARBLE_VINE,
        product = Items.JUJU_FARMING_POTION_3,
        levelRequirement = 64,
        experience = 146.0,
    ),
    JUJU_COOKING(
        primary = Items.SHENGO_POTION_UNF,
        secondary = Items.PLANT_TEETH,
        product = Items.JUJU_COOKING_POTION_3,
        levelRequirement = 67,
        experience = 152.0,
    ),
    JUJU_FISHING(
        primary = Items.SHENGO_POTION_UNF,
        secondary = Items.AQUATIC_VINE,
        product = Items.JUJU_FISHING_POTION_3,
        levelRequirement = 70,
        experience = 158.0,
    ),
    JUJU_WOODCUTTING(
        primary = Items.SAMADEN_POTION_UNF,
        secondary = Items.OILY_VINE,
        product = Items.JUJU_WOODCUTTING_POTION_3,
        levelRequirement = 71,
        experience = 160.0,
    ),
    JUJU_MINING(
        primary = Items.SAMADEN_POTION_UNF,
        secondary = Items.DRACONIC_VINE,
        product = Items.JUJU_MINING_POTION_3,
        levelRequirement = 74,
        experience = 168.0,
    ),
    SARADOMIN_BLESSING(
        primary = Items.SAMADEN_POTION_UNF,
        secondary = Items.SARADOMIN_VINE,
        product = Items.SARADOMINS_BLESSING_3,
        levelRequirement = 75,
        experience = 179.0,
    ),
    GUTHIX_GIFT(
        primary = Items.SAMADEN_POTION_UNF,
        secondary = Items.GUTHIX_VINE,
        product = Items.GUTHIXS_GIFT_3,
        levelRequirement = 75,
        experience = 179.0,
    ),
    ZAMORAK_FAVOUR(
        primary = Items.SAMADEN_POTION_UNF,
        secondary = Items.ZAMORAK_VINE,
        product = Items.ZAMORAKS_FAVOUR_3,
        levelRequirement = 75,
        experience = 179.0,
    ),
    /** Tier 1 Dung Potions */
    WEAK_MAGIC(
        primary = Items.SAGEWORT_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.WEAK_MAGIC_POTION,
        levelRequirement = 3,
        experience = 23.0,
    ),
    WEAK_REJUVENATION(
        primary = Items.ALOE_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.WEAK_REJUVENATION_POTION,
        levelRequirement = 3,
        experience = 57.0,
    ),
    WEAK_RANGED(
        primary = Items.VALERIAN_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.WEAK_RANGED_POTION,
        levelRequirement = 5,
        experience = 34.0,
    ),
    WEAK_MELEE(
        primary = Items.VALERIAN_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.WEAK_MELEE_POTION,
        levelRequirement = 7,
        experience = 37.5,
    ),
    WEAK_DEFENCE(
        primary = Items.ALOE_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.WEAK_DEFENCE_POTION,
        levelRequirement = 9,
        experience = 41.0,
    ),
    WEAK_STAT_RESTORE(
        primary = Items.ALOE_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.WEAK_STAT_RESTORE_POTION,
        levelRequirement = 12,
        experience = 47.0,
    ),
    WEAK_CURE(
        primary = Items.ALOE_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.WEAK_CURE_POTION,
        levelRequirement = 15,
        experience = 53.5,
    ),
    WEAK_WEAPON_POISON(
        primary = Items.SAGEWORT_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.WEAK_WEAPON_POISON,
        levelRequirement = 21,
        experience = 61.0,
    ),
    WEAK_GATHERER(
        primary = Items.SAGEWORT_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.WEAK_GATHERERS_POTION,
        levelRequirement = 24,
        experience = 65.0,
    ),
    WEAK_ARTISAN(
        primary = Items.VALERIAN_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.WEAK_ARTISANS_POTION,
        levelRequirement = 27,
        experience = 68.5,
    ),
    WEAK_NATURALIST(
        primary = Items.SAGEWORT_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.WEAK_NATURALISTS_POTION,
        levelRequirement = 30,
        experience = 72.0,
    ),
    WEAK_SURVIVALIST(
        primary = Items.VALERIAN_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.WEAK_SURVIVALISTS_POTION,
        levelRequirement = 33,
        experience = 75.0,
    ),
    /** Tier 2 Dung Potions */
    MAGIC(
        primary = Items.WORMWOOD_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.MAGIC_POTION,
        levelRequirement = 36,
        experience = 79.5,
    ),
    RANGED(
        primary = Items.MAGEBANE_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.RANGED_POTION,
        levelRequirement = 38,
        experience = 83.0,
    ),
    MELEE(
        primary = Items.MAGEBANE_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.MELEE_POTION,
        levelRequirement = 40,
        experience = 86.5,
    ),
    DEFENCE(
        primary = Items.FEATHERFOIL_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.DEFENCE_POTION,
        levelRequirement = 42,
        experience = 89.0,
        ),
    STAT_RESTORE(
        primary = Items.FEATHERFOIL_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.STAT_RESTORE_POTION,
        levelRequirement = 45,
        experience = 93.0,
    ),
    CURE(
        primary = Items.FEATHERFOIL_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.CURE_POTION,
        levelRequirement = 48,
        experience = 98.5,
    ),
    REJUVENATION(
        primary = Items.FEATHERFOIL_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.REJUVENATION_POTION,
        levelRequirement = 51,
        experience = 105.5,
    ),
    WEAPON_P(
        primary = Items.WORMWOOD_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.WEAPON_POISON_17596,
        levelRequirement = 54,
        experience = 114.0,
    ),
    GATHERER(
        primary = Items.WORMWOOD_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.GATHERERS_POTION,
        levelRequirement = 57,
        experience = 123.5,
    ),
    ARTISAN(
        primary = Items.MAGEBANE_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.ARTISANS_POTION,
        levelRequirement = 60,
        experience = 131.0,
    ),
    NATURALIST(
        primary = Items.WORMWOOD_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.NATURALISTS_POTION,
        levelRequirement = 63,
        experience = 139.5,
    ),
    SURVIVALIST(
        primary = Items.MAGEBANE_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.SURVIVALISTS_POTION,
        levelRequirement = 66,
        experience = 147.0,
    ),
    /** Tier 3 Dung Potions */
    STRONG_MAGIC(
        primary = Items.WINTERS_GRIP_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.STRONG_MAGIC_POTION,
        levelRequirement = 69,
        experience = 155.5,
    ),
    STRONG_RANGED(
        primary = Items.LYCOPUS_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.STRONG_RANGED_POTION,
        levelRequirement = 71,
        experience = 160.0,
    ),
    STRONG_MELEE(
        primary = Items.LYCOPUS_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.STRONG_MELEE_POTION,
        levelRequirement = 73,
        experience = 164.0,
    ),
    STRONG_DEFENCE(
        primary = Items.BUCKTHORN_POTION_UNF,
        secondary = Items.VOID_DUST,
        product = Items.STRONG_DEFENCE_POTION,
        levelRequirement = 75,
        experience = 170.5,
    ),
    STRONG_STAT_RESTORE(
        primary = Items.BUCKTHORN_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.STRONG_STAT_RESTORE_POTION,
        levelRequirement = 78,
        experience = 173.5,
    ),
    STRONG_CURE(
        primary = Items.BUCKTHORN_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.STRONG_CURE_POTION,
        levelRequirement = 81,
        experience = 178.0,
    ),
    STRONG_REJUVENATION(
        primary = Items.BUCKTHORN_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.STRONG_REJUVENATION_POTION,
        levelRequirement = 84,
        experience = 189.5,
    ),
    STRONG_WEAPON_POISON(
        primary = Items.WINTERS_GRIP_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.STRONG_WEAPON_POISON,
        levelRequirement = 87,
        experience = 205.5,
    ),
    STRONG_GATHERER(
        primary = Items.WINTERS_GRIP_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.STRONG_GATHERERS_POTION,
        levelRequirement = 90,
        experience = 234.0,
    ),
    STRONG_ARTISAN(
        primary = Items.LYCOPUS_POTION_UNF,
        secondary = Items.RED_MOSS,
        product = Items.STRONG_ARTISANS_POTION,
        levelRequirement = 93,
        experience = 253.0,
    ),
    STRONG_NATAURALIST(
        primary = Items.WINTERS_GRIP_POTION_UNF,
        secondary = Items.MISSHAPEN_CLAW,
        product = Items.STRONG_NATURALISTS_POTION,
        levelRequirement = 96,
        experience = 279.0,
    ),
    STRONG_SURVIVALIST(
        primary = Items.LYCOPUS_POTION_UNF,
        secondary = Items.FIREBREATH_WHISKEY,
        product = Items.STRONG_SURVIVALISTS_POTION,
        levelRequirement = 99,
        experience = 315.5,
    ),
    // DONORS-HERCONTROLE-ALLES-1712: OSRS coconut-milk potions + Sanfew serum, overgenomen uit Zenyte (near-reality)
    // skills/herblore/actions/Combine.java:97-149 (level, xp, items); unfinished coconut-milk steps give no xp.
    ANTIDOTE_PLUS_UNF(
        primary = Items.COCONUT_MILK,
        secondary = Items.CLEAN_TOADFLAX,
        product = Items.ANTIPOISON_UNF,
        levelRequirement = 68,
        experience = 0.0,
    ),
    WEAPON_POISON_PLUS_UNF(
        primary = Items.COCONUT_MILK,
        secondary = Items.CACTUS_SPINE,
        product = Items.WEAPON_POISON_UNF,
        levelRequirement = 73,
        experience = 0.0,
    ),
    ANTIDOTE_PLUS_PLUS_UNF(
        primary = Items.COCONUT_MILK,
        secondary = Items.CLEAN_IRIT,
        product = Items.ANTIPOISON_UNF_5951,
        levelRequirement = 79,
        experience = 0.0,
    ),
    WEAPON_POISON_PLUS_PLUS_UNF(
        primary = Items.COCONUT_MILK,
        secondary = Items.CAVE_NIGHTSHADE,
        product = Items.WEAPON_POISON_UNF_5939,
        levelRequirement = 82,
        experience = 0.0,
    ),
    ANTIDOTE_PLUS(
        primary = Items.ANTIPOISON_UNF,
        secondary = Items.YEW_ROOTS,
        product = Items.ANTIPOISON_3_5945,
        levelRequirement = 68,
        experience = 155.0,
    ),
    WEAPON_POISON_PLUS(
        primary = Items.WEAPON_POISON_UNF,
        secondary = Items.RED_SPIDERS_EGGS,
        product = Items.WEAPON_POISON_5937,
        levelRequirement = 73,
        experience = 165.0,
    ),
    ANTIDOTE_PLUS_PLUS(
        primary = Items.ANTIPOISON_UNF_5951,
        secondary = Items.MAGIC_ROOTS,
        product = Items.ANTIPOISON_3_5954,
        levelRequirement = 79,
        experience = 177.5,
    ),
    WEAPON_POISON_PLUS_PLUS(
        primary = Items.WEAPON_POISON_UNF_5939,
        secondary = Items.POISON_IVY_BERRIES,
        product = Items.WEAPON_POISON_5940,
        levelRequirement = 82,
        experience = 190.0,
    ),
    SANFEW_MIXTURE_STEP_1_1(
        primary = Items.SUPER_RESTORE_1,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.MIXTURE__STEP_1_1,
        levelRequirement = 65,
        experience = 31.5,
    ),
    SANFEW_MIXTURE_STEP_2_1(
        primary = Items.MIXTURE__STEP_1_1,
        secondary = Items.CLEAN_SNAKE_WEED,
        product = Items.MIXTURE__STEP_2_1,
        levelRequirement = 65,
        experience = 36.0,
    ),
    SANFEW_SERUM_1(
        primary = Items.MIXTURE__STEP_2_1,
        secondary = Items.NAIL_BEAST_NAILS,
        product = Items.SANFEW_SERUM_1,
        levelRequirement = 65,
        experience = 96.0,
    ),
    SANFEW_MIXTURE_STEP_1_2(
        primary = Items.SUPER_RESTORE_2,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.MIXTURE__STEP_1_2,
        levelRequirement = 65,
        experience = 42.0,
    ),
    SANFEW_MIXTURE_STEP_2_2(
        primary = Items.MIXTURE__STEP_1_2,
        secondary = Items.CLEAN_SNAKE_WEED,
        product = Items.MIXTURE__STEP_2_2,
        levelRequirement = 65,
        experience = 48.0,
    ),
    SANFEW_SERUM_2(
        primary = Items.MIXTURE__STEP_2_2,
        secondary = Items.NAIL_BEAST_NAILS,
        product = Items.SANFEW_SERUM_2,
        levelRequirement = 65,
        experience = 128.0,
    ),
    SANFEW_MIXTURE_STEP_1_3(
        primary = Items.SUPER_RESTORE_3,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.MIXTURE__STEP_1_3,
        levelRequirement = 65,
        experience = 52.5,
    ),
    SANFEW_MIXTURE_STEP_2_3(
        primary = Items.MIXTURE__STEP_1_3,
        secondary = Items.CLEAN_SNAKE_WEED,
        product = Items.MIXTURE__STEP_2_3,
        levelRequirement = 65,
        experience = 60.0,
    ),
    SANFEW_SERUM_3(
        primary = Items.MIXTURE__STEP_2_3,
        secondary = Items.NAIL_BEAST_NAILS,
        product = Items.SANFEW_SERUM_3,
        levelRequirement = 65,
        experience = 160.0,
    ),
    SANFEW_MIXTURE_STEP_1_4(
        primary = Items.SUPER_RESTORE_4,
        secondary = Items.UNICORN_HORN_DUST,
        product = Items.MIXTURE__STEP_1_4,
        levelRequirement = 65,
        experience = 63.0,
    ),
    SANFEW_MIXTURE_STEP_2_4(
        primary = Items.MIXTURE__STEP_1_4,
        secondary = Items.CLEAN_SNAKE_WEED,
        product = Items.MIXTURE__STEP_2_4,
        levelRequirement = 65,
        experience = 72.0,
    ),
    SANFEW_SERUM_4(
        primary = Items.MIXTURE__STEP_2_4,
        secondary = Items.NAIL_BEAST_NAILS,
        product = Items.SANFEW_SERUM_4,
        levelRequirement = 65,
        experience = 192.0,
    ),
    ;

    companion object {
        val definitions = values().associateBy { it.product }
    }
}
