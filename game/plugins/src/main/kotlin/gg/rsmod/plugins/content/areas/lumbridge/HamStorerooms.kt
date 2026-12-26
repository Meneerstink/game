package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/**
 * The H.A.M. Storerooms under the hideout (night run 26-12: the keys existed, the trapdoor stayed 'Rubble', the guards were missing and the
 * chests did nothing). OSRS Wiki "H.A.M. Storerooms", "Small chest" and "Guard (H.A.M. Storerooms)". The quest that opens the place in OSRS
 * (Death to the Dorgeshuun) is not playable here, so the trapdoor can always be picked.
 */
object HamStorerooms {
    const val TRAPDOOR_MULTILOC = 15766 // varbit 0 rubble 15754, 1 hidden trapdoor 15755, 2 trapdoor 15756
    const val TRAPDOOR_HIDDEN = 15755
    const val TRAPDOOR_OPEN = 15756
    const val CRACK = 15731
    const val CHEST_OPEN = 15725
    val LANDING = Tile(2568, 5185, 0)

    /** The key a chest takes: the four rooms have their own, the two chests of the large northern room take steel ones. */
    val KEYS =
        mapOf(
            Tile(2570, 5192, 0) to Items.BRONZE_KEY_8867, // south-west
            Tile(2573, 5198, 0) to Items.IRON_KEY_8869, // north-east
            Tile(2569, 5199, 0) to Items.SILVER_KEY, // north-west
            Tile(2573, 5193, 0) to Items.STEEL_KEY, // south-east
            Tile(2577, 5208, 0) to Items.STEEL_KEY,
            Tile(2577, 5209, 0) to Items.STEEL_KEY,
        )
    val CHESTS = intArrayOf(15722, 15723, 15724, 15726)

    private const val SA = Items.SAPPHIRE_AMULET_1694 // strung
    private const val SN = Items.SAPPHIRE_NECKLACE
    private const val SR = Items.SAPPHIRE_RING

    /** Slots out of 150 to the items that come together; the 75 coin slots (0-99 coins) are the empty first entry. */
    val LOOT: List<Pair<Int, List<Int>>> =
        listOf(
            75 to emptyList(),
            6 to listOf(SN),
            2 to listOf(Items.DIAMOND, SA, SN, SR),
            3 to listOf(Items.RUBY_NECKLACE),
            5 to listOf(Items.GOLD_RING),
            6 to listOf(SA, SN, SR),
            4 to listOf(Items.EMERALD_RING, SA, SN),
            6 to listOf(SA, SN),
            2 to listOf(Items.DIAMOND_NECKLACE),
            5 to listOf(Items.GOLD_AMULET_1692),
            2 to listOf(Items.DIAMOND_RING, SA, SN),
            5 to listOf(Items.SAPPHIRE, SA, SN, SR),
            4 to listOf(Items.EMERALD_NECKLACE),
            4 to listOf(Items.EMERALD_AMULET_1696, SN),
            6 to listOf(Items.GOLD_NECKLACE),
            2 to listOf(Items.DIAMOND_AMULET_1700, SN),
            3 to listOf(Items.RUBY, SA, SN, SR),
            3 to listOf(Items.RUBY_RING, SA, SN),
            3 to listOf(Items.RUBY_AMULET_1698, SN),
            4 to listOf(Items.EMERALD, SA, SN, SR),
        )
    const val TOTAL = 150

    /** [roll] is 0 until [TOTAL], [coins] 0..99. */
    fun loot(roll: Int, coins: Int): List<Item> {
        var left = roll
        val row = LOOT.first { (slots, _) -> left < slots || run { left -= slots; false } }.second
        return if (row.isEmpty()) listOfNotNull(coins.takeIf { it > 0 }?.let { Item(Items.COINS_995, it) }) else row.map { Item(it) }
    }
}
