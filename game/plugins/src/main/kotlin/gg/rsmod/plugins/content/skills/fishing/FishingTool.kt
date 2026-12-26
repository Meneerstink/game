package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items

/**
 * The order of the elements in the `fish` list is important. Starting with the first fish in the list,
 * for each fish its catch is rolled. If successful, the other fishes are ignored. The order of this list is
 * taken from the oldschool RuneScape wiki (e.g., https://oldschool.runescape.wiki/w/Raw_shrimps)
 */
enum class FishingTool(
    val id: Int?,
    val animation: Int,
    val baitId: List<Int>?,
    val option: String,
    val fish: List<Fish>,
    val identifier: String,
) {
    CRAYFISH_CAGE(
        id = Items.CRAYFISH_CAGE,
        animation = Anims.FISH_CRAYFISH_CAGE,
        baitId = null,
        option = "cage",
        fish = listOf(Fish.CRAYFISH),
        identifier = "Crayfish cage",
    ),
    SMALL_FISHING_NET(
        id = Items.SMALL_FISHING_NET,
        animation = Anims.FISH_SMALL_FISHING_NET,
        baitId = null,
        option = "net",
        fish = listOf(Fish.ANCHOVIES, Fish.SHRIMP),
        identifier = "Small fishing net",
    ),
    BIG_FISHING_NET(
        id = Items.BIG_FISHING_NET,
        animation = Anims.FISH_BIG_FISHING_NET,
        baitId = null,
        option = "net",
        // Mod Ash (Wiki Big fishing net): 9 separate rolls in this order, mackerel twice; every hit is caught.
        fish = listOf(Fish.LEATHER_BOOTS, Fish.SEAWEED, Fish.LEATHER_GLOVES, Fish.MACKEREL, Fish.MACKEREL, Fish.OYSTER, Fish.CASKET, Fish.COD, Fish.BASS),
        identifier = "Big fishing net",
    ),
    FISHING_ROD_SEA(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.HERRING, Fish.SARDINE),
        identifier = "Fishing rod",
    ),
    FISHING_ROD_RIVER(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.PIKE),
        identifier = "Fishing rod",
    ),
    FISHING_ROD_CAVEFISH(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.CAVEFISH),
        identifier = "Fishing rod",
    ),
    LUMBDSWAMP_ROD(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.CAVE_EEL, Fish.SLIMY_EEL), // Wiki Fishing spot (frog spawn, eels): Bait = slimy eel 28, cave eel 38
        identifier = "Fishing rod",
    ),

    /** Wiki Frog spawn: the net in the Lumbridge Swamp Caves / Dorgesh-Kaan South Dungeon, 33 Fishing, swamp weed as by-catch. */
    SWAMP_NET(
        id = Items.SMALL_FISHING_NET,
        animation = Anims.FISH_SMALL_FISHING_NET,
        baitId = null,
        option = "net",
        fish = listOf(Fish.FROG_SPAWN, Fish.SWAMP_WEED),
        identifier = "Small fishing net",
    ),
    /** Wiki Barbarian Training: after Otto's lesson the harpoon spots can be fished without a harpoon. */
    BAREHAND(
        id = null,
        animation = Anims.FISH_HARPOON,
        baitId = null,
        option = "harpoon",
        fish = listOf(Fish.BAREHAND_SWORDFISH, Fish.BAREHAND_TUNA),
        identifier = "Harpoon",
    ),
    BAREHAND_SHARK(
        id = null,
        animation = Anims.FISH_HARPOON,
        baitId = null,
        option = "harpoon",
        fish = listOf(Fish.BAREHAND_SHARK),
        identifier = "Harpoon",
    ),
    MORTMYRE_ROD(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.SLIMY_EEL),
        identifier = "Fishing rod",
    ),

    FLY_FISHING_ROD(
        id = Items.FLY_FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FEATHER),
        option = "lure",
        fish = listOf(Fish.SALMON, Fish.TROUT),
        identifier = "Fly fishing rod",
    ),

    KBWANJI_NET(
        id = Items.SMALL_FISHING_NET,
        animation = Anims.FISH_SMALL_FISHING_NET,
        baitId = null,
        option = "net",
        fish = listOf(Fish.KARAMBWANJI, Fish.SHRIMP),
        identifier = "Small fishing net",
    ),

    FLY_FISHING_ROD_RAINBOW_FISH(
        id = Items.FLY_FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.STRIPY_FEATHER),
        option = "lure",
        fish = listOf(Fish.RAINBOW_FISH),
        identifier = "Fly fishing rod",
    ),

    LOBSTER_POT(
        id = Items.LOBSTER_POT,
        animation = Anims.FISH_LOBSTER_POT,
        baitId = null,
        option = "cage",
        fish = listOf(Fish.LOBSTER),
        identifier = "Lobster pot",
    ),
    /** Wiki Raw dark crab: 85 Fishing, lobster pot + dark fishing bait, only in the Wilderness. */
    DARK_CRAB_POT(
        id = Items.LOBSTER_POT,
        animation = Anims.FISH_LOBSTER_POT,
        baitId = listOf(Items.DARK_FISHING_BAIT),
        option = "cage",
        fish = listOf(Fish.DARK_CRAB),
        identifier = "Lobster pot",
    ),
    HARPOON_NON_SHARK(
        id = Items.HARPOON,
        animation = Anims.FISH_HARPOON,
        baitId = null,
        option = "harpoon",
        fish = listOf(Fish.SWORDFISH, Fish.TUNA),
        identifier = "Harpoon",
    ),
    BARBARIAN_ROD(
        id = Items.BARBARIAN_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISH_OFFCUTS, Items.FISHING_BAIT, Items.FEATHER, Items.ROE, Items.CAVIAR),
        option = "Use-rod",
        fish = listOf(Fish.LEAPING_STURGEON, Fish.LEAPING_SALMON, Fish.LEAPING_TROUT),
        identifier = "Barbarian rod",
    ),

    BARB_HARPOON(
        id = Items.BARBTAIL_HARPOON,
        animation = Anims.FISH_HARPOON,
        baitId = null,
        option = "harpoon",
        fish = listOf(Fish.SWORDFISH, Fish.TUNA),
        identifier = "Barb Tail Harpoon",
    ),

    MONKFISH_NET(
        id = Items.SMALL_FISHING_NET,
        animation = Anims.FISH_SMALL_FISHING_NET,
        baitId = null,
        option = "net",
        fish = listOf(Fish.MONKFISH),
        identifier = "Small fishing net",
    ),

    KARAMBWAN_VESSEL(
        id = Items.KARAMBWAN_VESSEL,
        animation = Anims.FISH_KARAMBWAN_VESSEL,
        baitId = listOf(Items.RAW_KARAMBWANJI), // Wiki Raw karambwan: every catch uses one raw karambwanji
        option = "fish",
        fish = listOf(Fish.RAW_KARAMBWAN),
        identifier = "Karambwan vessel",
    ),

    OILY_FISHING_ROD(
        id = Items.OILY_FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.LAVA_EEL),
        identifier = "Fishing rod",
    ),

    HARPOON_SHARK(
        id = Items.HARPOON,
        animation = Anims.FISH_HARPOON,
        baitId = null,
        option = "harpoon",
        fish = listOf(Fish.SHARK),
        identifier = "Harpoon",
    ),

    /** LIJST 24-12 point 4 (Wiki Raw anglerfish): Port Piscarilius, fishing rod + sandworms. Chosen by the spot's tile ([Fishing.spotTool]). */
    ANGLER_ROD(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(FishingItems.SANDWORMS),
        option = "bait",
        fish = listOf(Fish.ANGLERFISH),
        identifier = "Fishing rod",
    ),

    /** LIJST 24-12 point 4 (Wiki Sacred eel): Zul-Andra, fishing rod + fishing bait. Chosen by the spot's tile ([Fishing.spotTool]). */
    SACRED_EEL_ROD(
        id = Items.FISHING_ROD,
        animation = Anims.FISH_FISHING_ROD,
        baitId = listOf(Items.FISHING_BAIT),
        option = "bait",
        fish = listOf(Fish.SACRED_EEL),
        identifier = "Fishing rod",
    ),

    ;

    val level = fish.minOfOrNull { it.level } ?: 1

    fun relevantFish(
        level: Int,
        strengthLevel: Int,
        agilityLevel: Int,
    ) = fish.filter {
        it.level <= level &&
            (it.strengthLevel == null || it.strengthLevel <= strengthLevel) &&
            (it.agilityLevel == null || it.agilityLevel <= agilityLevel)
    }
}
