package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.plugins.api.cfg.Items

/**
 * BUGZOEK-2912: Gabooty of Tai Bwo Wannai answered "Nothing interesting happens" to Trade-Co-op and Trade-Drinks: the generated wiki shops only look for an
 * option that is called Trade. Stock and prices are those of the OSRS Wiki (Cooperative: sells at 120%, buys at 60% of the item's value; Drinky Store:
 * 100% and 60%), paid in trading sticks. What he buys has no stock of its own: that is how a player gets sticks for the machetes and the hardwood grove.
 */
object GabootyShops {
    const val COOPERATIVE = "Gabooty's Tai Bwo Wannai Cooperative"
    const val DRINKY_STORE = "Gabooty's Tai Bwo Wannai Drinky Store"
    const val STOCK = 50
    const val COOPERATIVE_SELLS = 1.2
    const val DRINKY_STORE_SELLS = 1.0
    const val BUYS = 0.6

    private val CLOTHES =
        listOf(
            listOf(Items.TRIBAL_TOP, Items.VILLAGER_ROBE, Items.VILLAGER_HAT, Items.VILLAGER_SANDALS, Items.VILLAGER_ARMBAND),
            listOf(Items.TRIBAL_TOP_6351, Items.VILLAGER_ROBE_6353, Items.VILLAGER_HAT_6355, Items.VILLAGER_SANDALS_6357, Items.VILLAGER_ARMBAND_6359),
            listOf(Items.TRIBAL_TOP_6361, Items.VILLAGER_ROBE_6363, Items.VILLAGER_HAT_6365, Items.VILLAGER_SANDALS_6367, Items.VILLAGER_ARMBAND_6369),
            listOf(Items.TRIBAL_TOP_6371, Items.VILLAGER_ROBE_6373, Items.VILLAGER_HAT_6375, Items.VILLAGER_SANDALS_6377, Items.VILLAGER_ARMBAND_6379),
        )

    /** Item to stock, in the order of the wiki's table. */
    val COOPERATIVE_STOCK: List<Pair<Int, Int>> =
        CLOTHES[0].map { it to STOCK } +
            listOf(Items.OPAL_MACHETE, Items.JADE_MACHETE, Items.RED_TOPAZ_MACHETE).map { it to STOCK } +
            CLOTHES[1].map { it to STOCK } +
            listOf(Items.UNCUT_OPAL, Items.UNCUT_JADE, Items.UNCUT_RED_TOPAZ).map { it to 0 } +
            CLOTHES[2].map { it to STOCK } +
            listOf(Items.OPAL, Items.JADE, Items.RED_TOPAZ).map { it to 0 } +
            CLOTHES[3].map { it to STOCK } +
            (Items.GOUT_TUBER to 0)

    /** Fruit blast, drunk dragon, pineapple punch, wizard blizzard, blurberry special, choc saturday, short green guy. */
    val DRINKY_STORE_STOCK: List<Pair<Int, Int>> = listOf(2084, 2092, 2048, 2054, 2064, 2074, 2080).map { it to 0 }

    fun price(
        value: Int,
        multiplier: Double,
    ): Int = (value * multiplier).toInt().coerceAtLeast(1)
}
