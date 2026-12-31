package gg.rsmod.plugins.content.skills.thieving.pickpocketing

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.interpolate
import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.DropTableType

enum class PickpocketTarget(
    val objectIds: List<Int>,
    val level: Int,
    private val minChance: Int,
    private val maxChance: Int,
    val xp: Double,
    val drops: DropTableBuilder.() -> Unit,
    val damage: IntRange,
    val stunnedTicks: Int,
    val onCaught: List<String> = listOf("What do you think you're doing?"),
) {
    ManWoman(
        objectIds =
            listOf(
                Npcs.MAN,
                Npcs.MAN_2,
                Npcs.MAN_3,
                Npcs.WOMAN_BRUNETTE_LONGSKIRT_4,
                Npcs.WOMAN_BRUNETTE_PONYTAIL_5,
                Npcs.WOMAN_WOMAN_BLOND_PONYTAIL_6,
                Npcs.MAN_16,
                Npcs.MAN_24,
                Npcs.WOMAN_25,
                Npcs.MAN_170,
                // RuneScape Wiki "Drunken man": "he is no different than a normal man".
                Npcs.DRUNKEN_MAN,
                Npcs.MAN_3223,
                Npcs.MAN_3225,
                Npcs.WOMAN_BLOND_LONGSKIRT_3226,
                Npcs.MAN_3915,
                Npcs.MAN_5923,
                Npcs.WOMAN_BLOND_5924,
                Npcs.MAN_LATEST_7873,
                Npcs.MAN_LATEST_7874,
                Npcs.MAN_LATEST_7875,
                Npcs.MAN_LATEST_7876,
                Npcs.MAN_LATEST_7877,
                Npcs.MAN_LATEST_7878,
                Npcs.MAN_LATEST_7879,
                Npcs.WOMAN_LATEST_PANTS_7880,
                Npcs.WOMAN_LATEST_LONGSKIRT_7881,
                Npcs.WOMAN_LATEST_SHORTSKIRT_7882,
                Npcs.WOMAN_LATEST_PANTS_7883,
                Npcs.WOMAN_LATEST_LONGSKIRT_7884,
                Npcs.MAN_7909,
                Npcs.MAN_7910,
                Npcs.MAN_12345,
                Npcs.MAN_12346,
                Npcs.MAN_12347,
                Npcs.HENGEL,
                Npcs.ANJA,
                Npcs.CUFFS,
                Npcs.NARF,
                Npcs.JEFF,
                Npcs.RUSTY,
            ),
        level = 1,
        minChance = 180,
        maxChance = 240,
        xp = 8.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 3)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    Farmer(
        objectIds = listOf(Npcs.FARMER, Npcs.FARMER_1757, Npcs.FARMER_1758, Npcs.FARMER_1760),
        level = 10,
        minChance = 150,
        maxChance = 240,
        xp = 14.5,
        drops =
            DropTableFactory.build {
                main {
                    total(128)
                    obj(Items.COINS_995, quantity = 9, slots = 123)
                    obj(Items.POTATO_SEED, slots = 5)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    FemaleHamMember(
        objectIds = listOf(Npcs.HAM_MEMBER_1715),
        level = 15,
        minChance = 135,
        maxChance = 240,
        xp = 18.5,
        drops =
            DropTableFactory.build {
                main {
                    total(1100)
                    obj(Items.BRONZE_ARROW, quantityRange = 1..13, slots = 33)
                    obj(Items.BRONZE_HATCHET, slots = 33)
                    obj(Items.BRONZE_DAGGER, slots = 33)
                    obj(Items.BRONZE_PICKAXE, slots = 33)
                    obj(Items.IRON_HATCHET, slots = 33)
                    obj(Items.IRON_DAGGER, slots = 33)
                    obj(Items.IRON_PICKAXE, slots = 33)
                    obj(Items.LEATHER_BODY, slots = 33)
                    obj(Items.STEEL_ARROW, quantityRange = 1..13, slots = 22)
                    obj(Items.STEEL_HATCHET, slots = 22)
                    obj(Items.STEEL_DAGGER, slots = 22)
                    obj(Items.STEEL_PICKAXE, slots = 22)
                    obj(Items.HAM_BOOTS, slots = 11)
                    obj(Items.HAM_CLOAK, slots = 11)
                    obj(Items.HAM_GLOVES, slots = 11)
                    obj(Items.HAM_HOOD, slots = 11)
                    obj(Items.HAM_LOGO, slots = 11)
                    obj(Items.HAM_ROBE, slots = 11)
                    obj(Items.HAM_SHIRT, slots = 11)
                    obj(Items.COINS_995, quantityRange = 1..21, slots = 165)
                    obj(Items.BUTTONS, slots = 44)
                    obj(Items.DAMAGED_ARMOUR, slots = 44)
                    obj(Items.RUSTY_SWORD, slots = 44)
                    obj(Items.FEATHER, quantityRange = 1..7, slots = 33)
                    obj(Items.LOGS, slots = 33)
                    obj(Items.THREAD, quantityRange = 1..10, slots = 33)
                    obj(Items.COWHIDE, slots = 33)
                    obj(Items.KNIFE, slots = 22)
                    obj(Items.NEEDLE, slots = 22)
                    obj(Items.RAW_ANCHOVIES, slots = 22)
                    obj(Items.RAW_CHICKEN, slots = 22)
                    obj(Items.TINDERBOX_590, slots = 22)
                    obj(Items.UNCUT_OPAL, slots = 22)
                    obj(Items.CLUE_SCROLL_EASY, slots = 22)
                    obj(Items.COAL, slots = 22)
                    obj(Items.IRON_ORE, slots = 22)
                    obj(Items.UNCUT_JADE, slots = 22)
                    obj(Items.GRIMY_GUAM, slots = 12)
                    obj(Items.GRIMY_MARRENTILL, slots = 6)
                    obj(Items.GRIMY_TARROMIN, slots = 4)
                }
            },
        damage = 1..3,
        stunnedTicks = 7,
        onCaught =
            listOf(
                "Stop! {name} is a thief!",
                "Keep thine hands to thineself {name}.",
                "What do you think you're doing!",
                "We deal harshly with thieves around here!",
            ),
    ),
    MaleHamMember(
        objectIds = listOf(Npcs.HAM_MEMBER),
        level = 20,
        minChance = 117,
        maxChance = 240,
        xp = 22.5,
        drops =
            DropTableFactory.build {
                main {
                    total(1100)
                    obj(Items.BRONZE_ARROW, quantityRange = 1..13, slots = 33)
                    obj(Items.BRONZE_HATCHET, slots = 33)
                    obj(Items.BRONZE_DAGGER, slots = 33)
                    obj(Items.BRONZE_PICKAXE, slots = 33)
                    obj(Items.IRON_HATCHET, slots = 33)
                    obj(Items.IRON_DAGGER, slots = 33)
                    obj(Items.IRON_PICKAXE, slots = 33)
                    obj(Items.LEATHER_BODY, slots = 33)
                    obj(Items.STEEL_ARROW, quantityRange = 1..13, slots = 22)
                    obj(Items.STEEL_HATCHET, slots = 22)
                    obj(Items.STEEL_DAGGER, slots = 22)
                    obj(Items.STEEL_PICKAXE, slots = 22)
                    obj(Items.HAM_BOOTS, slots = 11)
                    obj(Items.HAM_CLOAK, slots = 11)
                    obj(Items.HAM_GLOVES, slots = 11)
                    obj(Items.HAM_HOOD, slots = 11)
                    obj(Items.HAM_LOGO, slots = 11)
                    obj(Items.HAM_ROBE, slots = 11)
                    obj(Items.HAM_SHIRT, slots = 11)
                    obj(Items.COINS_995, quantityRange = 1..21, slots = 165)
                    obj(Items.BUTTONS, slots = 44)
                    obj(Items.DAMAGED_ARMOUR, slots = 44)
                    obj(Items.RUSTY_SWORD, slots = 44)
                    obj(Items.FEATHER, quantityRange = 1..7, slots = 33)
                    obj(Items.LOGS, slots = 33)
                    obj(Items.THREAD, quantityRange = 1..10, slots = 33)
                    obj(Items.COWHIDE, slots = 33)
                    obj(Items.KNIFE, slots = 22)
                    obj(Items.NEEDLE, slots = 22)
                    obj(Items.RAW_ANCHOVIES, slots = 22)
                    obj(Items.RAW_CHICKEN, slots = 22)
                    obj(Items.TINDERBOX_590, slots = 22)
                    obj(Items.UNCUT_OPAL, slots = 22)
                    obj(Items.CLUE_SCROLL_EASY, slots = 22)
                    obj(Items.COAL, slots = 22)
                    obj(Items.IRON_ORE, slots = 22)
                    obj(Items.UNCUT_JADE, slots = 22)
                    obj(Items.GRIMY_GUAM, slots = 12)
                    obj(Items.GRIMY_MARRENTILL, slots = 6)
                    obj(Items.GRIMY_TARROMIN, slots = 4)
                }
            },
        damage = 1..3,
        stunnedTicks = 7,
        onCaught =
            listOf(
                "Stop! {name} is a thief!",
                "Keep thine hands to thineself {name}.",
                "What do you think you're doing!",
                "We deal harshly with thieves around here!",
            ),
    ),
    Warrior(
        objectIds = listOf(Npcs.WARRIOR_WOMAN, Npcs.ALKHARID_WARRIOR),
        level = 25,
        minChance = 100,
        maxChance = 240,
        xp = 26.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 18)
                }
            },
        damage = 2..2,
        stunnedTicks = 8,
    ),
    Rogue(
        objectIds = listOf(Npcs.ROGUE),
        level = 32,
        minChance = 75,
        maxChance = 240,
        xp = 36.5,
        drops = DropTableFactory.build {
            main {
                total(144)
                obj(Items.COINS_995, 25..40, slots = 123)
                obj(Items.AIR_RUNE, quantity = 8, slots = 9)
                obj(Items.JUG_OF_WINE, slots = 6)
                obj(Items.LOCKPICK, slots = 5)
                obj(Items.IRON_DAGGER_P, slots = 1)
            }
        },
        damage = 2..2, // OSRS Wiki Pickpocketing: Rogue stun damage 2
        stunnedTicks = 8,
    ), // N522 report section 5; 667 id187 keeps the OSRS table; lvl135 has no Pickpocket option. Existing engine controls modifiers/pet.
    CaveGoblin(
        objectIds =
            listOf(Npcs.CAVE_GOBLIN_5752, Npcs.CAVE_GOBLIN_5753, Npcs.CAVE_GOBLIN_5761) +
                (Npcs.CAVE_GOBLIN_5755..Npcs.CAVE_GOBLIN_5759) +
                (Npcs.CAVE_GOBLIN_5764..Npcs.CAVE_GOBLIN_5768),
        level = 36,
        minChance = 72,
        maxChance = 240,
        xp = 40.0,
        drops =
            DropTableFactory.build {
                main {
                    total(20)
                    obj(Items.COINS_995, quantityRange = 10..50, slots = 7)
                    obj(Items.BAT_SHISH, slots = 1)
                    obj(Items.COATED_FROGS_LEGS, slots = 1)
                    obj(Items.FINGERS, slots = 1)
                    obj(Items.FROGBURGER, slots = 1)
                    obj(Items.FROGSPAWN_GUMBO, slots = 1)
                    obj(Items.GREEN_GLOOP_SOUP, slots = 1)
                    obj(Items.BULLSEYE_LANTERN, slots = 1)
                    obj(Items.CAVE_GOBLIN_WIRE, slots = 1)
                    obj(Items.OIL_LANTERN, slots = 1)
                    obj(Items.SWAMP_TAR, slots = 1)
                    obj(Items.TINDERBOX_590, slots = 1)
                    obj(Items.UNLIT_TORCH, slots = 1)
                    obj(Items.IRON_ORE, quantityRange = 1..4, slots = 1)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    MasterFarmer(
        objectIds = listOf(Npcs.MASTER_FARMER, Npcs.MASTER_FARMER_2235, Npcs.MARTIN_THE_MASTER_GARDENER),
        level = 38,
        minChance = 90,
        maxChance = 240,
        xp = 43.0,
        drops =
            DropTableFactory.build {
                main {
                    // OSRS Wiki "Master Farmer" (31-12), one slot = 1/100,000; the seeds this cache does not have (snape grass, potato cactus, seaweed spore) are left out.
                    total(99776)
                    obj(Items.POTATO_SEED, quantityRange = 1..4, slots = 17699)
                    obj(Items.ONION_SEED, quantityRange = 1..3, slots = 13280)
                    obj(Items.CABBAGE_SEED, quantityRange = 1..3, slots = 6944)
                    obj(Items.TOMATO_SEED, quantityRange = 1..2, slots = 6369)
                    obj(Items.SWEETCORN_SEED, quantityRange = 1..2, slots = 2212)
                    obj(Items.STRAWBERRY_SEED, slots = 1106)
                    obj(Items.WATERMELON_SEED, slots = 529)
                    obj(Items.BARLEY_SEED, quantityRange = 1..12, slots = 5556)
                    obj(Items.HAMMERSTONE_SEED, quantityRange = 1..9, slots = 5556)
                    obj(Items.ASGARNIAN_SEED, quantityRange = 1..6, slots = 4184)
                    obj(Items.JUTE_SEED, quantityRange = 1..9, slots = 4149)
                    obj(Items.YANILLIAN_SEED, quantityRange = 1..6, slots = 2770)
                    obj(Items.KRANDORIAN_SEED, quantityRange = 1..6, slots = 1385)
                    obj(Items.WILDBLOOD_SEED, quantityRange = 1..3, slots = 704)
                    obj(Items.MARIGOLD_SEED, slots = 4587)
                    obj(Items.NASTURTIUM_SEED, slots = 3040)
                    obj(Items.ROSEMARY_SEED, slots = 1965)
                    obj(Items.WOAD_SEED, slots = 1451)
                    obj(Items.LIMPWURT_SEED, slots = 1159)
                    obj(Items.REDBERRY_SEED, slots = 3876)
                    obj(Items.CADAVABERRY_SEED, slots = 2717)
                    obj(Items.DWELLBERRY_SEED, slots = 1942)
                    obj(Items.JANGERBERRY_SEED, slots = 775)
                    obj(Items.WHITEBERRY_SEED, slots = 282)
                    obj(Items.POISON_IVY_SEED, slots = 107)
                    obj(Items.GUAM_SEED, slots = 1714)
                    obj(Items.MARRENTILL_SEED, slots = 1046)
                    obj(Items.TARROMIN_SEED, slots = 714)
                    obj(Items.HARRALANDER_SEED, slots = 485)
                    obj(Items.RANARR_SEED, slots = 372)
                    obj(Items.TOADFLAX_SEED, slots = 226)
                    obj(Items.IRIT_SEED, slots = 154)
                    obj(Items.AVANTOE_SEED, slots = 106)
                    obj(Items.KWUARM_SEED, slots = 72)
                    obj(Items.SNAPDRAGON_SEED, slots = 54)
                    obj(Items.CADANTINE_SEED, slots = 34)
                    obj(Items.LANTADYME_SEED, slots = 24)
                    obj(Items.DWARF_WEED_SEED, slots = 14)
                    obj(Items.TORSTOL_SEED, slots = 11)
                    obj(Items.BITTERCAP_MUSHROOM_SPORE, slots = 203)
                    obj(Items.BELLADONNA_SEED, slots = 122)
                    obj(Items.CACTUS_SEED, slots = 81)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
        onCaught = listOf("Cor blimey, mate! What are ye doing in me pockets?"),
    ),
    Guard(
        objectIds =
            listOf(
                Npcs.GUARD,
                Npcs.GUARD_32,
                Npcs.GUARD_296,
                Npcs.GUARD_297,
                Npcs.GUARD_298,
                Npcs.GUARD_299,
                Npcs.GUARD_2699,
                Npcs.GUARD_2700,
                Npcs.GUARD_2701,
                Npcs.GUARD_2702,
                Npcs.GUARD_2703,
                Npcs.GUARD_3228,
                Npcs.GUARD_3229,
                Npcs.GUARD_3230,
                Npcs.GUARD_3231,
                Npcs.GUARD_3232,
                Npcs.GUARD_3233,
                Npcs.GUARD_3241,
                Npcs.GUARD_3407,
                Npcs.GUARD_3408,
                Npcs.GUARD_5919,
                Npcs.GUARD_5920,
                Npcs.GUARD_8173,
            ),
        level = 40,
        minChance = 50,
        maxChance = 240,
        xp = 46.8,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 30)
                }
            },
        damage = 2..2,
        stunnedTicks = 8,
    ),
    FremennikCitizen(
        objectIds =
            listOf(
                Npcs.AGNAR,
                Npcs.BORROKAR,
                Npcs.FREIDIR,
                Npcs.FREYGERD, // 1310: Void 667 pickpocket table "freygerd_rellekka" type fremmennik
                Npcs.INGA,
                Npcs.JENNELLA,
                Npcs.LANZIG,
                Npcs.LENSA,
                Npcs.PONTAK,
                Npcs.SASSILIK,
            ),
        level = 45,
        minChance = 65,
        maxChance = 240,
        xp = 65.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 40)
                }
            },
        damage = 2..2,
        stunnedTicks = 8,
    ),
    DesertBandit(
        objectIds = listOf(Npcs.BANDIT_1926, Npcs.BANDIT_1931),
        level = 53,
        minChance = 50,
        maxChance = 240,
        xp = 79.4,
        drops =
            DropTableFactory.build {
                main {
                    total(7)
                    obj(Items.COINS_995, quantity = 30, slots = 5)
                    obj(Items.ANTIPOISON_1)
                    obj(Items.LOCKPICK)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
    ),
    // NPC-OPTIES-TELLING/04: Pollnivneach (Void donor pollnivneach.npcs/drops.toml + thieving.tables.toml). The bandits used to carry
    // the Bandit Camp values and 1880, the form every fresh player sees, had no handler. The donor has no villager success
    // chance ("Unknown"), so the villagers use the level 25 warrior's.
    PollnivnianVillager(
        objectIds =
            listOf(
                Npcs.VILLAGER,
                Npcs.VILLAGER_1889, Npcs.VILLAGER_1890, Npcs.VILLAGER_1892, Npcs.VILLAGER_1893, Npcs.VILLAGER_1894, Npcs.VILLAGER_1896, Npcs.VILLAGER_1897, Npcs.VILLAGER_1898,
            ),
        level = 30,
        minChance = 100,
        maxChance = 240,
        xp = 8.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 5)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    PollnivnianBandit(
        objectIds = listOf(Npcs.BANDIT_1880, Npcs.BANDIT_1881),
        level = 55,
        minChance = 50,
        maxChance = 240,
        xp = 84.3,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 50)
                }
            },
        damage = 2..2,
        stunnedTicks = 8,
    ),
    BeardedPollnivnianBandit(
        objectIds = listOf(Npcs.BANDIT_6174, Npcs.BANDIT_6388),
        level = 45,
        minChance = 90,
        maxChance = 240,
        xp = 65.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 40)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    KnightOfArdougne(
        objectIds = listOf(Npcs.KNIGHT_OF_ARDOUGNE, Npcs.KNIGHT_OF_ARDOUGNE_26),
        level = 55,
        minChance = 50,
        maxChance = 240,
        xp = 84.3,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 50)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
    ),
    YanilleWatchman(
        objectIds = listOf(Npcs.WATCHMAN),
        level = 65,
        minChance = 15,
        maxChance = 160,
        xp = 137.5,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 60)
                    obj(Items.BREAD)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
    ),
    Paladin(
        objectIds = listOf(Npcs.PALADIN, Npcs.PALADIN_2256),
        level = 70,
        minChance = 50,
        maxChance = 150,
        xp = 151.8,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 80)
                    obj(Items.CHAOS_RUNE, quantity = 2)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
    ),
    Gnome(
        objectIds =
            listOf(
                Npcs.GNOME,
                Npcs.GNOME_67,
                Npcs.GNOME_68,
                Npcs.GNOME_CHILD,
                Npcs.GNOME_CHILD_160,
                Npcs.GNOME_CHILD_161,
                Npcs.GNOME_WOMAN,
                Npcs.GNOME_WOMAN_169,
                Npcs.GNOME_6002,
            ),
        level = 75,
        minChance = 8,
        maxChance = 120,
        xp = 198.3,
        drops =
            DropTableFactory.build {
                main {
                    total(128)
                    obj(Items.ARROW_SHAFT, quantityRange = 2..4, slots = 56)
                    obj(Items.COINS_995, quantity = 300, slots = 30)
                    obj(Items.SWAMP_TOAD, slots = 24)
                    obj(Items.GOLD_ORE, slots = 8)
                    obj(Items.EARTH_RUNE, slots = 5)
                    obj(Items.KING_WORM, slots = 3)
                    obj(Items.FIRE_ORB, slots = 2)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    Hero(
        objectIds = listOf(Npcs.HERO),
        level = 80,
        minChance = 6,
        maxChance = 100,
        xp = 273.3,
        drops =
            DropTableFactory.build {
                main {
                    total(128)
                    obj(Items.COINS_995, quantityRange = 200..300, slots = 105)
                    obj(Items.DEATH_RUNE, quantity = 2, slots = 8)
                    obj(Items.JUG_OF_WINE, slots = 6)
                    obj(Items.BLOOD_RUNE, slots = 5)
                    obj(Items.FIRE_ORB, slots = 2)
                    obj(Items.DIAMOND, slots = 1)
                    obj(Items.GOLD_ORE, slots = 1)
                }
            },
        damage = 4..4,
        stunnedTicks = 10,
    ),
    // Night run 26-12: 1710-1712 have no 'Pickpocket' in this cache, so this table was never rolled; the pickpocketable guards of the
    // H.A.M. Storerooms are 4307-4311. OSRS Wiki "Guard (H.A.M. Storerooms)": 1/10 per key, the rest is the member table.
    HamGuard(
        objectIds = listOf(Npcs.GUARD_4307, Npcs.GUARD_4308, Npcs.GUARD_4309, Npcs.GUARD_4310, Npcs.GUARD_4311),
        level = 20,
        minChance = 117,
        maxChance = 240,
        xp = 22.5,
        drops =
            DropTableFactory.build {
                main {
                    total(5500)
                    obj(Items.BRONZE_KEY_8867, slots = 550)
                    obj(Items.IRON_KEY_8869, slots = 550)
                    obj(Items.SILVER_KEY, slots = 550)
                    obj(Items.STEEL_KEY, slots = 550)
                    obj(Items.BRONZE_ARROW, quantityRange = 1..13, slots = 99)
                    obj(Items.BRONZE_HATCHET, slots = 99)
                    obj(Items.BRONZE_DAGGER, slots = 99)
                    obj(Items.BRONZE_PICKAXE, slots = 99)
                    obj(Items.IRON_HATCHET, slots = 99)
                    obj(Items.IRON_DAGGER, slots = 99)
                    obj(Items.IRON_PICKAXE, slots = 99)
                    obj(Items.LEATHER_BODY, slots = 99)
                    obj(Items.HAM_BOOTS, slots = 33)
                    obj(Items.HAM_CLOAK, slots = 33)
                    obj(Items.HAM_GLOVES, slots = 33)
                    obj(Items.HAM_HOOD, slots = 33)
                    obj(Items.HAM_LOGO, slots = 33)
                    obj(Items.HAM_ROBE, slots = 33)
                    obj(Items.HAM_SHIRT, slots = 33)
                    obj(Items.STEEL_ARROW, quantityRange = 1..13, slots = 66)
                    obj(Items.STEEL_HATCHET, slots = 66)
                    obj(Items.STEEL_DAGGER, slots = 66)
                    obj(Items.STEEL_PICKAXE, slots = 66)
                    obj(Items.BUTTONS, slots = 132)
                    obj(Items.COINS_995, quantityRange = 1..21, slots = 495)
                    obj(Items.FEATHER, quantityRange = 1..7, slots = 99)
                    obj(Items.KNIFE, slots = 66)
                    obj(Items.LOGS, slots = 99)
                    obj(Items.NEEDLE, slots = 66)
                    obj(Items.RAW_ANCHOVIES, slots = 66)
                    obj(Items.RAW_CHICKEN, slots = 66)
                    obj(Items.THREAD, quantityRange = 1..10, slots = 99)
                    obj(Items.TINDERBOX_590, slots = 66)
                    obj(Items.UNCUT_OPAL, slots = 66)
                    obj(Items.CLUE_SCROLL_EASY, slots = 66)
                    obj(Items.COAL, slots = 66)
                    obj(Items.COWHIDE, slots = 99)
                    obj(Items.DAMAGED_ARMOUR, slots = 132)
                    obj(Items.GRIMY_GUAM, slots = 36)
                    obj(Items.GRIMY_MARRENTILL, slots = 18)
                    obj(Items.GRIMY_TARROMIN, slots = 12)
                    obj(Items.IRON_ORE, slots = 66)
                    obj(Items.RUSTY_SWORD, slots = 132)
                    obj(Items.UNCUT_JADE, slots = 66)
                }
            },
        damage = 1..3,
        stunnedTicks = 7,
        onCaught =
            listOf(
                "Stop! {name} is a thief!",
                "Keep thine hands to thineself {name}.",
                "What do you think you're doing!",
                "We deal harshly with thieves around here!",
            ),
    ),
    MenaphiteThug(
        objectIds = listOf(Npcs.MENAPHITE_THUG, Npcs.MENAPHITE_THUG_1905),
        level = 65,
        minChance = 20,
        maxChance = 180,
        xp = 137.5,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.COINS_995, quantity = 60)
                }
            },
        damage = 5..5, // OSRS Wiki Pickpocketing + Zenyte PocketData.MENAPHITE_THUG: stun damage 5 (was 4)
        stunnedTicks = 8,
    ),
    MonkeyKnifeFighter(
        objectIds =
            listOf(
                Npcs.MONKEY_KNIFE_FIGHTER,
                Npcs.MONKEY_KNIFE_FIGHTER_13212,
                Npcs.MONKEY_KNIFE_FIGHTER_13213,
            ),
        level = 70,
        minChance = 50,
        maxChance = 240,
        xp = 150.0,
        drops =
            DropTableFactory.build {
                main {
                    total(64)
                    obj(Items.COINS_995, quantity = 1, slots = 27)
                    obj(Items.COINS_995, quantity = 50, slots = 15)
                    obj(Items.BLACK_KNIFE, quantity = 4, slots = 8)
                    obj(Items.BLACK_KNIFE_P, quantity = 2, slots = 4)
                    obj(Items.LOBSTER, slots = 4)
                    obj(Items.ADAMANT_SCIMITAR, slots = 2)
                    obj(Items.RUNE_SCIMITAR, slots = 2)
                    obj(Items.DRAGON_SCIMITAR, slots = 2)
                }
            },
        damage = 3..3,
        stunnedTicks = 8,
    ),
    // PROJECT48 O02 (OSRS Wiki "Elf (Thieving)", run 4): the Lletya elves Arvel, Goreu, Kelyn and Mawrth - level 85, 353.3 xp, 2.4% at
    // level 1 to 39.2% at 99 (Mod Ash), stun 6 s, 5 damage; loot DropsLineSkill (128ths) + crystal shard 1/35. Ysgawyn is left out:
    // the wiki says he can no longer be pickpocketed.
    Elf(
        objectIds = listOf(Npcs.ARVEL, Npcs.GOREU, Npcs.KELYN, Npcs.MAWRTH),
        level = 85,
        minChance = 6,
        maxChance = 100,
        xp = 353.3,
        drops =
            DropTableFactory.build {
                main {
                    total(128)
                    obj(Items.COINS_995, quantityRange = 280..350, slots = 105)
                    obj(Items.DEATH_RUNE, quantity = 2, slots = 8)
                    obj(Items.JUG_OF_WINE, slots = 6)
                    obj(Items.NATURE_RUNE, quantity = 3, slots = 5)
                    obj(Items.FIRE_ORB, slots = 2)
                    obj(Items.DIAMOND, slots = 1)
                    obj(Items.GOLD_ORE, slots = 1)
                }
                table("crystal_shard") {
                    total(35)
                    obj(Items.CRYSTAL_SHARD, slots = 1)
                }
            },
        damage = 5..5,
        stunnedTicks = 10,
    ),
    // OSRS Wiki (Black-eye, Gummy, No fingers, The Guns): the Tower of Life builders - level 1, 8 xp, always a
    // triangle sandwich; success 180/255 at level 1 to 240/255 at 99 (wiki success chart, Jagex data). No stun/damage on the wiki:
    // the ordinary man's values. The quest-only builder's boots ('No fingers') wait for Tower of Life itself.
    /** 2009scape TheDigSiteListeners (84..240, the pocket); the animal skull of The Dig Site comes first ([TheDigSite.stealSkull]). */
    DigsiteWorkman(
        objectIds = listOf(Npcs.DIGSITE_WORKMAN, Npcs.DIGSITE_WORKMAN_4564, Npcs.DIGSITE_WORKMAN_4565),
        level = 25,
        minChance = 84,
        maxChance = 240,
        xp = 10.4,
        drops =
            DropTableFactory.build {
                main {
                    total(11)
                    obj(Items.SPECIMEN_BRUSH, slots = 3)
                    obj(Items.COINS_995, quantity = 10, slots = 4)
                    obj(Items.ROPE)
                    obj(Items.BUCKET)
                    obj(Items.LEATHER_GLOVES)
                    obj(Items.SPADE)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    TowerOfLifeBuilder(
        objectIds = listOf(Npcs.BLACKEYE, Npcs.NO_FINGERS, Npcs.GUMMY, Npcs.THE_GUNS),
        level = 1,
        minChance = 180,
        maxChance = 240,
        xp = 8.0,
        drops =
            DropTableFactory.build {
                guaranteed {
                    obj(Items.TRIANGLE_SANDWICH)
                }
            },
        damage = 1..1,
        stunnedTicks = 8,
    ),
    DwarfTrader(
        objectIds =
            listOf(
                Npcs.TRADER,
                Npcs.TRADER_2110,
                Npcs.TRADER_2111,
                Npcs.TRADER_2112,
                Npcs.TRADER_2113,
                Npcs.TRADER_2114,
                Npcs.TRADER_2115,
                Npcs.TRADER_2116,
                Npcs.TRADER_2117,
                Npcs.TRADER_2118,
                Npcs.TRADER_2119,
                Npcs.TRADER_2120,
                Npcs.TRADER_2121,
                Npcs.TRADER_2122,
                Npcs.TRADER_2124,
                Npcs.TRADER_2126,
            ),
        level = 90,
        minChance = 30,
        maxChance = 200,
        xp = 556.5,
        drops =
            DropTableFactory.build {
                main {
                    total(64)
                    obj(Items.COINS_995, quantity = 100, slots = 27)
                    obj(Items.COINS_995, quantity = 400, slots = 10)
                    obj(Items.BRONZE_BAR_NOTED, slots = 4)
                    obj(Items.IRON_BAR_NOTED, slots = 4)
                    obj(Items.STEEL_BAR_NOTED, slots = 4)
                    obj(Items.MITHRIL_BAR_NOTED, slots = 3)
                    obj(Items.ADAMANT_BAR_NOTED, slots = 3)
                    obj(Items.RUNE_BAR_NOTED, slots = 3)
                    obj(Items.COPPER_ORE_NOTED, slots = 2)
                    obj(Items.TIN_ORE_NOTED, slots = 2)
                    obj(Items.IRON_ORE_NOTED, slots = 1)
                    obj(Items.MITHRIL_ORE_NOTED, slots = 1)
                }
            },
        damage = 3..4,
        stunnedTicks = 12,
    ), ;

    fun rollDamage() = damage.random()

    fun roll(
        level: Int,
        adjustmentFactor: Double,
    ) = level.interpolate(
        (minChance * adjustmentFactor).toInt(),
        (
            maxChance *
                adjustmentFactor
        ).toInt(),
        1,
        99,
        255,
    )

    fun hasInventorySpace(player: Player): Boolean {
        return DropTableFactory.hasInventorySpaceForAnyDrop(player, objectIds.first(), DropTableType.PICKPOCKET)
            ?: false
    }

    companion object {
        /** The highest npc of the rev-667 cache is below this; everything from here on came in with an OSRS import. */
        const val FIRST_IMPORTED = 15000

        /**
         * OSRS-GEBIED-WERKING-2412: an imported OSRS townsman has a new id, so he is recognised by his name. The OSRS Wiki (25-12-2026)
         * gives the people of Great Kourend the level, experience and loot of the ordinary ones, the Head Guard those of a guard.
         */
        fun imported(name: String): PickpocketTarget? =
            when (name.lowercase()) {
                "man", "woman" -> ManWoman
                "farmer" -> Farmer
                "master farmer" -> MasterFarmer
                "guard", "head guard" -> Guard
                else -> null
            }
    }
}
