package gg.rsmod.plugins.content.items.store

/**
 * STORE-ITEMS-2912 (owner 29-12): the ten items he picked for the 78 Store (OsrsItemImportTool batch "store-items"). What they do is
 * STORE-INHOUD-2912: [StoreLamps], [StoreBoxes] and [StoreChests]. Nothing gives or sells them yet: only an admin gets one, with ::item.
 */
object StoreItems {
    const val DEADMANS_POISON = 26500
    const val DEADMANS_GOLD = 26501
    const val DEADMANS_BLOOD = 26502
    const val DEADMANS_DIARY = 26503
    const val DEADMANS_BREW = 26504
    const val DEADMAN_KEY = 26505
    const val DEADMANS_FORTUNE_KEY = 26506
    const val DEAD_RICH_CRATE = 26507
    const val DEATH_CRATE = 26508
    const val DEAD_COLD_CHEST = 26509

    /** The chests of the two keys (StoreKeyChestTool). */
    const val DEADMAN_CHEST = 74316
    const val FORTUNE_CHEST = 74317

    /** Item -> its name and backpack options before Drop; the keys have none, each opens its own chest. */
    val ALL: Map<Int, Pair<String, List<String>>> =
        linkedMapOf(
            DEADMANS_POISON to ("Deadman's Poison" to listOf("Drink")),
            DEADMANS_GOLD to ("Deadman's Gold" to listOf("Drink")),
            DEADMANS_BLOOD to ("Deadman's Blood" to listOf("Drink")),
            DEADMANS_DIARY to ("Deadman's Diary" to listOf("Read")),
            DEADMANS_BREW to ("Deadman's Brew" to listOf("Drink")),
            DEADMAN_KEY to ("Deadman Key" to emptyList()),
            DEADMANS_FORTUNE_KEY to ("Deadman's Fortune Key" to emptyList()),
            DEAD_RICH_CRATE to ("Dead Rich Crate" to listOf("Open", "Rewards")),
            DEATH_CRATE to ("Death Crate" to listOf("Open", "Rewards")),
            DEAD_COLD_CHEST to ("Dead Cold Chest" to listOf("Open", "Rewards")),
        )

    val LAMPS = listOf(DEADMANS_POISON, DEADMANS_GOLD, DEADMANS_BLOOD, DEADMANS_DIARY, DEADMANS_BREW)
    val KEYS = listOf(DEADMAN_KEY, DEADMANS_FORTUNE_KEY)
    val BOXES = listOf(DEAD_RICH_CRATE, DEATH_CRATE, DEAD_COLD_CHEST)
}
