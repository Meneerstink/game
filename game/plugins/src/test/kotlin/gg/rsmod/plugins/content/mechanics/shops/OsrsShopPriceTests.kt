package gg.rsmod.plugins.content.mechanics.shops

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * WINKELS-OSRS-AFWIJKING prijzen (n3 nacht 18-12; besluit eigenaar 10-12: gewone OSRS-winkels krijgen de OSRS-prijs, eigen
 * winkels niet): 717 sell prices of linked coin shops follow the OSRS Wiki storeline (reference/osrs-wiki-storeline-20261210.json)
 * via work/nacht1812/n3/winkel_prijs.py. The high-alch/GE floor of [ItemCurrency.sellPriceOf] stays on top.
 */
class OsrsShopPriceTests {
    private val base = "src/main/kotlin/gg/rsmod/plugins/content/"

    private fun text(path: String) = File(base + path).readText()

    @Test
    fun `hand-written shops carry the wiki price`() {
        val lowe = text("areas/varrock/lowe.plugin.kts")
        assertTrue("ShopItem(Items.IRON_ARROW, 1500, sellPrice = 3)" in lowe, "Lowe's iron arrow 3 coins")
        assertTrue("ShopItem(Items.ADAMANT_ARROW, 600, sellPrice = 80)" in lowe, "Lowe's adamant arrow 80 coins")
        // positional sellPrice (item, amount, temporary, sellPrice, buyPrice) is replaced, not duplicated
        assertTrue(
            "ShopItem(Items.AIR_RUNE, 5000, false, 4, 5)" in text("areas/yanille/magic_guild/magic_store_owner.plugin.kts"),
            "Magic Guild air rune 4 coins",
        )
    }

    @Test
    fun `bulk shops take the wiki price table`() {
        assertEquals(2, BulkShopPrices.of("Aemad's Adventuring Supplies", 227), "Aemad's vial of water 2 coins")
        assertEquals(72, BulkShopPrices.of("Aemad's Adventuring Supplies", 1349), "Aemad's iron hatchet 72 coins")
        assertNull(BulkShopPrices.of("Aemad's Adventuring Supplies", 995), "no price = cache value as before")
        assertNull(BulkShopPrices.of("78 Store", 227), "own shops are not in the table")
        assertTrue(
            "ShopItem(pair.first, pair.second, sellPrice = BulkShopPrices.of(shop.title, pair.first))" in text("mechanics/shops/bulk_shops.plugin.kts"),
            "bulk_shops uses the price table",
        )
    }
}
