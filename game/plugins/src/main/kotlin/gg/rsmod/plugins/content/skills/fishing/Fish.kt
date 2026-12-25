package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.interpolate

enum class Fish(
    val id: Int,
    val level: Int,
    private val minChance: Int,
    private val maxChance: Int,
    val xp: Double,
    val strengthLevel: Int? = null,
    val strengthXp: Double? = null,
    val agilityLevel: Int? = null,
    val agilityXp: Double? = null,
) {
    CRAYFISH(id = Items.RAW_CRAYFISH, level = 1, minChance = 58, maxChance = 256, xp = 10.0),
    SHRIMP(id = Items.RAW_SHRIMPS, level = 1, minChance = 48, maxChance = 256, xp = 10.0),
    SARDINE(id = Items.RAW_SARDINE, level = 5, minChance = 32, maxChance = 192, xp = 20.0),
    HERRING(id = Items.RAW_HERRING, level = 10, minChance = 24, maxChance = 128, xp = 30.0),
    ANCHOVIES(id = Items.RAW_ANCHOVIES, level = 15, minChance = 24, maxChance = 128, xp = 40.0),
    MACKEREL(id = Items.RAW_MACKEREL, level = 16, minChance = 5, maxChance = 65, xp = 20.0),
    COD(id = Items.RAW_COD, level = 23, minChance = 4, maxChance = 55, xp = 45.0),
    BASS(id = Items.RAW_BASS, level = 46, minChance = 3, maxChance = 40, xp = 100.0),
    TROUT(id = Items.RAW_TROUT, level = 20, minChance = 32, maxChance = 192, xp = 50.0),
    PIKE(id = Items.RAW_PIKE, level = 25, minChance = 16, maxChance = 96, xp = 60.0),
    SALMON(id = Items.RAW_SALMON, level = 30, minChance = 16, maxChance = 96, xp = 70.0),
    TUNA(id = Items.RAW_TUNA, level = 35, minChance = 8, maxChance = 64, xp = 80.0), // OSRS Wiki Raw tuna success chart + friendscape FishingTable (was 4/48)
    SWORDFISH(id = Items.RAW_SWORDFISH, level = 50, minChance = 4, maxChance = 48, xp = 100.0),
    LOBSTER(id = Items.RAW_LOBSTER, level = 40, minChance = 6, maxChance = 95, xp = 90.0),
    SHARK(id = Items.RAW_SHARK, level = 76, minChance = 3, maxChance = 40, xp = 110.0),
    LEAPING_TROUT(
        id = Items.LEAPING_TROUT,
        level = 48,
        minChance = 32,
        maxChance = 192,
        xp = 50.0,
        strengthLevel = 15,
        strengthXp = 5.0,
        agilityLevel = 15,
        agilityXp = 5.0,
    ),
    LEAPING_SALMON(
        id = Items.LEAPING_SALMON,
        level = 58,
        minChance = 16,
        maxChance = 96,
        xp = 70.0,
        strengthLevel = 30,
        strengthXp = 6.0,
        agilityLevel = 30,
        agilityXp = 6.0,
    ),
    LEAPING_STURGEON(
        id = Items.LEAPING_STURGEON,
        level = 70,
        minChance = 8,
        maxChance = 64,
        xp = 80.0,
        strengthLevel = 45,
        strengthXp = 7.0,
        agilityLevel = 45,
        agilityXp = 7.0,
    ),
    RAW_KARAMBWAN(id = Items.RAW_KARAMBWAN, level = 65, minChance = 5, maxChance = 160, xp = 50.0),
    RAINBOW_FISH(id = Items.RAW_RAINBOW_FISH, level = 38, minChance = 8, maxChance = 64, xp = 80.0),
    MONKFISH(id = Items.RAW_MONKFISH, level = 62, minChance = 48, maxChance = 90, xp = 120.0),
    KARAMBWANJI(id = Items.RAW_KARAMBWANJI, level = 5, minChance = 100, maxChance = 250, xp = 5.0), // OSRS Wiki chart 100/250
    SLIMY_EEL(id = Items.SLIMY_EEL, level = 28, minChance = 10, maxChance = 80, xp = 65.0),
    CAVE_EEL(id = Items.RAW_CAVE_EEL, level = 38, minChance = 10, maxChance = 80, xp = 80.0),
    LAVA_EEL(id = Items.RAW_LAVA_EEL, level = 53, minChance = 16, maxChance = 96, xp = 60.0),
    FROG_SPAWN(id = Items.FROG_SPAWN, level = 33, minChance = 16, maxChance = 96, xp = 75.0),
    CAVEFISH(id = Items.RAW_CAVEFISH, level = 85, minChance = 5, maxChance = 17, xp = 300.0), // 6.7% success rate = ~134/hour.
    // LIJST 24-12 point 4 (OSRS Wiki Raw anglerfish / Sacred eel success charts): 82, 120 xp, 3/36; 87, 105 xp, 0/60.
    ANGLERFISH(id = FishingItems.RAW_ANGLERFISH, level = 82, minChance = 3, maxChance = 36, xp = 120.0),
    SACRED_EEL(id = FishingItems.SACRED_EEL, level = 87, minChance = 0, maxChance = 60, xp = 105.0),
    DARK_CRAB(id = Items.RAW_DARK_CRAB, level = 85, minChance = 3, maxChance = 40, xp = 130.0), // OpenRune FishingTable 85, 130 xp, 3/40
    SWAMP_WEED(id = Items.SWAMP_WEED, level = 33, minChance = 10, maxChance = 10, xp = 1.0), // Wiki Frog spawn chart: by-catch of the swamp cave net
    // Wiki Barbarian Training (bare-handed): 55/35, 70/50, 96/76 Fishing/Strength; the catch also gives 8/10/11 Strength xp.
    BAREHAND_TUNA(id = Items.RAW_TUNA, level = 55, minChance = 8, maxChance = 64, xp = 80.0, strengthLevel = 35, strengthXp = 8.0),
    BAREHAND_SWORDFISH(id = Items.RAW_SWORDFISH, level = 70, minChance = 4, maxChance = 48, xp = 100.0, strengthLevel = 50, strengthXp = 10.0),
    BAREHAND_SHARK(id = Items.RAW_SHARK, level = 96, minChance = 3, maxChance = 40, xp = 110.0, strengthLevel = 76, strengthXp = 11.0),
    CASKET(id = Items.CASKET, level = 16, minChance = 1, maxChance = 2, xp = 0.0),
    OYSTER(id = Items.OYSTER, level = 16, minChance = 3, maxChance = 7, xp = 10.0),
    SEAWEED(id = Items.SEAWEED, level = 16, minChance = 10, maxChance = 10, xp = 1.0),
    LEATHER_GLOVES(id = Items.LEATHER_GLOVES, level = 16, minChance = 10, maxChance = 10, xp = 1.0),
    LEATHER_BOOTS(id = Items.LEATHER_BOOTS, level = 16, minChance = 10, maxChance = 10, xp = 1.0),
    ;

    /**
     * OSRS skilling success (Wiki Module:Skilling success chart): 1 + floor(low * (99 - L) / 98 + high * (L - 1) / 98 + 0.5) out of 256.
     * [boost]: the better catch rate of a tool, 1.2 for the dragon harpoon; [lure]: that of shark lures ([SharkLure.chance]).
     */
    fun chance(level: Int, boost: Double = 1.0, lure: Double = 1.0): Int {
        return success(((minChance * boost).toInt() * lure).toInt(), ((maxChance * boost).toInt() * lure).toInt(), level)
    }

    /** The extra roll the elite Wilderness diary gives on dark crabs: 13-55 (Wiki "Raw dark crab", Mod Ash 1-4-2023). */
    fun rollDarkCrabBonus(level: Int): Boolean =
        java.util.concurrent.ThreadLocalRandom.current().nextInt(256) < success(13, 55, level)

    private fun success(low: Int, high: Int, level: Int): Int {
        val l = level.coerceAtLeast(1)
        return 1 + kotlin.math.floor(low * (99 - l) / 98.0 + high * (l - 1) / 98.0 + 0.5).toInt()
    }

    fun roll(level: Int, boost: Double = 1.0, lure: Double = 1.0) = java.util.concurrent.ThreadLocalRandom.current().nextInt(256) < chance(level, boost, lure)
}
