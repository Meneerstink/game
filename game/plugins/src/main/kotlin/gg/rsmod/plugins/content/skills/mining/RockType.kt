package gg.rsmod.plugins.content.skills.mining

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.areas.kourend.KourendItems

/** lowChance / highChance: the "mining chance" chart of each rock on the OSRS Wiki (all compared on 31-12-2026). */
enum class RockType(
    val level: Int,
    val experience: Double,
    val reward: Int,
    val respawnDelay: Int,
    val varrockArmourAffected: Int,
    val lowChance: Int,
    val highChance: Int,
    val objectIds: Array<Int>,
    /**
     * Rocks that yield several sizes (Desert Quarry sandstone / granite): (item, xp, lowChance, highChance), largest first. Each size is
     * rolled in order on a mining roll and the first success is the yield (667 Void donor rocks.tables / ores.tables); empty = [reward].
     */
    val products: List<Product> = emptyList(),
) {
    ESSENCE(
        level = 1,
        experience = 5.0,
        reward = Items.RUNE_ESSENCE,
        respawnDelay = -1,
        varrockArmourAffected = -1,
        lowChance = 255,
        highChance = 392,
        objectIds = arrayOf(Objs.RUNE_ESSENCE_2491),
    ),
    CLAY(
        level = 1,
        experience = 5.0,
        reward = Items.CLAY,
        respawnDelay = 2,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 128,
        highChance = 400,
        objectIds =
            arrayOf(
                Objs.ROCKS_32429, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml clay_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32430, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml clay_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32431, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml clay_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_15504,
                Objs.ROCKS_15503,
                Objs.ROCKS_15505,
                Objs.ROCKS_5766,
                Objs.ROCKS_5767,
                Objs.ROCKS_11190,
                Objs.ROCKS_11189,
                Objs.ROCKS_11191,
                Objs.ROCKS_10577,
                Objs.ROCKS_10578,
                Objs.ROCKS_10579,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_2108,
                Objs.ROCKS_2109,
                Objs.ROCKS_9711,
                Objs.ROCKS_9713,
                Objs.ROCKS_10949,
                Objs.ROCKS_14904,
                Objs.ROCKS_14905,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20449,
                Objs.ORE_VEIN_20450,
            ),
    ),
    COPPER(
        level = 1,
        experience = 17.5,
        reward = Items.COPPER_ORE,
        respawnDelay = 4,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 100,
        highChance = 350,
        objectIds =
            arrayOf(
                Objs.ROCKS_3042, // 667 Void rocks.objs.toml clone of the copper rock (traversal census 2026-09-24)
                Objs.ROCKS_3229,
                Objs.ROCKS_3027,
                Objs.ROCKS_11936,
                Objs.ROCKS_11937,
                Objs.ROCKS_11938,
                Objs.ROCKS_11960,
                Objs.ROCKS_11962,
                Objs.ROCKS_11961,
                Objs.ROCKS_9710,
                Objs.ROCKS_9708,
                Objs.ROCKS_9709,
                Objs.ROCKS_5779,
                Objs.ROCKS_5780,
                Objs.ROCKS_5781,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_2090,
                Objs.ROCKS_2091,
                Objs.ROCKS_14906,
                Objs.ROCKS_14907,
                Objs.ROCKS_18991,
                Objs.ROCKS_18992,
                Objs.ROCKS_18993,
                Objs.ROCKS_21284,
                Objs.ROCKS_21285,
                Objs.ROCKS_21286,
                Objs.ROCKS_29230,
                Objs.ROCKS_29231,
                Objs.ROCKS_37645,
                Objs.ROCKS_37646,
                Objs.ROCKS_37647,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20408,
                Objs.ORE_VEIN_20446,
                Objs.ORE_VEIN_20447,
                Objs.ORE_VEIN_20448,
            ),
    ),
    TIN(
        level = 1,
        experience = 17.5,
        reward = Items.TIN_ORE,
        respawnDelay = 4,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 100,
        highChance = 350,
        objectIds =
            arrayOf(
                Objs.ROCKS_3043, // 667 Void rocks.objs.toml clone of the tin rock (traversal census 2026-09-24)
                Objs.ROCKS_3038,
                Objs.ROCKS_3245,
                Objs.ROCKS_11933,
                Objs.ROCKS_11959,
                Objs.ROCKS_11957,
                Objs.ROCKS_11958,
                Objs.ROCKS_9716,
                Objs.ROCKS_9714,
                Objs.ROCKS_5776,
                Objs.ROCKS_5777,
                Objs.ROCKS_5778,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_2094,
                Objs.ROCKS_2095,
                Objs.ROCKS_11934,
                Objs.ROCKS_11935,
                Objs.ROCKS_14902,
                Objs.ROCKS_14903,
                Objs.ROCKS_18994,
                Objs.ROCKS_18995,
                Objs.ROCKS_18996,
                Objs.ROCKS_19024,
                Objs.ROCKS_19025,
                Objs.ROCKS_19026,
                Objs.ROCKS_21293,
                Objs.ROCKS_21294,
                Objs.ROCKS_21295,
                Objs.ROCKS_29227,
                Objs.ROCKS_29229,
                Objs.ROCKS_37642,
                Objs.ROCKS_37643,
                Objs.ROCKS_37644,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN,
                Objs.ORE_VEIN_20443,
                Objs.ORE_VEIN_20444,
                Objs.ORE_VEIN_20445,
            ),
    ),
    BLURITE(
        level = 10,
        experience = 17.5,
        reward = Items.BLURITE_ORE,
        respawnDelay = 25,
        varrockArmourAffected = Items.VARROCK_ARMOUR_3,
        lowChance = 90,
        highChance = 350,
        objectIds = arrayOf(Objs.ROCKS_2561, Objs.ROCKS_33221),
    ),
    // Silvarea quarry (QUESTS-VOLLEDIG 10, Regicide's quicklime): level and chances of the Void donor (ores.tables.toml), 26.5 XP.
    LIMESTONE(
        level = 10,
        experience = 26.5,
        reward = Items.LIMESTONE,
        respawnDelay = 9,
        varrockArmourAffected = -1,
        lowChance = 95,
        highChance = 350,
        objectIds = arrayOf(Objs.PILE_OF_ROCK, Objs.PILE_OF_ROCK_4028, Objs.PILE_OF_ROCK_4029),
    ),
    IRON(
        level = 15,
        experience = 35.0,
        reward = Items.IRON_ORE,
        respawnDelay = 9,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 96,
        highChance = 350,
        objectIds =
            arrayOf(
                Objs.ROCKS_32441, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml iron_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32442, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml iron_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32443, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml iron_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_37309,
                Objs.ROCKS_37307,
                Objs.ROCKS_37308,
                Objs.ROCKS_11954,
                Objs.ROCKS_11955,
                Objs.ROCKS_11956,
                Objs.ROCKS_9717,
                Objs.ROCKS_9719,
                Objs.ROCKS_9718,
                Objs.ROCKS_5773,
                Objs.ROCKS_5774,
                Objs.ROCKS_5775,
                Objs.ROCKS_2092,
                Objs.ROCKS_2093,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_6943,
                Objs.ROCKS_6944,
                Objs.ROCKS_14856,
                Objs.ROCKS_14857,
                Objs.ROCKS_14858,
                Objs.ROCKS_14913,
                Objs.ROCKS_14914,
                Objs.ROCKS_19000,
                Objs.ROCKS_19001,
                Objs.ROCKS_19002,
                Objs.ROCKS_21281,
                Objs.ROCKS_21282,
                Objs.ROCKS_21283,
                Objs.ROCKS_29221,
                Objs.ROCKS_29222,
                Objs.ROCKS_29223,
                Objs.ROCKS_32451,
                Objs.ROCKS_32452,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20422,
                Objs.ORE_VEIN_20423,
                Objs.ORE_VEIN_20425,
            ),
    ),
    SILVER(
        level = 20,
        experience = 40.0,
        reward = Items.SILVER_ORE,
        respawnDelay = 100,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 25,
        highChance = 200,
        objectIds =
            arrayOf(
                Objs.ROCKS_32444, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml silver_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32445, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml silver_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32446, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml silver_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_37306,
                Objs.ROCKS_37304,
                Objs.ROCKS_37305,
                Objs.ROCKS_2311,
                Objs.ROCKS_37670,
                Objs.ROCKS_11950,
                Objs.ROCKS_11948,
                Objs.ROCKS_11949,
                Objs.ROCKS_15580,
                Objs.ROCKS_15579,
                Objs.ROCKS_15581,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_2100,
                Objs.ROCKS_2101,
                Objs.ROCKS_6945,
                Objs.ROCKS_6946,
                Objs.ROCKS_11186,
                Objs.ROCKS_11187,
                Objs.ROCKS_11188,
                Objs.ROCKS_16998,
                Objs.ROCKS_16999,
                Objs.ROCKS_17000,
                Objs.ROCKS_29224,
                Objs.ROCKS_29225,
                Objs.ROCKS_29226,
            ),
    ),
    /** SPELER-20270102-43: the mine under Meiyerditch (667 Darkan Ore.DAEYALT / RockType.DAEYALT). */
    DAEYALT(
        level = 20,
        experience = 10.0,
        reward = Items.DAEYALT_ORE,
        respawnDelay = 40,
        varrockArmourAffected = -1,
        lowChance = 50,
        highChance = 130,
        objectIds = arrayOf(Objs.DAEYALT_ROCKS),
    ),
    /** SPELER-20270102-43: the mine of Kennith's Concerns (2009scape SkillingResource.RUBIUM: level 46, 17.5 xp, back after 50-100 ticks; ADAPTED chance: coal's). */
    RUBIUM(
        level = 46,
        experience = 17.5,
        reward = Items.RUBIUM,
        respawnDelay = 50,
        varrockArmourAffected = -1,
        lowChance = 16,
        highChance = 100,
        objectIds = arrayOf(Objs.RUBIUM_29746),
    ),
    /** SPELER-20270102-43: (667 Darkan Ore.BANE / RockType.BANE). */
    BANE(
        level = 77,
        experience = 90.0,
        reward = Items.BANE_ORE,
        respawnDelay = 100,
        varrockArmourAffected = -1,
        lowChance = 2,
        highChance = 25,
        objectIds = arrayOf(Objs.BANE_ORE_ROCK, Objs.BANE_ORE_ROCK_61182, Objs.BANE_ORE_ROCK_61183),
    ),
    COAL(
        level = 30,
        experience = 50.0,
        reward = Items.COAL,
        respawnDelay = 50,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 16,
        highChance = 100,
        objectIds =
            arrayOf(
                Objs.ROCKS_32427, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml coal_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32428, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml coal_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32426, // 667 Void rocks.objs.toml clone of the coal rock (traversal census 2026-09-24)
                Objs.ROCKS_11932,
                Objs.ROCKS_11930,
                Objs.ROCKS_11963,
                Objs.ROCKS_11964,
                Objs.ROCKS_11931,
                Objs.ROCKS_2096,
                Objs.ROCKS_2097,
                Objs.ROCKS_14850,
                Objs.ROCKS_14851,
                Objs.ROCKS_14852,
                Objs.ROCKS_3233,
                Objs.ROCKS_3032,
                Objs.ROCKS_5770,
                Objs.ROCKS_5771,
                Objs.ROCKS_5772,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_10948,
                Objs.ROCKS_15246,
                Objs.ROCKS_15247,
                Objs.ROCKS_15248,
                Objs.ROCKS_18997,
                Objs.ROCKS_18998,
                Objs.ROCKS_18999,
                Objs.ROCKS_21287,
                Objs.ROCKS_21288,
                Objs.ROCKS_21289,
                Objs.ROCKS_29215,
                Objs.ROCKS_29216,
                Objs.ROCKS_29217,
                Objs.ROCKS_31167,
                Objs.ROCKS_31168,
                Objs.ROCKS_31169,
                Objs.ROCKS_32449,
                Objs.ROCKS_32450,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20410,
                Objs.ORE_VEIN_20411,
                Objs.ORE_VEIN_20412,
                Objs.ORE_VEIN_20413,
            ),
    ),
    GOLD(
        level = 40,
        experience = 65.0,
        reward = Items.GOLD_ORE,
        respawnDelay = 100,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 7,
        highChance = 75,
        objectIds =
            arrayOf(
                Objs.ROCKS_37310,
                Objs.ROCKS_37312,
                Objs.ROCKS_9720,
                Objs.ROCKS_9722,
                Objs.ROCKS_11951,
                Objs.ROCKS_11952,
                Objs.ROCKS_11953,
                Objs.ROCKS_2098,
                Objs.ROCKS_2099,
                Objs.ROCKS_5768,
                Objs.ROCKS_5769,
                Objs.ROCKS_32433,
                Objs.ROCKS_32432,
                Objs.ROCKS_32434,
                Objs.ROCKS_15576,
                Objs.ROCKS_15577,
                Objs.ROCKS_15578,
                Objs.ROCKS_11183,
                Objs.ROCKS_11185,
                Objs.ROCKS_11184,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_2609,
                Objs.ROCKS_2610,
                Objs.ROCKS_2611,
                Objs.ROCKS_10574,
                Objs.ROCKS_10575,
                Objs.ROCKS_10576,
                Objs.ROCKS_17001,
                Objs.ROCKS_17002,
                Objs.ROCKS_17003,
                Objs.ROCKS_45067,
                Objs.ROCKS_45068,
            ),
    ),
    /**
     * AUDIT 25-12, OSRS Wiki "Gem rocks" (Shilo Village, Lunar Isle mine): 65 xp per gem, 99 ticks. Which gem it is comes from [GEMS];
     * a charged amulet of glory triples the success chance (Mod Ash). [reward] is only what the inventory check looks at.
     */
    GEM(
        level = 40,
        experience = 65.0,
        reward = Items.UNCUT_OPAL,
        respawnDelay = 99,
        varrockArmourAffected = -1,
        lowChance = 28,
        highChance = 70,
        objectIds =
            arrayOf(
                Objs.ROCKS_11179,
                Objs.ROCKS_11180,
                Objs.ROCKS_11181,
                Objs.ROCKS_11194,
                Objs.ROCKS_11195,
                Objs.ROCKS_11364,
                Objs.ROCKS_17004,
                Objs.ROCKS_17005,
                Objs.ROCKS_17006,
            ),
    ),
    MITHRIL(
        level = 55,
        experience = 80.0,
        reward = Items.MITHRIL_ORE,
        respawnDelay = 200,
        varrockArmourAffected = Items.VARROCK_ARMOUR_2,
        lowChance = 4,
        highChance = 50,
        objectIds =
            arrayOf(
                Objs.ROCKS_32438, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml mithril_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32439, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml mithril_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32440, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml mithril_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_11942,
                Objs.ROCKS_11943,
                Objs.ROCKS_11944,
                Objs.ROCKS_11946,
                Objs.ROCKS_11947,
                Objs.ROCKS_2102,
                Objs.ROCKS_2103,
                Objs.ROCKS_14853,
                Objs.ROCKS_14854,
                Objs.ROCKS_14855,
                Objs.ROCKS_3280,
                Objs.ROCKS_3041,
                Objs.ROCKS_5784,
                Objs.ROCKS_5785,
                Objs.ROCKS_5786,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_19012,
                Objs.ROCKS_19013,
                Objs.ROCKS_19014,
                Objs.ROCKS_21278,
                Objs.ROCKS_21279,
                Objs.ROCKS_21280,
                Objs.ROCKS_25368,
                Objs.ROCKS_25369,
                Objs.ROCKS_25370,
                Objs.ROCKS_29236,
                Objs.ROCKS_31170,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20418,
                Objs.ORE_VEIN_20419,
                Objs.ORE_VEIN_20420,
                Objs.ORE_VEIN_20421,
            ),
    ),

    // The sulphur mine of Lovakengj (areas/kourend/sulphur_mine.plugin.kts binds it, a mask is needed): OSRS Wiki "Volcanic sulphur (rock)".
    VOLCANIC_SULPHUR(
        level = 42,
        experience = 35.0,
        reward = gg.rsmod.plugins.content.areas.kourend.KourendItems.VOLCANIC_SULPHUR,
        respawnDelay = 0,
        varrockArmourAffected = -1,
        lowChance = 100,
        highChance = 220,
        objectIds = arrayOf(),
    ),
    // OSRS Wiki "Lovakite rocks" (65, 60 xp, 35 seconds) + OpenRune Mining.kt mining_lovakiterock (chance 2 / 50, 59 ticks). The rocks
    // themselves come from the Kourend map import (areas/kourend/ImportedMapObjects.kt).
    LOVAKITE(
        level = 65,
        experience = 60.0,
        reward = KourendItems.LOVAKITE_ORE,
        respawnDelay = 59,
        varrockArmourAffected = Items.VARROCK_ARMOUR_2,
        lowChance = 2,
        highChance = 50,
        objectIds = arrayOf(),
    ),
    ADAMANTITE(
        level = 70,
        experience = 95.0,
        reward = Items.ADAMANTITE_ORE,
        respawnDelay = 400,
        varrockArmourAffected = Items.VARROCK_ARMOUR_3,
        lowChance = 2,
        highChance = 25,
        objectIds =
            arrayOf(
                Objs.ROCKS_32435, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml adamantite_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32436, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml adamantite_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_32437, // PROJECT48 O16 Grand Tree mine (Void rocks.objs.toml adamantite_rocks_dirt; depleted in objs.yml)
                Objs.ROCKS_11939,
                Objs.ROCKS_11941,
                Objs.ROCKS_2104,
                Objs.ROCKS_2105,
                Objs.ROCKS_14862,
                Objs.ROCKS_14863,
                Objs.ROCKS_14864,
                Objs.ROCKS_3040,
                Objs.ROCKS_3273,
                Objs.ROCKS_5782,
                Objs.ROCKS_5783,
                // AUDIT 25-12: every rock of the map checked against the tiles on the OSRS Wiki (id lists of the Void donor)
                Objs.ROCKS_19018,
                Objs.ROCKS_19019,
                Objs.ROCKS_19020,
                Objs.ROCKS_21275,
                Objs.ROCKS_21276,
                Objs.ROCKS_21277,
                Objs.ROCKS_29233,
                Objs.ROCKS_29235,
                Objs.ROCKS_31173,
                Objs.ROCKS_31174,
                // Abandoned Mine veins (Haunted Mine), ores by the Wiki tiles
                Objs.ORE_VEIN_20414,
                Objs.ORE_VEIN_20415,
                Objs.ORE_VEIN_20416,
                Objs.ORE_VEIN_20417,
            ),
    ),
    CONCENTRATED_COAL(
        level = 77,
        experience = 50.0,
        reward = Items.COAL,
        respawnDelay = 300,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 15,
        highChance = 100,
        objectIds = arrayOf(Objs.MINERAL_DEPOSIT),
    ),
    CONCENTRATED_GOLD(
        level = 80,
        experience = 65.0,
        reward = Items.GOLD_ORE,
        respawnDelay = 300,
        varrockArmourAffected = Items.VARROCK_ARMOUR_1,
        lowChance = 6,
        highChance = 75,
        objectIds = arrayOf(Objs.MINERAL_DEPOSIT_45076),
    ),
    RUNITE(
        level = 85,
        experience = 125.0,
        reward = Items.RUNITE_ORE,
        respawnDelay = 1200,
        varrockArmourAffected = Items.VARROCK_ARMOUR_4,
        lowChance = 1,
        highChance = 18,
        objectIds = arrayOf(Objs.ROCKS_14859, Objs.ROCKS_14860, Objs.ROCKS_33078, Objs.ROCKS_33079, Objs.ROCKS_37208, Objs.ROCKS_45069, Objs.ROCKS_45070),
    ),
    SANDSTONE(
        level = 35,
        experience = 30.0,
        reward = Items.SANDSTONE_1KG,
        respawnDelay = 9, // OSRS Wiki "Sandstone rocks": 5.4 seconds; without a time the emptied rock never came back
        varrockArmourAffected = -1,
        lowChance = 25,
        highChance = 200,
        objectIds = arrayOf(Objs.ROCKS_10946),
        products =
            listOf(
                Product(Items.SANDSTONE_10KG, 60.0, 4, 50),
                Product(Items.SANDSTONE_5KG, 50.0, 8, 75),
                Product(Items.SANDSTONE_2KG, 40.0, 16, 100),
                Product(Items.SANDSTONE_1KG, 30.0, 25, 200),
            ),
    ),
    GRANITE(
        level = 45,
        experience = 50.0,
        reward = Items.GRANITE_500G,
        respawnDelay = 9, // OSRS Wiki "Granite rocks": 5.4 seconds; without a time the emptied rock never came back
        varrockArmourAffected = -1,
        lowChance = 16,
        highChance = 100,
        objectIds = arrayOf(Objs.ROCKS_10947),
        products =
            listOf(
                Product(Items.GRANITE_5KG, 75.0, 6, 64),
                Product(Items.GRANITE_2KG, 60.0, 8, 75),
                Product(Items.GRANITE_500G, 50.0, 16, 100),
            ),
    ),
    ;

    data class Product(val item: Int, val experience: Double, val lowChance: Int, val highChance: Int)

    /** One gem of a gem rock: its weight out of 128 (OSRS Wiki "Gem rocks") and how the chat names it. */
    enum class Gem(val item: Int, val weight: Int, val named: String) {
        OPAL(Items.UNCUT_OPAL, 60, "an Opal"),
        JADE(Items.UNCUT_JADE, 30, "a piece of Jade"),
        RED_TOPAZ(Items.UNCUT_RED_TOPAZ, 15, "a Red Topaz"),
        SAPPHIRE(Items.UNCUT_SAPPHIRE, 9, "a Sapphire"),
        EMERALD(Items.UNCUT_EMERALD, 5, "an Emerald"),
        RUBY(Items.UNCUT_RUBY, 5, "a Ruby"),
        DIAMOND(Items.UNCUT_DIAMOND, 4, "a Diamond"),
        ;

        companion object {
            const val TOTAL = 128

            /** [roll] is 0 until [TOTAL]. */
            fun of(roll: Int): Gem {
                var left = roll
                return values().first { gem -> left < gem.weight || run { left -= gem.weight; false } }
            }
        }
    }

    companion object {
        val values = enumValues<RockType>()
        val objects = RockType.values().flatMap { it.objectIds.toList() }
    }
}
