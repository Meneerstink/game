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

    /** MIST: 60 wiki items our linked shops lacked, added with wiki stock + price (work/nacht1812/n3/winkel_mist.py). */
    @Test
    fun `missing wiki items are stocked`() {
        assertTrue("ShopItem(Items.HARPOON, 2, sellPrice = 5)" in text("areas/kandarin/roachey.plugin.kts"), "Fishing Guild harpoon")
        assertTrue("ShopItem(Items.KNIFE, 5, sellPrice = 7)" in text("areas/lumbridge/lumbridge_general_store.plugin.kts"), "Lumbridge knife")
        assertTrue("ShopItem(Items.CAPE_1021, 2, sellPrice = 41)" in text("areas/varrock/valaine.plugin.kts"), "Valaine blue cape = OSRS id 1021")
        val bulk = text("mechanics/shops/bulk_shops.plugin.kts")
        val esoterican = bulk.substringAfter("BulkShop(\"The Esoterican Arms\"", "").substringBefore("\n")
        assertTrue("1978 to 5" in esoterican, "Esoterican Arms cup of tea = OSRS id 1978 - $esoterican")
        assertEquals(10, BulkShopPrices.of("The Esoterican Arms", 1978))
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

    /** WINKELS-OSRS-AFWIJKING/05 (eigenaar 18-12 'Ja, naar OSRS'): the 88 rows n3 skipped; 2 wiki variants = the first. */
    @Test
    fun `the skipped rows follow the wiki too`() {
        listOf("falador/falador_general_store", "lumbridge/lumbridge_general_store", "varrock/varrock_general_store", "zanaris/zanaris").forEach {
            val t = text("areas/$it.plugin.kts")
            assertEquals(2, Regex("ShopItem\\(Items\\.HAMMER\\b[^\\n]*sellPrice = 1\\)").findAll(t).count(), "$it hammer 1 coin (sample + stock)")
        }
        assertEquals(2, Regex("ShopItem\\(Items\\.AIR_RUNE\\b[^\\n]*sellPrice = 4\\)").findAll(text("areas/varrock/aubury.plugin.kts")).count(), "Aubury air rune 4")
        val barker = text("areas/canifis/barker.plugin.kts")
        assertTrue("ShopItem(Items.CAPE, sellPrice = 2, buyPrice = 1, amount = 5)" in barker, "Barkers' red cape 2")
        assertTrue("ShopItem(Items.CAPE_1021, sellPrice = 41," in barker, "Barkers' blue cape 41")
        assertTrue("ShopItem(Items.ROPE, 10, sellPrice = 23)" in text("areas/karamja/jiminua.plugin.kts"), "Jiminua rope 23")
        val cellar = text("areas/lumbridge/lumbridge_celler.plugin.kts")
        assertTrue("ShopItem(Items.GLOVES_7462, 60, sellPrice = 104000)" in cellar, "barrows gloves 104000")
        assertTrue("ShopItem(Items.CHEESE, 18, sellPrice = 4)" in cellar, "Culinaromancer cheese 4")
        assertEquals(4, BulkShopPrices.of("Battle Runes", 554))
        assertEquals(3877, BulkShopPrices.of("Davon's Amulet Store", 1731))
        assertEquals(520, BulkShopPrices.of("Lletya Archery Shop", 892))
        assertEquals(250, BulkShopPrices.of("Miscellanian Clothes Shop", 3767))
        assertEquals(41, BulkShopPrices.of("Fancy Clothes Store", 1023))
        val json = File("../../data/cfg/shops/wiki-shops.json").readText()
        val inn = json.substringAfter("\"title\": \"The Other Inn\"").substringBefore("\"title\":")
        assertTrue(Regex("2003,\\s*5,\\s*20\\b").containsMatchIn(inn), "The Other Inn stew 20 - $inn")
    }

    /** TESTPLAN-3012 253: the price scan only read coin shops; archery tickets had other prices. The TzHaar shops stay 667 (owner 30-12). */
    @Test
    fun `the archery tickets follow the wiki`() {
        val json = File("../../data/cfg/shops/wiki-shops.json").readText()
        val tickets = json.substringAfter("\"title\": \"Ranging Guild Ticket Exchange\"").substringBefore("\"title\":")
        listOf(47 to 5, 1133 to 150, 892 to 40, 1169 to 100, 1135 to 2400, 829 to 100).forEach { (item, price) ->
            assertTrue(Regex("\\b$item,\\s*1000,\\s*$price\\b").containsMatchIn(tickets), "$item for $price tickets")
        }
    }

    /** The four of the Monkey Colony stood in the world as 13186-13188, only 13191 had the shop. */
    @Test
    fun `the banana merchants keep their shop`() {
        val shop = File("../../data/cfg/shops/wiki-shops.json").readText().substringAfter("\"title\": \"Banana Store\"").substringBefore("\"currency\"")
        listOf(13186, 13187, 13188, 13191).forEach { assertTrue("$it" in shop, "$it") }
    }
}
